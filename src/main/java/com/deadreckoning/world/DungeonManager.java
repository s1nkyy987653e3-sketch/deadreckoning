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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Generates and manages isolated, sealed 5-room subterranean dungeons located high in a
 * dedicated pocket strip at {@code z = 3200, y = 152} inside the expedition dimension:
 * <ul>
 *   <li>Completely isolated from the Abyssal Canyon chasm (no abyss fall death).</li>
 *   <li>Counts as radiation-sheltered for Dispatchers (underground bunker!).</li>
 *   <li>Pauses tether tension while exploring inside.</li>
 *   <li>Slows the Void Wall to 25% speed while any player is actively raiding a dungeon.</li>
 *   <li>On exit, returns to the surface hatch — OR straight to DR-1047 if the Void Wall already passed the entrance!</li>
 * </ul>
 */
public final class DungeonManager {
    public static final int DUNGEON_ZONE_MIN_Z = 2500;
    public static final int DUNGEON_BASE_Z = 3200;
    public static final int DUNGEON_BASE_Y = 152;
    public static final int DUNGEON_STRIDE_X = 96;

    private DungeonManager() {
    }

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
            if (!p.isSpectator() && isInsideDungeon(p)) {
                return true;
            }
        }
        return false;
    }

    public static BlockPos dungeonOrigin(int dungeonId) {
        return new BlockPos(dungeonId * DUNGEON_STRIDE_X, DUNGEON_BASE_Y, DUNGEON_BASE_Z);
    }

    public static void enterDungeon(ServerLevel level, ServerPlayer player, BlockPos entrancePos,
                                    DungeonPortalBlockEntity portal) {
        DungeonType type = portal.getDungeonType();
        int id = portal.getDungeonId();
        BlockPos origin = dungeonOrigin(id);
        BlockPos returnPos = entrancePos.above();

        if (!portal.isBuilt()) {
            buildDungeonComplex(level, origin, id, type, returnPos, portal.getThreatTier());
            portal.setBuilt(true);
        }

        // Safely detach tether before descending underground
        PlayerRoleCapability.get(player).ifPresent(data -> {
            if (data.isTethered()) {
                TetherManager.detachAndUpdateAnchor(player, data);
            }
        });

        player.stopRiding();
        player.teleportTo(
                level,
                origin.getX() + 0.5D,
                origin.getY() + 1.15D,
                origin.getZ() + 2.5D,
                0.0F,
                2.0F
        );
        player.resetFallDistance();

        level.playSound(null, origin, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.72F);
        level.playSound(null, origin, SoundEvents.PORTAL_TRAVEL, SoundSource.BLOCKS, 0.35F, 1.35F);
        level.sendParticles(ParticleTypes.SMOKE, origin.getX() + 0.5D, origin.getY() + 1.5D, origin.getZ() + 2.5D,
                20, 0.6D, 0.8D, 0.6D, 0.03D);

        player.sendSystemMessage(Component.literal(""));
        player.sendSystemMessage(Component.literal("══ ВХОД В ПОДЗЕМЕЛЬЕ: " + type.getDisplayName() + " ══")
                .withStyle(type.getChatColor(), ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal("  " + type.getDescription())
                .withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(Component.literal("  Стена Пустоты замедлена до 25%. Вернитесь через выходной лифт (ПКМ).")
                .withStyle(ChatFormatting.DARK_AQUA));
        player.displayClientMessage(Component.literal("▼ " + type.getDisplayName() + " · Ур. угрозы " + portal.getThreatTier())
                .withStyle(type.getChatColor(), ChatFormatting.BOLD), true);
    }

    public static void exitDungeon(ServerLevel level, ServerPlayer player, DungeonPortalBlockEntity exitPortal) {
        GameStateSavedData state = GameStateSavedData.get(level);
        com.deadreckoning.wall.VoidWallSavedData wall = com.deadreckoning.wall.VoidWallSavedData.get(level);
        BlockPos ret = exitPortal.getReturnPos();
        boolean useTrainFallback = (ret.equals(BlockPos.ZERO))
                || (wall.isInitialized() && wall.isActive() && ret.getX() <= wall.getWallX() + 12.0D);

        double tx;
        double ty;
        double tz;
        String msg;
        if (useTrainFallback) {
            BlockPos origin = state.getTrainOrigin();
            tx = state.getExactTrainX() + 1.0D;
            ty = origin.getY() + 1.25D;
            tz = origin.getZ() + 0.5D;
            msg = "▲ Вход поглощён Стеной — аварийная эвакуация в поезд DR-1047!";
        } else {
            tx = ret.getX() + 0.5D;
            ty = ret.getY() + 0.25D;
            tz = ret.getZ() + 0.5D;
            msg = "▲ Подъём на поверхность каньона выполнен.";
        }

        player.stopRiding();
        player.teleportTo(level, tx, ty, tz, 90.0F, 0.0F);
        player.resetFallDistance();
        level.playSound(null, BlockPos.containing(tx, ty, tz), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.9F);
        player.displayClientMessage(Component.literal(msg)
                .withStyle(useTrainFallback ? ChatFormatting.GOLD : ChatFormatting.GREEN, ChatFormatting.BOLD), true);
    }

    private static void buildDungeonComplex(ServerLevel level, BlockPos origin, int dungeonId,
                                            DungeonType type, BlockPos returnPos, int threatTier) {
        RandomSource rng = RandomSource.create(level.getSeed() ^ ((long) dungeonId * 918273645L) ^ (type.getIndex() * 1337L));
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();

        Palette pal = paletteFor(type);

        // 1. Room A: Entry Airlock (x: -4..+4, y: 0..6, z: -2..+6)
        buildBoxRoom(level, ox - 4, oy, oz - 2, ox + 4, oy + 6, oz + 6, pal, rng);
        // Illuminated exit hatch right behind spawn at (0, 0, -1) with hazard surround
        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(new BlockPos(ox + dx, oy, oz), ModBlocks.HAZARD_STEEL.get().defaultBlockState(), 2);
        }
        BlockPos entryExitPos = new BlockPos(ox, oy + 1, oz - 1);
        placeExitPortal(level, entryExitPos, dungeonId, type, returnPos);
        level.setBlock(new BlockPos(ox, oy + 3, oz - 1), pal.lamp, 2);

        // Corridor A -> B (x: -2..+2, y: 0..5, z: 6..12)
        carveCorridorZ(level, ox, oy, oz + 6, oz + 12, 2, 5, pal, rng);

        // 2. Room B: Central Atrium / Hub (x: -9..+9, y: 0..8, z: 12..26)
        buildBoxRoom(level, ox - 9, oy, oz + 12, ox + 9, oy + 8, oz + 26, pal, rng);
        // 4 structural pillars & ceiling ribs
        for (int sx : new int[]{-5, 5}) {
            for (int sz : new int[]{16, 22}) {
                for (int y = 1; y <= 7; y++) {
                    level.setBlock(new BlockPos(ox + sx, oy + y, oz + sz), y == 4 ? pal.lamp : pal.pillar, 2);
                }
            }
        }
        // Central biome centerpiece
        decorateCenterpiece(level, ox, oy, oz + 19, type, pal);

        // 3. Room C: West Wing Storage / Side Chamber (x: -21..-12, y: 0..6, z: 14..24)
        carveCorridorX(level, ox - 12, ox - 9, oy, oz + 19, 2, 5, pal, rng);
        buildBoxRoom(level, ox - 21, oy, oz + 14, ox - 12, oy + 6, oz + 24, pal, rng);
        decorateSideRoom(level, ox - 17, oy, oz + 19, type, pal, rng, true);
        placeDungeonLoot(level, new BlockPos(ox - 20, oy + 1, oz + 19), Direction.EAST, type, threatTier, false, rng);
        placeDungeonLoot(level, new BlockPos(ox - 19, oy + 1, oz + 15), Direction.SOUTH, type, threatTier, false, rng);

        // 4. Room D: East Wing Lab / Side Chamber (x: +12..+21, y: 0..6, z: 14..24)
        carveCorridorX(level, ox + 9, ox + 12, oy, oz + 19, 2, 5, pal, rng);
        buildBoxRoom(level, ox + 12, oy, oz + 14, ox + 21, oy + 6, oz + 24, pal, rng);
        decorateSideRoom(level, ox + 17, oy, oz + 19, type, pal, rng, false);
        placeDungeonLoot(level, new BlockPos(ox + 20, oy + 1, oz + 19), Direction.WEST, type, threatTier, false, rng);
        placeDungeonLoot(level, new BlockPos(ox + 19, oy + 1, oz + 23), Direction.NORTH, type, threatTier, false, rng);

        // Corridor B -> E (Boss Vault) (x: -3..+3, y: 0..6, z: 26..33)
        carveCorridorZ(level, ox, oy, oz + 26, oz + 33, 3, 6, pal, rng);
        // Hazard warning stripe before the vault
        for (int dx = -2; dx <= 2; dx++) {
            level.setBlock(new BlockPos(ox + dx, oy, oz + 31), ModBlocks.HAZARD_STEEL.get().defaultBlockState(), 2);
        }

        // 5. Room E: Boss Vault Chamber (x: -11..+11, y: 0..9, z: 33..51)
        buildBoxRoom(level, ox - 11, oy, oz + 33, ox + 11, oy + 9, oz + 51, pal, rng);
        for (int sx : new int[]{-7, 7}) {
            for (int sz : new int[]{38, 46}) {
                for (int y = 1; y <= 8; y++) {
                    level.setBlock(new BlockPos(ox + sx, oy + y, oz + sz), (y == 3 || y == 6) ? pal.lamp : pal.pillar, 2);
                }
            }
        }
        // Raised reward dais at back of vault (z = 47..49)
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = 47; dz <= 50; dz++) {
                level.setBlock(new BlockPos(ox + dx, oy + 1, oz + dz),
                        Math.abs(dx) == 4 || dz == 47 ? ModBlocks.HAZARD_STEEL.get().defaultBlockState() : pal.floorAccent, 2);
            }
        }
        // High-tier vault reward lockers + shortcut exit elevator on the back wall!
        placeDungeonLoot(level, new BlockPos(ox - 2, oy + 2, oz + 49), Direction.NORTH, type, threatTier, true, rng);
        placeDungeonLoot(level, new BlockPos(ox + 2, oy + 2, oz + 49), Direction.NORTH, type, threatTier, true, rng);
        placeExitPortal(level, new BlockPos(ox, oy + 2, oz + 50), dungeonId, type, returnPos);
        level.setBlock(new BlockPos(ox, oy + 5, oz + 50), pal.lamp, 2);

        // Extra ceiling glow accents across rooms for rich eerie readability
        for (int sz : new int[]{2, 15, 23, 37, 42, 47}) {
            level.setBlock(new BlockPos(ox, oy + (sz >= 33 ? 8 : (sz >= 12 ? 7 : 5)), oz + sz), pal.lamp, 2);
        }

        // ── Spawn Dungeon-Specific Mobs & Boss Guardian! ──
        spawnDungeonGarrison(level, ox, oy, oz, type, threatTier, rng);
    }

    private static void placeExitPortal(ServerLevel level, BlockPos pos, int dungeonId,
                                        DungeonType type, BlockPos returnPos) {
        BlockState st = ModBlocks.DUNGEON_PORTAL.get().defaultBlockState()
                .setValue(DungeonPortalBlock.DUNGEON_KIND, type.getIndex())
                .setValue(DungeonPortalBlock.IS_EXIT, true);
        level.setBlock(pos, st, 3);
        if (level.getBlockEntity(pos) instanceof DungeonPortalBlockEntity be) {
            be.configureExit(dungeonId, type, returnPos);
        }
    }

    private static void spawnDungeonGarrison(ServerLevel level, int ox, int oy, int oz,
                                             DungeonType type, int tier, RandomSource rng) {
        int extra = Math.min(2, tier / 2);
        switch (type) {
            case REACTOR_VAULT -> {
                // Hub: Cinder Stalkers + 1 Slag Brute
                spawnCinder(level, ox - 3, oy + 1, oz + 18);
                spawnCinder(level, ox + 3, oy + 1, oz + 21);
                // Side wings
                spawnCinder(level, ox - 16, oy + 1, oz + 19);
                spawnSlagBrute(level, ox + 16, oy + 1, oz + 19, false);
                // Boss vault: Armored Reactor Overlord (Slag Brute) + escort
                spawnSlagBrute(level, ox, oy + 1, oz + 42, true);
                spawnCinder(level, ox - 5, oy + 1, oz + 40);
                if (extra > 0) spawnSlagBrute(level, ox + 5, oy + 1, oz + 43, false);
            }
            case CRYO_ARCHIVE -> {
                // Hub: Cryo Shades + Rail Wraith
                spawnCryoShade(level, ox - 4, oy + 1, oz + 19, false);
                spawnWraith(level, ox + 4, oy + 1, oz + 20);
                // Side wings
                spawnCryoShade(level, ox - 16, oy + 1, oz + 19, false);
                spawnWraith(level, ox + 16, oy + 1, oz + 19);
                // Boss vault: Alpha Cryo-Shade + escort
                spawnCryoShade(level, ox, oy + 1, oz + 42, true);
                spawnCryoShade(level, ox - 5, oy + 1, oz + 41, false);
                if (extra > 0) spawnWraith(level, ox + 5, oy + 1, oz + 43);
            }
            case NEST_MINE -> {
                // Hub: Rail Tick pack
                for (int i = 0; i < 4 + extra; i++) {
                    spawnTick(level, ox + rng.nextIntBetweenInclusive(-5, 5), oy + 1, oz + 16 + rng.nextInt(7));
                }
                // Side wings: Tick ambush
                spawnTick(level, ox - 16, oy + 1, oz + 18);
                spawnTick(level, ox - 18, oy + 1, oz + 20);
                spawnTick(level, ox + 16, oy + 1, oz + 18);
                spawnTick(level, ox + 18, oy + 1, oz + 20);
                // Boss vault: Brood Matriarch + guards
                spawnBroodMatriarch(level, ox, oy + 1, oz + 42);
                spawnTick(level, ox - 4, oy + 1, oz + 40);
                spawnTick(level, ox + 4, oy + 1, oz + 40);
            }
        }
    }

    private static void spawnSlagBrute(ServerLevel sl, int x, int y, int z, boolean boss) {
        SlagBruteEntity e = ModEntities.SLAG_BRUTE.get().create(sl);
        if (e == null) return;
        e.moveTo(x + 0.5D, y, z + 0.5D, 180.0F, 0.0F);
        e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.STRUCTURE, null, null);
        e.setPersistenceRequired();
        if (boss) {
            e.setCustomName(Component.literal("Надзиратель Шлака").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            e.setHealth(e.getMaxHealth());
        }
        sl.addFreshEntity(e);
    }

    private static void spawnCryoShade(ServerLevel sl, int x, int y, int z, boolean boss) {
        CryoShadeEntity e = ModEntities.CRYO_SHADE.get().create(sl);
        if (e == null) return;
        e.moveTo(x + 0.5D, y, z + 0.5D, 180.0F, 0.0F);
        e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.STRUCTURE, null, null);
        e.setPersistenceRequired();
        if (boss) {
            e.setCustomName(Component.literal("Архивариус Холода").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        }
        sl.addFreshEntity(e);
    }

    private static void spawnBroodMatriarch(ServerLevel sl, int x, int y, int z) {
        BroodMatriarchEntity e = ModEntities.BROOD_MATRIARCH.get().create(sl);
        if (e == null) return;
        e.moveTo(x + 0.5D, y, z + 0.5D, 180.0F, 0.0F);
        e.finalizeSpawn(sl, sl.getCurrentDifficultyAt(e.blockPosition()), MobSpawnType.STRUCTURE, null, null);
        e.setPersistenceRequired();
        e.setCustomName(Component.literal("Матка Выводка").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        sl.addFreshEntity(e);
    }

    private static void spawnCinder(ServerLevel sl, int x, int y, int z) {
        CinderStalkerEntity e = ModEntities.CINDER_STALKER.get().create(sl);
        if (e == null) return;
        e.moveTo(x + 0.5D, y, z + 0.5D, 180.0F, 0.0F);
        e.setPersistenceRequired();
        sl.addFreshEntity(e);
    }

    private static void spawnWraith(ServerLevel sl, int x, int y, int z) {
        RailWraithEntity e = ModEntities.RAIL_WRAITH.get().create(sl);
        if (e == null) return;
        e.moveTo(x + 0.5D, y, z + 0.5D, 180.0F, 0.0F);
        e.setPersistenceRequired();
        sl.addFreshEntity(e);
    }

    private static void spawnTick(ServerLevel sl, int x, int y, int z) {
        RailTickEntity e = ModEntities.RAIL_TICK.get().create(sl);
        if (e == null) return;
        e.moveTo(x + 0.5D, y, z + 0.5D, 180.0F, 0.0F);
        e.setPersistenceRequired();
        sl.addFreshEntity(e);
    }

    private static void placeDungeonLoot(ServerLevel level, BlockPos pos, Direction facing,
                                         DungeonType type, int tier, boolean vaultChest, RandomSource rng) {
        Block containerBlock = vaultChest ? ModBlocks.SUPPLY_LOCKER.get() : ModBlocks.CARGO_CRATE.get();
        BlockState st = containerBlock.defaultBlockState();
        if (st.hasProperty(HorizontalDirectionalBlock.FACING)) {
            st = st.setValue(HorizontalDirectionalBlock.FACING, facing);
        }
        level.setBlock(pos, st, 3);
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof Container inv)) return;

        int slot = 0;
        if (vaultChest) {
            // Guaranteed Tier-2 progression reward!
            inv.setItem(slot++, new ItemStack(ModItems.ABYSS_ALLOY.get(), rng.nextIntBetweenInclusive(2, 4 + Math.min(2, tier / 2))));
            inv.setItem(slot++, new ItemStack(ModItems.ABYSS_CORE.get(), rng.nextIntBetweenInclusive(1, 2)));
            inv.setItem(slot++, new ItemStack(ModItems.ABYSS_SCRAP.get(), rng.nextIntBetweenInclusive(4, 7)));
            inv.setItem(slot++, new ItemStack(ModItems.REFINED_FUEL_CELL.get(), rng.nextIntBetweenInclusive(1, 3)));
            inv.setItem(slot++, new ItemStack(ModItems.MED_INJECTOR.get(), rng.nextIntBetweenInclusive(1, 2)));
            // Archetype signature bonus drop!
            switch (type) {
                case REACTOR_VAULT -> {
                    inv.setItem(slot++, new ItemStack(ModItems.COAL_BRIQUETTE.get(), rng.nextIntBetweenInclusive(4, 7)));
                    if (rng.nextFloat() < 0.45F) {
                        inv.setItem(slot++, new ItemStack(rng.nextBoolean()
                                ? ModItems.RAIL_SCRAP_CHESTPLATE.get()
                                : ModItems.ABYSS_EXO_HELMET.get(), 1));
                    }
                    if (rng.nextFloat() < 0.25F) {
                        inv.setItem(slot++, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
                    }
                }
                case CRYO_ARCHIVE -> {
                    inv.setItem(slot++, new ItemStack(ModItems.OXYGEN_CANISTER.get(), rng.nextIntBetweenInclusive(2, 3)));
                    if (rng.nextFloat() < 0.45F) {
                        inv.setItem(slot++, new ItemStack(rng.nextBoolean()
                                ? ModItems.ABYSS_EXO_BOOTS.get()
                                : ModItems.RAIL_SCRAP_HELMET.get(), 1));
                    }
                    inv.setItem(slot++, new ItemStack(ModItems.SIGNAL_FLARE.get(), rng.nextIntBetweenInclusive(2, 3)));
                }
                case NEST_MINE -> {
                    inv.setItem(slot++, new ItemStack(ModItems.RATION_PACK.get(), rng.nextIntBetweenInclusive(2, 4)));
                    if (rng.nextFloat() < 0.45F) {
                        inv.setItem(slot++, new ItemStack(rng.nextBoolean()
                                ? ModItems.ABYSS_EXO_LEGGINGS.get()
                                : ModItems.RAIL_SCRAP_LEGGINGS.get(), 1));
                    }
                    if (rng.nextFloat() < 0.20F) {
                        inv.setItem(slot++, new ItemStack(ModItems.REVIVE_BEACON.get(), 1));
                    }
                }
            }
        } else {
            // Side-room meaningful tactical loot (strictly balanced, no trash flooding)
            inv.setItem(slot++, new ItemStack(ModItems.ABYSS_SCRAP.get(), rng.nextIntBetweenInclusive(2, 4)));
            if (rng.nextFloat() < 0.65F) {
                inv.setItem(slot++, new ItemStack(ModItems.ABYSS_ALLOY.get(), 1));
            }
            if (rng.nextFloat() < 0.65F) {
                inv.setItem(slot++, new ItemStack(type == DungeonType.CRYO_ARCHIVE
                        ? ModItems.OXYGEN_CANISTER.get() : ModItems.COAL_BRIQUETTE.get(),
                        rng.nextIntBetweenInclusive(1, 3)));
            }
            if (rng.nextFloat() < 0.40F) {
                inv.setItem(slot++, new ItemStack(ModItems.MED_INJECTOR.get(), 1));
            }
            if (rng.nextFloat() < 0.35F) {
                inv.setItem(slot++, new ItemStack(ModItems.RATION_PACK.get(), 1));
            }
        }
    }

    private static void decorateCenterpiece(ServerLevel level, int cx, int oy, int cz,
                                            DungeonType type, Palette pal) {
        switch (type) {
            case REACTOR_VAULT -> {
                // Caged glowing magma reactor core column
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean edge = Math.abs(dx) == 1 || Math.abs(dz) == 1;
                        level.setBlock(new BlockPos(cx + dx, oy, cz + dz),
                                edge ? ModBlocks.HAZARD_STEEL.get().defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
                    }
                }
                for (int y = 1; y <= 7; y++) {
                    level.setBlock(new BlockPos(cx, oy + y, cz),
                            (y % 2 == 0) ? Blocks.SHROOMLIGHT.defaultBlockState() : Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
                }
                for (int dx : new int[]{-1, 1}) {
                    for (int dz : new int[]{-1, 1}) {
                        for (int y = 1; y <= 7; y++) {
                            level.setBlock(new BlockPos(cx + dx, oy + y, cz + dz), Blocks.IRON_BARS.defaultBlockState(), 2);
                        }
                    }
                }
            }
            case CRYO_ARCHIVE -> {
                // Frozen cryo-monolith with sea lanterns and blue ice
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= 2) {
                            level.setBlock(new BlockPos(cx + dx, oy, cz + dz), Blocks.BLUE_ICE.defaultBlockState(), 2);
                        }
                    }
                }
                for (int y = 1; y <= 6; y++) {
                    level.setBlock(new BlockPos(cx, oy + y, cz),
                            y == 3 || y == 5 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState(), 2);
                }
            }
            case NEST_MINE -> {
                // Parasite chitin hive column with spore/emerald-tinted glow
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= 2) {
                            level.setBlock(new BlockPos(cx + dx, oy, cz + dz), Blocks.MOSS_BLOCK.defaultBlockState(), 2);
                        }
                    }
                }
                for (int y = 1; y <= 7; y++) {
                    level.setBlock(new BlockPos(cx, oy + y, cz),
                            y == 3 ? Blocks.VERDANT_FROGLIGHT.defaultBlockState() : Blocks.SCULK.defaultBlockState(), 2);
                }
                level.setBlock(new BlockPos(cx + 1, oy + 1, cz), Blocks.COBWEB.defaultBlockState(), 2);
                level.setBlock(new BlockPos(cx - 1, oy + 1, cz + 1), Blocks.COBWEB.defaultBlockState(), 2);
            }
        }
    }

    private static void decorateSideRoom(ServerLevel level, int cx, int oy, int cz,
                                         DungeonType type, Palette pal, RandomSource rng, boolean west) {
        int dir = west ? -1 : 1;
        for (int dz = -2; dz <= 2; dz += 2) {
            BlockPos p = new BlockPos(cx + dir, oy + 1, cz + dz);
            if (type == DungeonType.REACTOR_VAULT) {
                level.setBlock(p, Blocks.BLAST_FURNACE.defaultBlockState(), 2);
                level.setBlock(p.above(), Blocks.COPPER_BLOCK.defaultBlockState(), 2);
            } else if (type == DungeonType.CRYO_ARCHIVE) {
                level.setBlock(p, Blocks.TINTED_GLASS.defaultBlockState(), 2);
                level.setBlock(p.above(), Blocks.SEA_LANTERN.defaultBlockState(), 2);
            } else {
                level.setBlock(p, Blocks.DARK_OAK_FENCE.defaultBlockState(), 2);
                if (rng.nextBoolean()) {
                    level.setBlock(p.above(), Blocks.COBWEB.defaultBlockState(), 2);
                }
            }
        }
        level.setBlock(new BlockPos(cx, oy + 5, cz), pal.lamp, 2);
    }

    private static void buildBoxRoom(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1,
                                     Palette pal, RandomSource rng) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
                for (int z = z0; z <= z1; z++) {
                    m.set(x, y, z);
                    boolean isFloor = (y == y0);
                    boolean isCeil = (y == y1);
                    boolean isWall = (x == x0 || x == x1 || z == z0 || z == z1);
                    if (isFloor) {
                        BlockState f = ((x + z) % 5 == 0) ? pal.floorAccent : pal.floor;
                        level.setBlock(m, f, 2);
                    } else if (isCeil) {
                        level.setBlock(m, pal.ceiling, 2);
                    } else if (isWall) {
                        boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
                        if (corner) {
                            level.setBlock(m, pal.pillar, 2);
                        } else if (y == y0 + 1) {
                            level.setBlock(m, pal.trim, 2);
                        } else {
                            level.setBlock(m, rng.nextInt(5) == 0 ? pal.wallAlt : pal.wall, 2);
                        }
                    } else {
                        level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private static void carveCorridorZ(ServerLevel level, int cx, int oy, int z0, int z1,
                                       int halfW, int height, Palette pal, RandomSource rng) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int z = z0; z <= z1; z++) {
            for (int dx = -halfW; dx <= halfW; dx++) {
                for (int dy = 0; dy <= height; dy++) {
                    m.set(cx + dx, oy + dy, z);
                    boolean wall = Math.abs(dx) == halfW;
                    if (dy == 0) {
                        level.setBlock(m, dx == 0 ? pal.floorAccent : pal.floor, 2);
                    } else if (dy == height) {
                        level.setBlock(m, (dx == 0 && z % 4 == 0) ? pal.lamp : pal.ceiling, 2);
                    } else if (wall) {
                        level.setBlock(m, (z % 3 == 0) ? pal.pillar : (rng.nextInt(4) == 0 ? pal.wallAlt : pal.wall), 2);
                    } else {
                        level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private static void carveCorridorX(ServerLevel level, int x0, int x1, int oy, int cz,
                                       int halfW, int height, Palette pal, RandomSource rng) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int dz = -halfW; dz <= halfW; dz++) {
                for (int dy = 0; dy <= height; dy++) {
                    m.set(x, oy + dy, cz + dz);
                    boolean wall = Math.abs(dz) == halfW;
                    if (dy == 0) {
                        level.setBlock(m, dz == 0 ? pal.floorAccent : pal.floor, 2);
                    } else if (dy == height) {
                        level.setBlock(m, (dz == 0 && x % 3 == 0) ? pal.lamp : pal.ceiling, 2);
                    } else if (wall) {
                        level.setBlock(m, (x % 3 == 0) ? pal.pillar : (rng.nextInt(4) == 0 ? pal.wallAlt : pal.wall), 2);
                    } else {
                        level.setBlock(m, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
    }

    private record Palette(
            BlockState floor,
            BlockState floorAccent,
            BlockState wall,
            BlockState wallAlt,
            BlockState trim,
            BlockState pillar,
            BlockState ceiling,
            BlockState lamp
    ) {}

    private static Palette paletteFor(DungeonType type) {
        return switch (type) {
            case REACTOR_VAULT -> new Palette(
                    Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                    Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState(),
                    Blocks.DEEPSLATE_BRICKS.defaultBlockState(),
                    Blocks.OXIDIZED_CUT_COPPER.defaultBlockState(),
                    ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState(),
                    Blocks.POLISHED_BASALT.defaultBlockState(),
                    Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    Blocks.SHROOMLIGHT.defaultBlockState()
            );
            case CRYO_ARCHIVE -> new Palette(
                    Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                    Blocks.PACKED_ICE.defaultBlockState(),
                    Blocks.PRISMARINE_BRICKS.defaultBlockState(),
                    Blocks.BLUE_ICE.defaultBlockState(),
                    Blocks.DARK_PRISMARINE.defaultBlockState(),
                    Blocks.IRON_BLOCK.defaultBlockState(),
                    Blocks.DEEPSLATE_TILES.defaultBlockState(),
                    Blocks.SEA_LANTERN.defaultBlockState()
            );
            case NEST_MINE -> new Palette(
                    Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
                    Blocks.SCULK.defaultBlockState(),
                    Blocks.TUFF.defaultBlockState(),
                    Blocks.MOSSY_COBBLESTONE.defaultBlockState(),
                    Blocks.DARK_OAK_PLANKS.defaultBlockState(),
                    Blocks.SPRUCE_LOG.defaultBlockState(),
                    Blocks.DEEPSLATE.defaultBlockState(),
                    Blocks.VERDANT_FROGLIGHT.defaultBlockState()
            );
        };
    }
}
