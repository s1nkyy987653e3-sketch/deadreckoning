package com.deadreckoning.world;

import com.deadreckoning.entity.BroodMatriarchEntity;
import com.deadreckoning.entity.CinderStalkerEntity;
import com.deadreckoning.entity.CryoShadeEntity;
import com.deadreckoning.entity.RailTickEntity;
import com.deadreckoning.entity.RailWraithEntity;
import com.deadreckoning.entity.SlagBruteEntity;
import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.registry.ModEntities;
import com.deadreckoning.registry.ModItems;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.tether.TetherManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Overhauled v2.5 procedural dungeon generator:
 * <ul>
 *   <li><b>Guaranteed Open Doorways:</b> ALL room shells are built in Pass 1 and ALL connecting corridors/arches
 *       are carved in Pass 2 extending deep inside both rooms — permanently eliminating the sealed-room bug!</li>
 *   <li><b>5 Themes × 6 Unique Small Layouts</b> ({@code LINEAR, CROSS_HUB, T_JUNCTION, LOOP_RING, L_COMPLEX, TWIN_VAULTS})
 *       with 8 randomized interior architectural prop patterns per room.</li>
 *   <li><b>Massive 2-Floor Boss Mega-Dungeons</b> ({@code isLarge = true}) with Grand Atrium, Armory Wing,
 *       Archive Wing, Hazard Bridge, 2nd-floor Balcony & Control Room, and Vaulted Boss Sanctum featuring
 *       a named boss with a live {@link DungeonBossTracker} Boss Bar!</li>
 *   <li><b>Generous Tiered Loot:</b> guaranteed melee weapons, firearms, matching ammo, attachments,
 *       Tier I/II armor, Abyss Alloy, Abyss Cores, fuel cells, med injectors & bonus Revive Beacons.</li>
 *   <li><b>Void Wall Pause:</b> Void Wall stops completely (0% speed) while ANY player is inside a dungeon.</li>
 * </ul>
 */
public final class DungeonManager {
    public static final int DUNGEON_ZONE_MIN_Z = 2500;
    public static final int DUNGEON_BASE_Z = 3200;
    public static final int DUNGEON_BASE_Y = 152;
    public static final int DUNGEON_STRIDE_X = 160;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private record Palette(BlockState floor, BlockState floorAlt, BlockState wall, BlockState wallAlt,
                           BlockState ceil, BlockState pillar, BlockState light, BlockState hazard, BlockState accent) {}

    private record Room(int x1, int y1, int z1, int x2, int y2, int z2, String role) {
        int cx() { return (x1 + x2) / 2; }
        int cz() { return (z1 + z2) / 2; }
    }

    private record Corridor(int x1, int z1, int x2, int z2, int floorY, int halfW, int height) {}

    private DungeonManager() {}

    public static boolean isInsideDungeon(Entity entity) {
        return entity != null && entity.getZ() >= DUNGEON_ZONE_MIN_Z;
    }

    public static boolean isInsideDungeon(Vec3 pos) {
        return pos != null && pos.z >= DUNGEON_ZONE_MIN_Z;
    }

    public static boolean isInsideDungeon(BlockPos pos) {
        return pos != null && pos.getZ() >= DUNGEON_ZONE_MIN_Z;
    }

    public static boolean anyPlayerInDungeon(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && isInsideDungeon(p)) return true;
        }
        return false;
    }

    public static BlockPos getDungeonOrigin(int dungeonId) {
        return new BlockPos(dungeonId * DUNGEON_STRIDE_X, DUNGEON_BASE_Y, DUNGEON_BASE_Z);
    }

    public static void enterDungeon(ServerLevel level, ServerPlayer player, BlockPos entrancePos, DungeonPortalBlockEntity portal) {
        int id = portal.getDungeonId();
        DungeonType type = portal.getDungeonType();
        int tier = Math.max(1, portal.getThreatTier());
        boolean large = portal.isLarge();
        BlockPos origin = getDungeonOrigin(id);

        if (!portal.isBuilt()) {
            long seed = level.getSeed()
                    ^ (id * 0x9E3779B97F4A7C15L)
                    ^ (GameStateSavedData.get(level).getRunSeedOffset() * 0xBF58476D1CE4E5B9L)
                    ^ (type.getIndex() * 31337L);
            RandomSource rng = RandomSource.create(seed);
            if (large) {
                buildMegaDungeon(level, origin, id, type, tier, entrancePos, rng);
            } else {
                buildSmallDungeon(level, origin, id, type, tier, entrancePos, rng);
            }
            portal.setBuilt(true);
        }

        // Safely release active winch state before teleporting inside (keep tether re-attachable outside)
        PlayerRoleCapability.get(player).ifPresent(data -> {
            if (data.isWinching()) {
                data.setWinching(false);
                data.setWinchTicksRemaining(0);
            }
            data.setOxygen(TetherManager.OXYGEN_MAX);
            PlayerRoleCapability.sync(player);
        });

        player.stopRiding();
        player.teleportTo(level, origin.getX() + 0.5D, origin.getY() + 1.15D, origin.getZ() + 2.5D, 0.0F, 0.0F);
        player.resetFallDistance();
        level.playSound(null, origin, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.72F);
        level.playSound(null, origin, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.75F, large ? 0.65F : 1.15F);
        level.sendParticles(ParticleTypes.END_ROD, origin.getX() + 0.5D, origin.getY() + 2.0D, origin.getZ() + 2.5D,
                22, 0.7, 0.8, 0.7, 0.04);

        String sizeTag = large ? "★ МЕГА-ДАНЖ (2 ЭТАЖА + БОСС) · " : "ДАНЖ · ";
        player.sendSystemMessage(Component.literal(""));
        player.sendSystemMessage(Component.literal("══ " + sizeTag + type.getDisplayName() + " [ТИР " + roman(tier) + "] ══")
                .withStyle(type.getChatColor(), ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal("  " + type.getDescription()).withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(Component.literal("  ⏸ Стена Пустоты ПОЛНОСТЬЮ ОСТАНОВЛЕНА, пока вы внутри!")
                .withStyle(ChatFormatting.GREEN));
        player.sendSystemMessage(Component.literal("  Выход — белый шлюз-лифт позади (и второй экспресс-выход в зале сокровищ).")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void exitDungeon(ServerLevel level, ServerPlayer player, DungeonPortalBlockEntity exitPortal) {
        GameStateSavedData gs = GameStateSavedData.get(level);
        com.deadreckoning.wall.VoidWallSavedData wall = com.deadreckoning.wall.VoidWallSavedData.get(level);

        BlockPos ret = exitPortal.getReturnPos();
        boolean retSafe = ret != null && !ret.equals(BlockPos.ZERO)
                && (!wall.isActive() || ret.getX() > wall.getWallX() + 8.0D);

        double tx, ty, tz;
        if (retSafe) {
            tx = ret.getX() + 0.5D;
            ty = ret.getY() + 1.15D;
            tz = ret.getZ() + (ret.getZ() > 0 ? -1.4D : 1.4D);
        } else if (gs.isTrainBuilt() && gs.getTrainOrigin() != null) {
            tx = gs.getExactTrainX() - 4.0D;
            ty = gs.getTrainOrigin().getY() + 1.2D;
            tz = gs.getTrainOrigin().getZ() + 0.5D;
            player.displayClientMessage(Component.literal("⚡ Аварийный подъём: доставлен прямо на борт DR-1047!")
                    .withStyle(ChatFormatting.GOLD), false);
        } else {
            tx = 0.5D;
            ty = AbyssCanyonChunkGenerator.VIADUCT_DECK_Y + 2.0D;
            tz = 0.5D;
        }

        player.stopRiding();
        player.teleportTo(level, tx, ty, tz, 90.0F, 0.0F);
        player.resetFallDistance();
        level.playSound(null, BlockPos.containing(tx, ty, tz), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.85F);
        level.playSound(null, BlockPos.containing(tx, ty, tz), SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.65F, 1.2F);
        player.displayClientMessage(Component.literal("▲ Возвращение на поверхность. Стена снова активна, когда все выйдут.")
                .withStyle(ChatFormatting.AQUA), true);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  SMALL DUNGEONS — 6 UNIQUE PROCEDURAL LAYOUTS × 5 THEMES
    // ═══════════════════════════════════════════════════════════════════════════
    private static void buildSmallDungeon(ServerLevel level, BlockPos o, int id, DungeonType type,
                                          int tier, BlockPos entrancePos, RandomSource rng) {
        Palette pal = paletteFor(type);
        List<Room> rooms = new ArrayList<>();
        List<Corridor> corridors = new ArrayList<>();
        int layout = rng.nextInt(6);

        int ox = o.getX(), oy = o.getY(), oz = o.getZ();

        // Entry airlock is ALWAYS at (ox-4..+4, oz-2..+6) so player spawns cleanly facing +Z
        Room entry = new Room(ox - 4, oy, oz - 2, ox + 4, oy + 5, oz + 6, "ENTRY");
        rooms.add(entry);

        Room vault;
        switch (layout) {
            case 0 -> { // LINEAR_GAUNTLET (4 varied halls)
                Room r1 = new Room(ox - 6, oy, oz + 11, ox + 6, oy + 6, oz + 23, "COMBAT");
                Room r2 = new Room(ox - 8, oy, oz + 28, ox + 8, oy + 7, oz + 40, "HAZARD");
                vault = new Room(ox - 6, oy, oz + 45, ox + 6, oy + 7, oz + 57, "VAULT");
                rooms.addAll(List.of(r1, r2, vault));
                corridors.add(new Corridor(ox, oz + 6, ox, oz + 11, oy, 1, 4));
                corridors.add(new Corridor(ox, oz + 23, ox, oz + 28, oy, 2, 4));
                corridors.add(new Corridor(ox, oz + 40, ox, oz + 45, oy, 1, 4));
            }
            case 1 -> { // CROSS_HUB (Central atrium + West/East loot wings + North vault)
                Room hub = new Room(ox - 7, oy, oz + 10, ox + 7, oy + 7, oz + 24, "HUB");
                Room west = new Room(ox - 21, oy, oz + 12, ox - 11, oy + 5, oz + 22, "STORAGE");
                Room east = new Room(ox + 11, oy, oz + 12, ox + 21, oy + 5, oz + 22, "COMBAT");
                vault = new Room(ox - 6, oy, oz + 29, ox + 6, oy + 7, oz + 41, "VAULT");
                rooms.addAll(List.of(hub, west, east, vault));
                corridors.add(new Corridor(ox, oz + 6, ox, oz + 10, oy, 1, 4));
                corridors.add(new Corridor(ox - 11, oz + 17, ox - 7, oz + 17, oy, 1, 4));
                corridors.add(new Corridor(ox + 7, oz + 17, ox + 11, oz + 17, oy, 1, 4));
                corridors.add(new Corridor(ox, oz + 24, ox, oz + 29, oy, 2, 4));
            }
            case 2 -> { // T_JUNCTION (Side armory & split deep branch)
                Room hall = new Room(ox - 5, oy, oz + 10, ox + 5, oy + 6, oz + 20, "COMBAT");
                Room west = new Room(ox - 20, oy, oz + 10, ox - 9, oy + 6, oz + 20, "HAZARD");
                Room east = new Room(ox + 9, oy, oz + 10, ox + 20, oy + 6, oz + 20, "STORAGE");
                vault = new Room(ox - 21, oy, oz + 25, ox - 9, oy + 7, oz + 37, "VAULT");
                Room bonus = new Room(ox + 10, oy, oz + 25, ox + 20, oy + 6, oz + 35, "STORAGE");
                rooms.addAll(List.of(hall, west, east, vault, bonus));
                corridors.add(new Corridor(ox, oz + 6, ox, oz + 10, oy, 1, 4));
                corridors.add(new Corridor(ox - 9, oz + 15, ox - 5, oz + 15, oy, 1, 4));
                corridors.add(new Corridor(ox + 5, oz + 15, ox + 9, oz + 15, oy, 1, 4));
                corridors.add(new Corridor(ox - 15, oz + 20, ox - 15, oz + 25, oy, 1, 4));
                corridors.add(new Corridor(ox + 15, oz + 20, ox + 15, oz + 25, oy, 1, 4));
            }
            case 3 -> { // LOOP_RING (Circular flanking complex!)
                Room south = new Room(ox - 6, oy, oz + 10, ox + 6, oy + 6, oz + 18, "HUB");
                Room west = new Room(ox - 19, oy, oz + 16, ox - 9, oy + 6, oz + 28, "COMBAT");
                Room east = new Room(ox + 9, oy, oz + 16, ox + 19, oy + 6, oz + 28, "HAZARD");
                vault = new Room(ox - 7, oy, oz + 28, ox + 7, oy + 7, oz + 40, "VAULT");
                rooms.addAll(List.of(south, west, east, vault));
                corridors.add(new Corridor(ox, oz + 6, ox, oz + 10, oy, 1, 4));
                corridors.add(new Corridor(ox - 9, oz + 17, ox - 6, oz + 17, oy, 1, 4));
                corridors.add(new Corridor(ox + 6, oz + 17, ox + 9, oz + 17, oy, 1, 4));
                corridors.add(new Corridor(ox - 9, oz + 27, ox - 6, oz + 27, oy, 1, 4));
                corridors.add(new Corridor(ox + 6, oz + 27, ox + 9, oz + 27, oy, 1, 4));
            }
            case 4 -> { // L_COMPLEX (Twisting zig-zag bunker)
                int dir = rng.nextBoolean() ? 1 : -1;
                Room r1 = new Room(ox - 5, oy, oz + 10, ox + 5, oy + 6, oz + 20, "COMBAT");
                int sx1 = dir > 0 ? ox + 9 : ox - 21;
                int sx2 = dir > 0 ? ox + 21 : ox - 9;
                Room r2 = new Room(sx1, oy, oz + 10, sx2, oy + 6, oz + 22, "STORAGE");
                int scx = (sx1 + sx2) / 2;
                Room r3 = new Room(scx - 6, oy, oz + 26, scx + 6, oy + 7, oz + 36, "HAZARD");
                vault = new Room(ox - 6, oy, oz + 26, ox + 6, oy + 7, oz + 38, "VAULT");
                rooms.addAll(List.of(r1, r2, r3, vault));
                corridors.add(new Corridor(ox, oz + 6, ox, oz + 10, oy, 1, 4));
                corridors.add(new Corridor(Math.min(ox + 5 * dir, scx - 6 * dir), oz + 15,
                        Math.max(ox + 5 * dir, scx - 6 * dir), oz + 15, oy, 1, 4));
                corridors.add(new Corridor(scx, oz + 22, scx, oz + 26, oy, 1, 4));
                corridors.add(new Corridor(Math.min(ox + 6 * dir, scx - 6 * dir), oz + 32,
                        Math.max(ox + 6 * dir, scx - 6 * dir), oz + 32, oy, 1, 4));
            }
            default -> { // TWIN_VAULTS (Wide chamber with two separate loot rooms & side alcove)
                Room wide = new Room(ox - 10, oy, oz + 10, ox + 10, oy + 7, oz + 24, "HAZARD");
                Room leftV = new Room(ox - 13, oy, oz + 29, ox - 2, oy + 6, oz + 40, "STORAGE");
                vault = new Room(ox + 2, oy, oz + 29, ox + 13, oy + 7, oz + 41, "VAULT");
                rooms.addAll(List.of(wide, leftV, vault));
                corridors.add(new Corridor(ox, oz + 6, ox, oz + 10, oy, 2, 4));
                corridors.add(new Corridor(ox - 7, oz + 24, ox - 7, oz + 29, oy, 1, 4));
                corridors.add(new Corridor(ox + 7, oz + 24, ox + 7, oz + 29, oy, 1, 4));
                corridors.add(new Corridor(ox - 2, oz + 35, ox + 2, oz + 35, oy, 1, 4));
            }
        }

        // PASS 1: Build ALL hollow rooms FIRST
        for (Room r : rooms) buildRoomShell(level, r, pal, rng);
        // PASS 2: Carve ALL corridors & deep doorways AFTER rooms (ZERO sealed doors!)
        for (Corridor c : corridors) carveCorridor(level, c, pal);

        // PASS 3: Place Entry Exit Portal & Express Vault Exit Portal
        placeExitPortal(level, new BlockPos(ox, oy + 1, oz), id, type, entrancePos);
        placeExitPortal(level, new BlockPos(vault.cx(), oy + 1, vault.z2() - 2), id, type, entrancePos);

        // PASS 4: Interior randomized props, balanced tiered loot & dangerous enemies per room
        float lootMult = GameStateSavedData.get(level).getEffectiveLootMult();
        for (Room r : rooms) {
            if ("ENTRY".equals(r.role())) {
                placeSupplyLocker(level, new BlockPos(r.x1() + 1, oy + 1, r.z1() + 2), Direction.EAST, type, tier, false, false, lootMult * 0.75F, rng);
                continue;
            }
            decorateRoomProps(level, r, pal, type, rng);
            switch (r.role()) {
                case "COMBAT" -> {
                    placeSupplyLocker(level, new BlockPos(r.x2() - 1, oy + 1, r.cz()), Direction.WEST, type, tier, false, false, lootMult, rng);
                    spawnRoomMobs(level, r, type, tier, false, rng, 3 + rng.nextInt(3));
                }
                case "HAZARD" -> {
                    placeSupplyLocker(level, new BlockPos(r.x1() + 1, oy + 1, r.cz()), Direction.EAST, type, tier, false, false, lootMult, rng);
                    if (rng.nextBoolean()) {
                        placeCargoCrate(level, new BlockPos(r.x2() - 1, oy + 1, r.z2() - 2), type, tier, false, lootMult, rng);
                    }
                    spawnRoomMobs(level, r, type, tier, false, rng, 3 + rng.nextInt(3));
                }
                case "STORAGE", "HUB" -> {
                    placeSupplyLocker(level, new BlockPos(r.x1() + 1, oy + 1, r.z2() - 2), Direction.SOUTH, type, tier, false, false, lootMult, rng);
                    placeCargoCrate(level, new BlockPos(r.x2() - 1, oy + 1, r.z1() + 2), type, tier, false, lootMult, rng);
                    spawnRoomMobs(level, r, type, tier, false, rng, 3 + rng.nextInt(2));
                }
                case "VAULT" -> {
                    // Rewarding treasure cache guarded by mini-boss + escort squad!
                    placeSupplyLocker(level, new BlockPos(r.cx() - 2, oy + 1, r.z2() - 3), Direction.NORTH, type, tier + 1, true, false, lootMult, rng);
                    placeSupplyLocker(level, new BlockPos(r.cx() + 2, oy + 1, r.z2() - 3), Direction.NORTH, type, tier + 1, true, false, lootMult, rng);
                    placeCargoCrate(level, new BlockPos(r.cx(), oy + 1, r.z2() - 4), type, tier + 1, false, lootMult, rng);
                    spawnMiniGuardian(level, new BlockPos(r.cx(), oy + 1, r.cz()), type, tier, rng);
                    spawnRoomMobs(level, r, type, tier, false, rng, 3 + rng.nextInt(2));
                }
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  HUGE 2-FLOOR BOSS MEGA-DUNGEONS (9 CHAMBERS + BALCONY + NAMED BOSS BAR!)
    // ═══════════════════════════════════════════════════════════════════════════
    private static void buildMegaDungeon(ServerLevel level, BlockPos o, int id, DungeonType type,
                                         int tier, BlockPos entrancePos, RandomSource rng) {
        Palette pal = paletteFor(type);
        int ox = o.getX(), oy = o.getY(), oz = o.getZ();
        int f2 = oy + 7; // 2nd floor elevation!

        List<Room> rooms = new ArrayList<>();
        List<Corridor> corridors = new ArrayList<>();

        // Ground Floor (Y = oy)
        Room entry = new Room(ox - 5, oy, oz - 2, ox + 5, oy + 6, oz + 7, "ENTRY");
        Room atrium = new Room(ox - 10, oy, oz + 12, ox + 10, oy + 13, oz + 28, "ATRIUM"); // Double-height!
        Room westArmory = new Room(ox - 26, oy, oz + 13, ox - 14, oy + 6, oz + 27, "ARMORY");
        Room eastArchive = new Room(ox + 14, oy, oz + 13, ox + 26, oy + 6, oz + 27, "ARCHIVE");
        Room westBarracks = new Room(ox - 25, oy, oz + 32, ox - 15, oy + 6, oz + 44, "STORAGE");
        Room eastGenerator = new Room(ox + 15, oy, oz + 32, ox + 25, oy + 6, oz + 44, "HAZARD");
        Room bridgeHall = new Room(ox - 8, oy, oz + 33, ox + 8, oy + 8, oz + 45, "BRIDGE");
        Room bossSanctum = new Room(ox - 13, oy, oz + 50, ox + 13, oy + 10, oz + 72, "BOSS");

        // 2nd Floor (Y = oy + 7) — Upper Command & Sniper Overlook!
        Room upperCommand = new Room(ox - 8, f2, oz + 31, ox + 8, f2 + 6, oz + 41, "UPPER_CMD");

        rooms.addAll(List.of(entry, atrium, westArmory, eastArchive, westBarracks, eastGenerator, bridgeHall, bossSanctum, upperCommand));

        corridors.add(new Corridor(ox, oz + 7, ox, oz + 12, oy, 2, 4));
        corridors.add(new Corridor(ox - 14, oz + 20, ox - 10, oz + 20, oy, 2, 4));
        corridors.add(new Corridor(ox + 10, oz + 20, ox + 14, oz + 20, oy, 2, 4));
        corridors.add(new Corridor(ox - 20, oz + 27, ox - 20, oz + 32, oy, 1, 4));
        corridors.add(new Corridor(ox + 20, oz + 27, ox + 20, oz + 32, oy, 1, 4));
        corridors.add(new Corridor(ox - 15, oz + 38, ox - 8, oz + 38, oy, 1, 4));
        corridors.add(new Corridor(ox + 8, oz + 38, ox + 15, oz + 38, oy, 1, 4));
        corridors.add(new Corridor(ox, oz + 28, ox, oz + 33, oy, 2, 5));
        corridors.add(new Corridor(ox, oz + 45, ox, oz + 50, oy, 2, 5));
        // 2nd floor doorway connecting Atrium balcony to Upper Command room
        corridors.add(new Corridor(ox, oz + 27, ox, oz + 32, f2, 2, 4));

        // PASS 1: Hollow shells
        for (Room r : rooms) buildRoomShell(level, r, pal, rng);
        // PASS 2: Open corridors
        for (Corridor c : corridors) carveCorridor(level, c, pal);

        // PASS 2B: Build 2nd-floor Balcony Ring inside double-height Grand Atrium + twin Staircases!
        for (int x = atrium.x1() + 1; x <= atrium.x2() - 1; x++) {
            for (int z = atrium.z1() + 1; z <= atrium.z2() - 1; z++) {
                boolean rim = (x <= atrium.x1() + 3 || x >= atrium.x2() - 3 || z <= atrium.z1() + 3 || z >= atrium.z2() - 3);
                if (rim) {
                    set(level, x, f2, z, pal.floorAlt());
                    boolean edge = (x == atrium.x1() + 3 || x == atrium.x2() - 3 || z == atrium.z1() + 3 || z == atrium.z2() - 3);
                    if (edge && (Math.abs(x - ox) > 2 || z < oz + 22)) {
                        set(level, x, f2 + 1, z, Blocks.IRON_BARS.defaultBlockState());
                    }
                }
            }
        }
        // Two wide stone staircases climbing from Atrium floor (oy+1) to Balcony (f2) along W & E sides
        BlockState stairN = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
        for (int s = 0; s < 7; s++) {
            int sy = oy + 1 + s;
            int sz = oz + 15 + s;
            for (int sx : new int[]{ox - 8, ox - 7, ox + 7, ox + 8}) {
                set(level, sx, sy, sz, stairN);
                set(level, sx, sy - 1, sz, pal.pillar());
                for (int clearY = sy + 1; clearY <= sy + 4; clearY++) {
                    if (clearY <= f2 + 4) set(level, sx, clearY, sz, Blocks.AIR.defaultBlockState());
                }
            }
        }
        // Clear head clearance at top landing of stairs
        for (int sx : new int[]{ox - 8, ox - 7, ox + 7, ox + 8}) {
            for (int sz = oz + 22; sz <= oz + 24; sz++) {
                set(level, sx, f2, sz, pal.floorAlt());
                set(level, sx, f2 + 1, sz, Blocks.AIR.defaultBlockState());
                set(level, sx, f2 + 2, sz, Blocks.AIR.defaultBlockState());
                set(level, sx, f2 + 3, sz, Blocks.AIR.defaultBlockState());
            }
        }

        // Grand Entry + Boss Sanctum Express Exit Portals
        placeExitPortal(level, new BlockPos(ox, oy + 1, oz), id, type, entrancePos);
        placeExitPortal(level, new BlockPos(ox, oy + 1, bossSanctum.z2() - 2), id, type, entrancePos);

        // Tactical Gun Workbench & Crafting Table in Entry Airlock of Mega-Dungeons so teams can re-arm!
        set(level, ox - 3, oy + 1, oz + 2, ModBlocks.GUN_WORKBENCH.get().defaultBlockState()
                .setValue(com.deadreckoning.gun.GunWorkbenchBlock.FACING, Direction.EAST));
        set(level, ox + 3, oy + 1, oz + 2, Blocks.CRAFTING_TABLE.defaultBlockState());

        // Central glowing monument pillar in Grand Atrium
        for (int y = oy + 1; y <= oy + 11; y++) {
            set(level, ox, y, oz + 20, (y % 2 == 0) ? pal.light() : pal.accent());
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) == 2 || Math.abs(dz) == 2) {
                    set(level, ox + dx, oy, oz + 20 + dz, pal.hazard());
                }
            }
        }

        // Boss Sanctum: 6 armored tactical cover pillars + glowing ceiling chandelier + raised treasure dais!
        int[] pxOff = {-7, 7};
        int[] pzOff = {55, 61, 67};
        for (int dx : pxOff) {
            for (int z : pzOff) {
                for (int y = oy + 1; y <= oy + 9; y++) {
                    set(level, ox + dx, y, oz + z, (y == oy + 5) ? pal.light() : pal.pillar());
                }
            }
        }
        // Decorative glowing floor ring in Boss Sanctum
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int d2 = dx * dx + dz * dz;
                if (d2 >= 12 && d2 <= 18) set(level, ox + dx, oy, oz + 61 + dz, pal.accent());
                if (d2 <= 2) set(level, ox + dx, oy, oz + 61 + dz, pal.light());
            }
        }

        // Hazard Bridge Hall: recessed glowing lava/cryo/moss pit with 5-wide armored bridge
        for (int x = bridgeHall.x1() + 1; x <= bridgeHall.x2() - 1; x++) {
            for (int z = bridgeHall.z1() + 2; z <= bridgeHall.z2() - 2; z++) {
                if (Math.abs(x - ox) >= 3) {
                    set(level, x, oy, z, pal.hazard());
                } else if (Math.abs(x - ox) == 2 && (z & 1) == 0) {
                    set(level, x, oy + 1, z, Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState());
                }
            }
        }

        // Decorate side wings
        decorateRoomProps(level, westArmory, pal, DungeonType.ARMORY_BUNKER, rng);
        decorateRoomProps(level, eastArchive, pal, type, rng);
        decorateRoomProps(level, westBarracks, pal, type, rng);
        decorateRoomProps(level, eastGenerator, pal, type, rng);

        // POPULATE REWARDING MEGA-DUNGEON LOOT!
        float lootMult = GameStateSavedData.get(level).getEffectiveLootMult() * 1.10F;
        // Entry supply kit
        placeSupplyLocker(level, new BlockPos(ox - 3, oy + 1, oz + 4), Direction.EAST, type, tier, false, false, lootMult, rng);
        // West Armory (guns, ammo, attachments!)
        placeSupplyLocker(level, new BlockPos(westArmory.x1() + 1, oy + 1, oz + 16), Direction.EAST, DungeonType.ARMORY_BUNKER, tier + 1, true, true, lootMult, rng);
        placeSupplyLocker(level, new BlockPos(westArmory.x1() + 1, oy + 1, oz + 23), Direction.EAST, DungeonType.ARMORY_BUNKER, tier + 1, true, false, lootMult, rng);
        placeCargoCrate(level, new BlockPos(westArmory.cx(), oy + 1, oz + 20), DungeonType.ARMORY_BUNKER, tier + 1, true, lootMult, rng);
        // East Archive
        placeSupplyLocker(level, new BlockPos(eastArchive.x2() - 1, oy + 1, oz + 16), Direction.WEST, type, tier + 1, true, false, lootMult, rng);
        placeCargoCrate(level, new BlockPos(eastArchive.x2() - 1, oy + 1, oz + 23), type, tier + 1, true, lootMult, rng);
        // North side rooms
        placeSupplyLocker(level, new BlockPos(westBarracks.cx(), oy + 1, westBarracks.z2() - 2), Direction.NORTH, type, tier, true, false, lootMult, rng);
        placeSupplyLocker(level, new BlockPos(eastGenerator.cx(), oy + 1, eastGenerator.z2() - 2), Direction.NORTH, type, tier + 1, true, false, lootMult, rng);
        // 2nd Floor Upper Command Room reward!
        placeSupplyLocker(level, new BlockPos(ox - 5, f2 + 1, upperCommand.z2() - 2), Direction.NORTH, DungeonType.ARMORY_BUNKER, tier + 1, true, true, lootMult, rng);
        placeSupplyLocker(level, new BlockPos(ox + 5, f2 + 1, upperCommand.z2() - 2), Direction.NORTH, DungeonType.VOID_LAB, tier + 1, true, true, lootMult, rng);
        // BOSS VAULT TREASURE ROW (4 guaranteed mega-tier chests behind the boss!)
        for (int dx : new int[]{-5, -2, 2, 5}) {
            placeSupplyLocker(level, new BlockPos(ox + dx, oy + 1, bossSanctum.z2() - 4), Direction.NORTH, type, tier + 2, true, true, lootMult, rng);
        }
        placeCargoCrate(level, new BlockPos(ox, oy + 1, bossSanctum.z2() - 5), type, tier + 2, true, lootMult, rng);

        // SPAWN FORMIDABLE MEGA-DUNGEON GARRISON + NAMED BOSS & BODYGUARDS!
        spawnRoomMobs(level, atrium, type, tier, true, rng, 5);
        spawnRoomMobs(level, westArmory, type, tier, true, rng, 4);
        spawnRoomMobs(level, eastArchive, type, tier, true, rng, 4);
        spawnRoomMobs(level, westBarracks, type, tier, true, rng, 4);
        spawnRoomMobs(level, eastGenerator, type, tier, true, rng, 4);
        spawnRoomMobs(level, upperCommand, type, tier, true, rng, 4);
        spawnMiniGuardian(level, new BlockPos(ox - 5, oy + 1, oz + 20), type, tier, rng);
        spawnMegaBoss(level, new BlockPos(ox, oy + 1, oz + 61), type, tier);
        spawnMiniGuardian(level, new BlockPos(ox - 4, oy + 1, oz + 58), type, tier, rng);
        spawnRoomMobs(level, bossSanctum, type, tier, true, rng, 4);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  ROOM SHELL, CORRIDOR CARVING & RANDOMIZED INTERIOR PROPS
    // ═══════════════════════════════════════════════════════════════════════════
    private static void buildRoomShell(ServerLevel level, Room r, Palette pal, RandomSource rng) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = r.x1(); x <= r.x2(); x++) {
            for (int y = r.y1(); y <= r.y2(); y++) {
                for (int z = r.z1(); z <= r.z2(); z++) {
                    boolean isFloor = (y == r.y1());
                    boolean isCeil = (y == r.y2());
                    boolean isWall = (x == r.x1() || x == r.x2() || z == r.z1() || z == r.z2());
                    boolean isCorner = (x == r.x1() || x == r.x2()) && (z == r.z1() || z == r.z2());
                    if (isFloor) {
                        boolean check = ((x + z) & 3) == 0;
                        set(level, x, y, z, check ? pal.floorAlt() : pal.floor());
                    } else if (isCeil) {
                        boolean light = ((x - r.x1()) % 4 == 2) && ((z - r.z1()) % 4 == 2);
                        set(level, x, y, z, light ? pal.light() : pal.ceil());
                    } else if (isCorner) {
                        set(level, x, y, z, (y == r.y1() + 3) ? pal.light() : pal.pillar());
                    } else if (isWall) {
                        if (y == r.y1() + 1) set(level, x, y, z, pal.pillar());
                        else if (y == r.y1() + 3 && (((x + z) % 5) == 0)) set(level, x, y, z, pal.accent());
                        else set(level, x, y, z, rng.nextInt(4) == 0 ? pal.wallAlt() : pal.wall());
                    } else {
                        set(level, x, y, z, air);
                    }
                }
            }
        }
    }

    /**
     * Carves an unmistakable wide illuminated corridor extending <b>2 blocks inside both endpoints</b>
     * so adjacent room shells are ALWAYS cleanly punctured open!
     */
    private static void carveCorridor(ServerLevel level, Corridor c, Palette pal) {
        int minX = Math.min(c.x1(), c.x2());
        int maxX = Math.max(c.x1(), c.x2());
        int minZ = Math.min(c.z1(), c.z2());
        int maxZ = Math.max(c.z1(), c.z2());
        boolean alongZ = (maxZ - minZ) >= (maxX - minX);

        int extMinX = alongZ ? minX - c.halfW() : minX - 2;
        int extMaxX = alongZ ? maxX + c.halfW() : maxX + 2;
        int extMinZ = alongZ ? minZ - 2 : minZ - c.halfW();
        int extMaxZ = alongZ ? maxZ + 2 : maxZ + c.halfW();

        // Outer sealing sleeve ONLY across the gap between rooms (never inside rooms!)
        if (alongZ) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int x = minX - c.halfW() - 1; x <= maxX + c.halfW() + 1; x++) {
                    set(level, x, c.floorY(), z, pal.floorAlt());
                    set(level, x, c.floorY() + c.height() + 1, z, (x == minX && (z % 3 == 0)) ? pal.light() : pal.ceil());
                }
                for (int y = c.floorY() + 1; y <= c.floorY() + c.height(); y++) {
                    set(level, minX - c.halfW() - 1, y, z, (y == c.floorY() + 2 && (z % 4 == 0)) ? pal.accent() : pal.wall());
                    set(level, maxX + c.halfW() + 1, y, z, (y == c.floorY() + 2 && (z % 4 == 0)) ? pal.accent() : pal.wall());
                }
            }
        } else {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ - c.halfW() - 1; z <= maxZ + c.halfW() + 1; z++) {
                    set(level, x, c.floorY(), z, pal.floorAlt());
                    set(level, x, c.floorY() + c.height() + 1, z, (z == minZ && (x % 3 == 0)) ? pal.light() : pal.ceil());
                }
                for (int y = c.floorY() + 1; y <= c.floorY() + c.height(); y++) {
                    set(level, x, y, minZ - c.halfW() - 1, (y == c.floorY() + 2 && (x % 4 == 0)) ? pal.accent() : pal.wall());
                    set(level, x, y, maxZ + c.halfW() + 1, (y == c.floorY() + 2 && (x % 4 == 0)) ? pal.accent() : pal.wall());
                }
            }
        }

        // Open doorway + corridor interior (punching 2 blocks INTO each room!)
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = extMinX; x <= extMaxX; x++) {
            for (int z = extMinZ; z <= extMaxZ; z++) {
                set(level, x, c.floorY(), z, pal.floorAlt());
                for (int y = c.floorY() + 1; y <= c.floorY() + c.height(); y++) {
                    set(level, x, y, z, air);
                }
            }
        }

        // Glowing doorway lintel marker on both thresholds so players instantly spot every exit!
        if (alongZ) {
            set(level, minX, c.floorY() + c.height(), minZ, pal.light());
            set(level, minX, c.floorY() + c.height(), maxZ, pal.light());
        } else {
            set(level, minX, c.floorY() + c.height(), minZ, pal.light());
            set(level, maxX, c.floorY() + c.height(), minZ, pal.light());
        }
    }

    /**
     * Adds 1 of 7 randomized architectural prop motifs inside each room while keeping walkways & doorways clear!
     */
    private static void decorateRoomProps(ServerLevel level, Room r, Palette pal, DungeonType type, RandomSource rng) {
        int cx = r.cx(), cz = r.cz(), y = r.y1();
        int w = r.x2() - r.x1();
        int d = r.z2() - r.z1();
        if (w < 8 || d < 8) return;

        int motif = rng.nextInt(7);
        switch (motif) {
            case 0 -> { // 4 glowing corner support columns
                for (int dx : new int[]{-3, 3}) {
                    for (int dz : new int[]{-3, 3}) {
                        for (int py = y + 1; py < r.y2(); py++) {
                            set(level, cx + dx, py, cz + dz, py == y + 3 ? pal.light() : pal.pillar());
                        }
                    }
                }
            }
            case 1 -> { // Central glowing reactor / crystal column with hazard curb
                for (int py = y + 1; py < r.y2(); py++) {
                    set(level, cx, py, cz, (py & 1) == 0 ? pal.light() : pal.accent());
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx != 0 || dz != 0) set(level, cx + dx, y, cz + dz, pal.hazard());
                    }
                }
            }
            case 2 -> { // Tactical low barricades & cover walls
                for (int dx = -2; dx <= 2; dx++) {
                    if (dx != 0) {
                        set(level, cx + dx, y + 1, cz - 2, ModBlocks.HAZARD_STEEL.get().defaultBlockState());
                        set(level, cx + dx, y + 1, cz + 2, ModBlocks.HAZARD_STEEL.get().defaultBlockState());
                    }
                }
            }
            case 3 -> { // Twin server racks / weapon cages along sides
                for (int dz = -2; dz <= 2; dz += 2) {
                    set(level, cx - 3, y + 1, cz + dz, pal.pillar());
                    set(level, cx - 3, y + 2, cz + dz, pal.accent());
                    set(level, cx - 3, y + 3, cz + dz, Blocks.IRON_BARS.defaultBlockState());
                    set(level, cx + 3, y + 1, cz + dz, pal.pillar());
                    set(level, cx + 3, y + 2, cz + dz, pal.accent());
                    set(level, cx + 3, y + 3, cz + dz, Blocks.IRON_BARS.defaultBlockState());
                }
            }
            case 4 -> { // Hanging chains + recessed glowing floor trenches
                for (int dz = -2; dz <= 2; dz++) {
                    set(level, cx - 2, y, cz + dz, pal.hazard());
                    set(level, cx + 2, y, cz + dz, pal.hazard());
                }
                for (int dx : new int[]{-3, 3}) {
                    set(level, cx + dx, r.y2() - 1, cz, Blocks.CHAIN.defaultBlockState());
                    set(level, cx + dx, r.y2() - 2, cz,
                            type == DungeonType.CRYO_ARCHIVE ? Blocks.SOUL_LANTERN.defaultBlockState() : Blocks.LANTERN.defaultBlockState());
                }
            }
            case 5 -> { // Cryo-pods / Bio-vats / Forge cauldrons
                BlockState core = switch (type) {
                    case CRYO_ARCHIVE -> Blocks.BLUE_ICE.defaultBlockState();
                    case NEST_MINE -> Blocks.MOSS_BLOCK.defaultBlockState();
                    case VOID_LAB -> Blocks.AMETHYST_BLOCK.defaultBlockState();
                    case ARMORY_BUNKER -> ModBlocks.TRAIN_HULL_CRIMSON.get().defaultBlockState();
                    default -> Blocks.MAGMA_BLOCK.defaultBlockState();
                };
                for (int dx : new int[]{-2, 2}) {
                    for (int dz : new int[]{-2, 2}) {
                        set(level, cx + dx, y + 1, cz + dz, pal.pillar());
                        set(level, cx + dx, y + 2, cz + dz, core);
                        set(level, cx + dx, y + 3, cz + dz, Blocks.IRON_BARS.defaultBlockState());
                    }
                }
            }
            default -> { // Collapsed industrial rubble & salvage scrap
                for (int i = 0; i < 4; i++) {
                    int rx = cx + rng.nextInt(5) - 2;
                    int rz = cz + rng.nextInt(5) - 2;
                    if (Math.abs(rx - cx) <= 1 && Math.abs(rz - cz) <= 1) continue;
                    set(level, rx, y + 1, rz, pal.wallAlt());
                    if (rng.nextBoolean()) set(level, rx, y + 2, rz, Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState());
                }
            }
        }
    }

    private static void placeExitPortal(ServerLevel level, BlockPos pos, int id, DungeonType type, BlockPos returnPos) {
        set(level, pos.getX(), pos.getY() - 1, pos.getZ(), ModBlocks.HAZARD_STEEL.get().defaultBlockState());
        BlockState state = ModBlocks.DUNGEON_PORTAL.get().defaultBlockState()
                .setValue(DungeonPortalBlock.DUNGEON_KIND, type.getIndex())
                .setValue(DungeonPortalBlock.IS_EXIT, true);
        level.setBlock(pos, state, FLAGS);
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof DungeonPortalBlockEntity pbe) {
            pbe.configureExit(id, type, returnPos);
        }
        set(level, pos.getX(), pos.getY() + 2, pos.getZ(), Blocks.SEA_LANTERN.defaultBlockState());
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  GENEROUS TIERED DUNGEON LOOT (MELEE + FIREARMS + AMMO + ATTACHMENTS + ARMOR!)
    // ═══════════════════════════════════════════════════════════════════════════
    private static void placeSupplyLocker(ServerLevel level, BlockPos pos, Direction facing,
                                          DungeonType type, int tier, boolean vaultChest, boolean megaBossVault,
                                          float mult, RandomSource rng) {
        BlockState st = ModBlocks.SUPPLY_LOCKER.get().defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, facing);
        level.setBlock(pos, st, FLAGS);
        if (level.getBlockEntity(pos) instanceof Container c) {
            fillLoot(c, type, tier, vaultChest, megaBossVault, mult, rng);
        }
    }

    private static void placeCargoCrate(ServerLevel level, BlockPos pos, DungeonType type,
                                        int tier, boolean vaultChest, float mult, RandomSource rng) {
        level.setBlock(pos, ModBlocks.CARGO_CRATE.get().defaultBlockState(), FLAGS);
        if (level.getBlockEntity(pos) instanceof Container c) {
            fillLoot(c, type, tier, vaultChest, false, mult, rng);
        }
    }

    private static void fillLoot(Container c, DungeonType type, int tier, boolean vault, boolean mega,
                                 float mult, RandomSource rng) {
        int slot = 0;
        int scrap = Math.max(2, Math.round((2 + tier + (vault ? 3 : 0) + (mega ? 5 : 0)) * mult));
        slot = put(c, slot, new ItemStack(ModItems.ABYSS_SCRAP.get(), Math.min(20, scrap)));

        int coal = Math.max(1, Math.round((2 + rng.nextInt(3) + (type == DungeonType.REACTOR_VAULT ? 3 : 0)) * mult));
        slot = put(c, slot, new ItemStack(ModItems.COAL_BRIQUETTE.get(), Math.min(18, coal)));

        if (mega || (vault && rng.nextFloat() < 0.70F) || (tier >= 2 && rng.nextFloat() < 0.30F)) {
            int alloy = Math.max(1, Math.round((1 + (mega ? 2 : 0) + (tier >= 4 ? 1 : 0)) * mult));
            slot = put(c, slot, new ItemStack(ModItems.ABYSS_ALLOY.get(), Math.min(8, alloy)));
        }
        if (mega || (vault && rng.nextFloat() < 0.48F) || rng.nextFloat() < 0.14F) {
            int cores = mega ? (1 + rng.nextInt(2)) : 1;
            slot = put(c, slot, new ItemStack(ModItems.ABYSS_CORE.get(), cores));
        }

        // Scarce meaningful healing, fuel cells, O2, rations
        if (mega || vault || rng.nextFloat() < 0.50F) {
            slot = put(c, slot, new ItemStack(ModItems.MED_INJECTOR.get(), mega ? 2 : 1));
        }
        slot = put(c, slot, new ItemStack(ModItems.RATION_PACK.get(), 1 + rng.nextInt(3)));
        if (mega || (vault && rng.nextFloat() < 0.65F) || (type == DungeonType.REACTOR_VAULT && rng.nextFloat() < 0.50F)) {
            slot = put(c, slot, new ItemStack(ModItems.REFINED_FUEL_CELL.get(), mega ? 2 : 1));
        }
        if (rng.nextFloat() < 0.38F) {
            slot = put(c, slot, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 1 + rng.nextInt(2)));
        }

        // Tactical ammo drops (every shot counts; Armory Bunkers stay prime targets!)
        int ammoRolls = (type == DungeonType.ARMORY_BUNKER ? 2 : 1) + (mega ? 1 : 0);
        for (int i = 0; i < ammoRolls; i++) {
            if (!vault && !mega && i > 0 && rng.nextFloat() > 0.50F) continue;
            int roll = rng.nextInt(tier >= 2 || type == DungeonType.VOID_LAB ? 4 : 3);
            ItemStack ammo = switch (roll) {
                case 0 -> new ItemStack(ModItems.PISTOL_AMMO.get(), Math.max(4, Math.min(24, Math.round((6 + rng.nextInt(7)) * mult))));
                case 1 -> new ItemStack(ModItems.SHOTGUN_SHELL.get(), Math.max(3, Math.min(18, Math.round((4 + rng.nextInt(5)) * mult))));
                case 2 -> new ItemStack(ModItems.RIFLE_AMMO.get(), Math.max(4, Math.min(22, Math.round((5 + rng.nextInt(6)) * mult))));
                default -> new ItemStack(ModItems.PLASMA_CELL.get(), Math.max(2, Math.min(14, Math.round((3 + rng.nextInt(4)) * mult))));
            };
            slot = put(c, slot, ammo);
        }

        // Tiered Weapons (Guaranteed in Mega Vaults & high chance in Vaults/Armories — earned, not spammed!)
        if (mega || (vault && rng.nextFloat() < 0.62F) || (type == DungeonType.ARMORY_BUNKER && rng.nextFloat() < 0.38F) || rng.nextFloat() < 0.14F) {
            Item weapon = pickTieredWeapon(type, tier + (mega ? 1 : 0), rng);
            slot = put(c, slot, new ItemStack(weapon, 1));
        }

        // Weapon Attachments (High value prizes in vaults, armories & mega chests!)
        if (mega || (vault && rng.nextFloat() < 0.48F) || (type == DungeonType.ARMORY_BUNKER && rng.nextFloat() < 0.32F) || rng.nextFloat() < 0.10F) {
            Item[] atts = {
                    ModItems.ATT_HOLO_SIGHT.get(), ModItems.ATT_HEAVY_BARREL.get(),
                    ModItems.ATT_EXT_MAG.get(), ModItems.ATT_COMPENSATOR.get(), ModItems.ATT_INCENDIARY_MOD.get()
            };
            int maxAtt = (tier >= 2 || mega) ? atts.length : 3;
            slot = put(c, slot, new ItemStack(atts[rng.nextInt(maxAtt)], 1));
        }

        // Tiered Armor drops (Tier I Rail-Scrap -> Tier II Abyss-Exo in deep / Mega vaults!)
        if (mega || (vault && rng.nextFloat() < 0.50F) || rng.nextFloat() < 0.14F) {
            boolean exo = (mega && (tier >= 1 || rng.nextFloat() < 0.65F)) || tier >= 4 || (vault && tier >= 3 && rng.nextFloat() < 0.45F);
            Item[] pool = exo
                    ? new Item[]{ModItems.ABYSS_EXO_HELMET.get(), ModItems.ABYSS_EXO_CHESTPLATE.get(), ModItems.ABYSS_EXO_LEGGINGS.get(), ModItems.ABYSS_EXO_BOOTS.get()}
                    : new Item[]{ModItems.RAIL_SCRAP_HELMET.get(), ModItems.RAIL_SCRAP_CHESTPLATE.get(), ModItems.RAIL_SCRAP_LEGGINGS.get(), ModItems.RAIL_SCRAP_BOOTS.get()};
            slot = put(c, slot, new ItemStack(pool[rng.nextInt(pool.length)], 1));
        }

        // Bonus Revive Beacon / Pneumatic Drill in Mega-Dungeon Boss Vaults!
        if (mega && rng.nextFloat() < 0.40F) {
            put(c, slot, new ItemStack(rng.nextBoolean() ? ModItems.REVIVE_BEACON.get() : ModItems.PNEUMATIC_DRILL.get(), 1));
        }
    }

    private static Item pickTieredWeapon(DungeonType type, int effTier, RandomSource rng) {
        if (effTier >= 3) {
            Item[] high = {
                    ModItems.PLASMA_CARBINE.get(), ModItems.ABYSS_RIFLE.get(),
                    ModItems.ABYSS_HAMMER.get(), ModItems.CRYO_BLADE.get(), ModItems.ARC_CUTTER.get()
            };
            if (type == DungeonType.VOID_LAB && rng.nextBoolean()) return ModItems.PLASMA_CARBINE.get();
            if (type == DungeonType.CRYO_ARCHIVE && rng.nextBoolean()) return ModItems.CRYO_BLADE.get();
            if (type == DungeonType.ARMORY_BUNKER && rng.nextBoolean()) return ModItems.ABYSS_RIFLE.get();
            return high[rng.nextInt(high.length)];
        } else if (effTier == 2) {
            Item[] mid = {
                    ModItems.TRENCH_SHOTGUN.get(), ModItems.RAIL_SMG.get(), ModItems.ABYSS_RIFLE.get(),
                    ModItems.THERMAL_AXE.get(), ModItems.SHOCK_BATON.get(), ModItems.CRYO_BLADE.get()
            };
            return mid[rng.nextInt(mid.length)];
        } else {
            Item[] low = {
                    ModItems.SCRAP_PISTOL.get(), ModItems.TRENCH_SHOTGUN.get(), ModItems.RAIL_SMG.get(),
                    ModItems.CROWBAR.get(), ModItems.SHOCK_BATON.get(), ModItems.THERMAL_AXE.get()
            };
            return low[rng.nextInt(low.length)];
        }
    }

    private static int put(Container c, int slot, ItemStack stack) {
        if (slot < c.getContainerSize() && !stack.isEmpty()) {
            c.setItem(slot, stack);
            return slot + 1;
        }
        return slot;
    }

    // ═══════════════════════════════════════════════════════════════════════════
    //  BALANCED MOB SPAWNING + NAMED BOSS BAR GUARDIANS
    // ═══════════════════════════════════════════════════════════════════════════
    private static void spawnRoomMobs(ServerLevel level, Room r, DungeonType type, int tier,
                                      boolean mega, RandomSource rng, int count) {
        for (int i = 0; i < count; i++) {
            int sx = r.cx() + rng.nextInt(Math.max(1, (r.x2() - r.x1()) - 5)) - Math.max(0, (r.x2() - r.x1() - 6) / 2);
            int sz = r.cz() + rng.nextInt(Math.max(1, (r.z2() - r.z1()) - 5)) - Math.max(0, (r.z2() - r.z1() - 6) / 2);
            Monster mob = switch (type) {
                case REACTOR_VAULT -> rng.nextInt(3) == 0
                        ? ModEntities.SLAG_BRUTE.get().create(level)
                        : ModEntities.CINDER_STALKER.get().create(level);
                case CRYO_ARCHIVE -> rng.nextBoolean()
                        ? ModEntities.CRYO_SHADE.get().create(level)
                        : ModEntities.RAIL_WRAITH.get().create(level);
                case NEST_MINE -> rng.nextInt(3) == 0
                        ? ModEntities.CINDER_STALKER.get().create(level)
                        : ModEntities.RAIL_TICK.get().create(level);
                case ARMORY_BUNKER -> rng.nextBoolean()
                        ? ModEntities.RAIL_WRAITH.get().create(level)
                        : ModEntities.SLAG_BRUTE.get().create(level);
                case VOID_LAB -> rng.nextInt(3) == 0
                        ? ModEntities.CRYO_SHADE.get().create(level)
                        : (rng.nextBoolean() ? ModEntities.RAIL_WRAITH.get().create(level) : ModEntities.CINDER_STALKER.get().create(level));
            };
            if (mob != null) {
                mob.moveTo(sx + 0.5D, r.y1() + 1.05D, sz + 0.5D, rng.nextFloat() * 360.0F, 0.0F);
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.STRUCTURE, null, null);
                MobScalingHelper.applyScaling(level, mob, tier * MobScalingHelper.METERS_PER_TIER);
                mob.setPersistenceRequired();
                level.addFreshEntity(mob);
            }
        }
    }

    private static void spawnMiniGuardian(ServerLevel level, BlockPos pos, DungeonType type, int tier, RandomSource rng) {
        Monster guard = switch (type) {
            case REACTOR_VAULT, ARMORY_BUNKER -> ModEntities.SLAG_BRUTE.get().create(level);
            case CRYO_ARCHIVE, VOID_LAB -> ModEntities.CRYO_SHADE.get().create(level);
            case NEST_MINE -> ModEntities.BROOD_MATRIARCH.get().create(level);
        };
        if (guard == null) return;
        guard.moveTo(pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D, 180.0F, 0.0F);
        guard.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);
        MobScalingHelper.applyScaling(level, guard, tier * MobScalingHelper.METERS_PER_TIER);
        guard.setPersistenceRequired();
        level.addFreshEntity(guard);
    }

    private static void spawnMegaBoss(ServerLevel level, BlockPos pos, DungeonType type, int tier) {
        Monster boss = switch (type) {
            case REACTOR_VAULT, ARMORY_BUNKER -> ModEntities.SLAG_BRUTE.get().create(level);
            case CRYO_ARCHIVE, VOID_LAB -> ModEntities.CRYO_SHADE.get().create(level);
            case NEST_MINE -> ModEntities.BROOD_MATRIARCH.get().create(level);
        };
        if (boss == null) return;
        boss.moveTo(pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D, 180.0F, 0.0F);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null, null);

        GameStateSavedData gs = GameStateSavedData.get(level);
        float mult = gs.getDifficulty().getMobStatMult() * gs.getCustomMobStatMult();
        double bossHp = Math.max(120.0D, Math.round((180.0D + tier * 45.0D) * mult));
        AttributeInstance hp = boss.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(bossHp);
            boss.setHealth((float) bossHp);
        }
        AttributeInstance dmg = boss.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.setBaseValue(Math.max(7.5D, (10.5D + tier * 1.6D) * mult));
        }
        AttributeInstance armor = boss.getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.setBaseValue(Math.min(14.0D, 7.0D + tier * 1.2D));
        }
        AttributeInstance spd = boss.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spd != null) {
            spd.setBaseValue(spd.getBaseValue() * 1.08D);
        }
        Component title = Component.literal("☠ " + type.getBossNameRu() + " [ТИР " + roman(tier) + "]")
                .withStyle(type.getChatColor(), ChatFormatting.BOLD);
        DungeonBossTracker.markAsBoss(boss, title, type.getBossBarColor());
        boss.setPersistenceRequired();
        level.addFreshEntity(boss);
    }

    private static Palette paletteFor(DungeonType type) {
        return switch (type) {
            case REACTOR_VAULT -> new Palette(
                    Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                    ModBlocks.TRAIN_GRATE_FLOOR.get().defaultBlockState(),
                    ModBlocks.EMBER_SLATE.get().defaultBlockState(),
                    Blocks.BLACKSTONE.defaultBlockState(),
                    ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState(),
                    ModBlocks.HAZARD_STEEL.get().defaultBlockState(),
                    Blocks.SHROOMLIGHT.defaultBlockState(),
                    Blocks.MAGMA_BLOCK.defaultBlockState(),
                    ModBlocks.TRAIN_HULL_CRIMSON.get().defaultBlockState()
            );
            case CRYO_ARCHIVE -> new Palette(
                    Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                    Blocks.PRISMARINE_BRICKS.defaultBlockState(),
                    Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    Blocks.PACKED_ICE.defaultBlockState(),
                    Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                    Blocks.DARK_PRISMARINE.defaultBlockState(),
                    Blocks.SEA_LANTERN.defaultBlockState(),
                    Blocks.BLUE_ICE.defaultBlockState(),
                    Blocks.PRISMARINE.defaultBlockState()
            );
            case NEST_MINE -> new Palette(
                    Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
                    ModBlocks.MOSSY_ABYSS_STONE.get().defaultBlockState(),
                    ModBlocks.MOSSY_ABYSS_STONE.get().defaultBlockState(),
                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                    Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    Blocks.DARK_OAK_PLANKS.defaultBlockState(),
                    Blocks.VERDANT_FROGLIGHT.defaultBlockState(),
                    Blocks.MOSS_BLOCK.defaultBlockState(),
                    Blocks.OXIDIZED_CUT_COPPER.defaultBlockState()
            );
            case ARMORY_BUNKER -> new Palette(
                    ModBlocks.TRAIN_GRATE_FLOOR.get().defaultBlockState(),
                    ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState(),
                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                    ModBlocks.VIADUCT_MASONRY.get().defaultBlockState(),
                    ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState(),
                    ModBlocks.TRAIN_HULL_CRIMSON.get().defaultBlockState(),
                    Blocks.SHROOMLIGHT.defaultBlockState(),
                    ModBlocks.HAZARD_STEEL.get().defaultBlockState(),
                    Blocks.REDSTONE_BLOCK.defaultBlockState()
            );
            case VOID_LAB -> new Palette(
                    Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    Blocks.OBSIDIAN.defaultBlockState(),
                    Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                    Blocks.AMETHYST_BLOCK.defaultBlockState(),
                    Blocks.POLISHED_BLACKSTONE.defaultBlockState(),
                    ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState(),
                    Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState(),
                    Blocks.CRYING_OBSIDIAN.defaultBlockState(),
                    Blocks.AMETHYST_BLOCK.defaultBlockState()
            );
        };
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, FLAGS);
    }

    private static String roman(int t) {
        return switch (Math.max(1, Math.min(t, 6))) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> "VI";
        };
    }
}
