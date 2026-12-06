package com.deadreckoning.world;

import com.deadreckoning.entity.CinderStalkerEntity;
import com.deadreckoning.entity.RailTickEntity;
import com.deadreckoning.entity.RailWraithEntity;
import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.registry.ModEntities;
import com.deadreckoning.registry.ModItems;
import com.deadreckoning.train.BlackBoxBlock;
import com.deadreckoning.train.CatenaryStrutBlock;
import com.deadreckoning.train.SignalLampBlock;
import com.deadreckoning.train.TrackSwitchBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Dynamically spawns explorable canyon platforms, catwalk bridges, fuel depots,
 * fiery left-wall Lava Forge alcoves, misty right-wall Waterfall Watchtower vaults,
 * and interactive Track Switch signal gates along the +X Abyssal Viaduct.
 */
public final class CanyonPoiGenerator {
    private static final int SECTOR_SPACING = 56;
    private static final int DECK_Y = AbyssCanyonChunkGenerator.VIADUCT_DECK_Y;

    private CanyonPoiGenerator() {
    }

    public static int tickGenerateAhead(ServerLevel level, GameStateSavedData state, int anchorX, int maxPerTick) {
        int generated = 0;

        // Build the monumental Final Extraction Terminal when playing in Finite Map Mode!
        if (!state.isInfiniteMode() && !state.isFinishTerminalBuilt()) {
            int targetX = state.getStartX() + state.getTargetDistanceMeters();
            if (anchorX + 128 >= targetX && level.isLoaded(new BlockPos(targetX, DECK_Y, 0))) {
                CanyonResetManager.clearPoiZone(level, targetX);
                buildFinishTerminal(level, targetX);
                state.setFinishTerminalBuilt(true);
            }
        }

        while (generated < maxPerTick && state.getNextPoiSectorX() <= anchorX + 128) {
            int sx = state.getNextPoiSectorX();
            if (!level.isLoaded(new BlockPos(sx, DECK_Y, 0))) {
                break;
            }
            // Don't overwrite the Final Extraction Terminal if finite mode
            if (!state.isInfiniteMode()) {
                int targetX = state.getStartX() + state.getTargetDistanceMeters();
                if (Math.abs(sx - targetX) < 32 || sx > targetX + 16) {
                    state.advancePoiSector(SECTOR_SPACING);
                    continue;
                }
            }
            // Scrub any lingering previous-run POI/corruption at this X before generating fresh!
            if (state.getRunSeedOffset() > 0) {
                CanyonResetManager.clearPoiZone(level, sx);
            }
            state.recordMaxExploredX(sx);

            int idx = state.getPoiSectorIndex();
            long salt = state.getRunSeedOffset() * 0x9E3779B97F4A7C15L;
            RandomSource rnd = RandomSource.create(level.getSeed() ^ salt ^ (sx * 9187231L + idx * 173L));

            // Every 3rd sector (if SWITCHES enabled): spawn a high-clearance Track Switch Gate + side lever tower!
            // Otherwise rotate & randomize across POIs, 5 themed procedural Small Dungeons, and HUGE 2-floor Boss Mega-Dungeons!
            if (state.isSwitchesEnabled() && idx > 0 && idx % 3 == 0) {
                buildTrackSwitchGate(level, state, sx, rnd, (idx % 6 == 0) ? -1 : 1);
            } else {
                int slot = Math.floorMod(idx + state.getRunSeedOffset() * 2, 10);
                boolean dung = state.isDungeonsEnabled();
                switch (slot) {
                    case 0 -> buildFuelDepotStation(level, sx, rnd);
                    case 1 -> {
                        if (dung) buildDungeonEntrance(level, state, sx, rnd, DungeonType.byIndex(rnd.nextInt(5)), -1, idx, false);
                        else buildFuelDepotStation(level, sx, rnd);
                    }
                    case 2 -> buildDerailmentWreck(level, state, sx, rnd, 1);
                    case 3 -> buildLavaForgeCatwalk(level, state, sx, rnd);
                    case 4 -> {
                        if (dung) buildDungeonEntrance(level, state, sx, rnd, DungeonType.byIndex(rnd.nextInt(5)), 1, idx, false);
                        else buildGantryRefuelCrane(level, state, sx, rnd);
                    }
                    case 5 -> buildGantryRefuelCrane(level, state, sx, rnd);
                    case 6 -> buildWaterfallBastionBridge(level, state, sx, rnd);
                    case 7 -> {
                        // Every full rotation includes a HUGE 2-FLOOR BOSS MEGA-DUNGEON!
                        if (dung) buildDungeonEntrance(level, state, sx, rnd, DungeonType.byIndex(rnd.nextInt(5)), (idx & 1) == 0 ? 1 : -1, idx, true);
                        else buildSignalRelayOutpost(level, state, sx, rnd, -1);
                    }
                    case 8 -> {
                        if (dung) buildDungeonEntrance(level, state, sx, rnd, DungeonType.ARMORY_BUNKER, -1, idx, false);
                        else buildDerailmentWreck(level, state, sx, rnd, -1);
                    }
                    default -> buildSignalRelayOutpost(level, state, sx, rnd, (idx & 1) == 0 ? 1 : -1);
                }
            }

            state.advancePoiSector(SECTOR_SPACING);
            generated++;
        }
        return generated;
    }

    /**
     * Monumental illuminated Final Extraction Archway & Victory Platform built at {@code targetDistanceMeters}
     * when playing in Finite Map Mode (1000..10000m)!
     */
    private static void buildFinishTerminal(ServerLevel level, int x) {
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState hazard = ModBlocks.HAZARD_STEEL.get().defaultBlockState();
        BlockState dark = ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState();
        BlockState emerald = Blocks.EMERALD_BLOCK.defaultBlockState();
        BlockState gold = Blocks.GOLD_BLOCK.defaultBlockState();
        BlockState lamp = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Wide side arrival platforms (z = ±5..±9) + tall victory gantry arch at DECK_Y + 9 (zero train collision!)
        for (int dx = -8; dx <= 8; dx++) {
            for (int side : new int[]{-1, 1}) {
                level.setBlock(new BlockPos(x + dx, DECK_Y + 1, side * 4), air, Block.UPDATE_CLIENTS);
                for (int step = 5; step <= 9; step++) {
                    level.setBlock(new BlockPos(x + dx, DECK_Y, side * step),
                            step == 5 ? hazard : (Math.abs(dx) <= 2 ? emerald : masonry), Block.UPDATE_CLIENTS);
                    for (int y = DECK_Y + 1; y <= DECK_Y + 8; y++) {
                        level.setBlock(new BlockPos(x + dx, y, side * step), air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        for (int side : new int[]{-1, 1}) {
            for (int y = DECK_Y + 1; y <= DECK_Y + 12; y++) {
                level.setBlock(new BlockPos(x - 1, y, side * 5), (y % 3 == 0) ? lamp : dark, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x, y, side * 5), (y % 2 == 0) ? emerald : gold, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x + 1, y, side * 5), (y % 3 == 0) ? lamp : dark, Block.UPDATE_CLIENTS);
            }
            level.setBlock(new BlockPos(x, DECK_Y + 13, side * 5), lamp, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, DECK_Y + 14, side * 5), lamp, Block.UPDATE_CLIENTS);
        }
        // Overhead green-gold beacon arch spanning z = -5..+5 at y = DECK_Y + 9..10
        for (int z = -5; z <= 5; z++) {
            level.setBlock(new BlockPos(x, DECK_Y + 9, z), (z % 2 == 0) ? lamp : emerald, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, DECK_Y + 10, z), gold, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Left (-Z) suspended wooden/iron catwalk plunging into the fiery Lava Forge cavern wall
     * with coal/iron ore caches, skeleton guards, and an optional spawner trap (TRAPS setting).
     */
    private static void buildLavaForgeCatwalk(ServerLevel level, GameStateSavedData state, int x, RandomSource rnd) {
        BlockState planks = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState fence = Blocks.DARK_OAK_FENCE.defaultBlockState();
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState ember = ModBlocks.EMBER_SLATE.get().defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState chain = Blocks.CHAIN.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Clear opening in viaduct north parapet at z = -4
        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(new BlockPos(x + dx, DECK_Y + 1, -4), air, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x + dx, DECK_Y + 2, -4), air, Block.UPDATE_CLIENTS);
        }

        // Suspended catwalk bridge from z = -5 to z = -14
        for (int z = -5; z >= -14; z--) {
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlock(new BlockPos(x + dx, DECK_Y, z), planks, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 1; y <= DECK_Y + 4; y++) {
                    level.setBlock(new BlockPos(x + dx, y, z), air, Block.UPDATE_CLIENTS);
                }
            }
            if ((z & 1) == 0) {
                level.setBlock(new BlockPos(x - 1, DECK_Y + 1, z), fence, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x + 1, DECK_Y + 1, z), fence, Block.UPDATE_CLIENTS);
            }
            if (z == -9) {
                level.setBlock(new BlockPos(x - 1, DECK_Y + 2, z), lantern, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 3; y <= DECK_Y + 14; y++) {
                    level.setBlock(new BlockPos(x + 1, y, z), chain, Block.UPDATE_CLIENTS);
                }
            }
        }

        // Recessed Lava Forge Loot Platform (z = -15 .. -21, x-3 .. x+3)
        for (int dx = -3; dx <= 3; dx++) {
            for (int z = -15; z >= -21; z--) {
                level.setBlock(new BlockPos(x + dx, DECK_Y, z), ((dx + z) & 2) == 0 ? ember : masonry, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 1; y <= DECK_Y + 5; y++) {
                    level.setBlock(new BlockPos(x + dx, y, z), air, Block.UPDATE_CLIENTS);
                }
            }
        }
        level.setBlock(new BlockPos(x - 3, DECK_Y + 1, -15), lantern, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x + 3, DECK_Y + 1, -15), lantern, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, DECK_Y + 1, -20), Blocks.BLAST_FURNACE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x - 2, DECK_Y + 1, -20), Blocks.DEEPSLATE_IRON_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x + 2, DECK_Y + 1, -20), Blocks.DEEPSLATE_COAL_ORE.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Rich Fuel & Ore Chests
        placeLootChest(level, new BlockPos(x - 1, DECK_Y + 1, -19), Direction.SOUTH, rnd, true);
        placeLootChest(level, new BlockPos(x + 1, DECK_Y + 1, -19), Direction.SOUTH, rnd, false);
        placeBlackBox(level, new BlockPos(x, DECK_Y + 1, -19), Direction.SOUTH, state.getPoiSectorIndex());

        // Optional fiery monster spawner when TRAPS setting is enabled (Photo #2 left spawners!)
        if (state.isTrapsEnabled()) {
            BlockPos spawnerPos = new BlockPos(x, DECK_Y + 1, -17);
            level.setBlock(spawnerPos, Blocks.SPAWNER.defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(spawnerPos) instanceof SpawnerBlockEntity sbe) {
                sbe.setEntityId(ModEntities.RAIL_WRAITH.get(), rnd);
                sbe.setChanged();
            }
        }

        spawnRailWraith(level, x - 2, DECK_Y + 1, -17);
        spawnCinderStalker(level, x + 2, DECK_Y + 1, -18);
        spawnRailTick(level, x, DECK_Y + 1, -10);
    }

    /**
     * Right (+Z) stone bridge leading to a damp fortified basalt Watchtower platform
     * with glowing red watcher eyes, medical/flare supply chests, and zombie guards.
     */
    private static void buildWaterfallBastionBridge(ServerLevel level, GameStateSavedData state, int x, RandomSource rnd) {
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState mossy = ModBlocks.MOSSY_ABYSS_STONE.get().defaultBlockState();
        BlockState wall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
        BlockState eye = ModBlocks.WATCHER_EYE.get().defaultBlockState();
        BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Clear opening in viaduct south parapet at z = +4
        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(new BlockPos(x + dx, DECK_Y + 1, 4), air, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x + dx, DECK_Y + 2, 4), air, Block.UPDATE_CLIENTS);
        }

        // Stone bridge from z = 5 to z = 14
        for (int z = 5; z <= 14; z++) {
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlock(new BlockPos(x + dx, DECK_Y, z), (z & 1) == 0 ? masonry : mossy, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 1; y <= DECK_Y + 4; y++) {
                    level.setBlock(new BlockPos(x + dx, y, z), air, Block.UPDATE_CLIENTS);
                }
            }
            if ((z & 1) == 1) {
                level.setBlock(new BlockPos(x - 1, DECK_Y + 1, z), wall, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x + 1, DECK_Y + 1, z), wall, Block.UPDATE_CLIENTS);
            }
            if (z == 9) {
                level.setBlock(new BlockPos(x + 1, DECK_Y + 2, z), lantern, Block.UPDATE_CLIENTS);
            }
        }

        // Fortified Watchtower Vault (z = 15 .. 21, x-3 .. x+3)
        for (int dx = -3; dx <= 3; dx++) {
            for (int z = 15; z <= 21; z++) {
                boolean outer = Math.abs(dx) == 3 || z == 21;
                level.setBlock(new BlockPos(x + dx, DECK_Y, z), mossy, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 1; y <= DECK_Y + 5; y++) {
                    if (outer && y <= DECK_Y + 4) {
                        BlockState bs = (z == 21 && (dx == -1 || dx == 1) && y == DECK_Y + 3) ? eye : masonry;
                        level.setBlock(new BlockPos(x + dx, y, z), bs, Block.UPDATE_CLIENTS);
                    } else if (y == DECK_Y + 5) {
                        level.setBlock(new BlockPos(x + dx, y, z), masonry, Block.UPDATE_CLIENTS);
                    } else {
                        level.setBlock(new BlockPos(x + dx, y, z), air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        level.setBlock(new BlockPos(x - 2, DECK_Y + 1, 15), lantern, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x + 2, DECK_Y + 1, 15), lantern, Block.UPDATE_CLIENTS);

        placeLootChest(level, new BlockPos(x, DECK_Y + 1, 19), Direction.NORTH, rnd, false);
        placeLootBarrel(level, new BlockPos(x - 2, DECK_Y + 1, 19), rnd);
        placeBlackBox(level, new BlockPos(x + 2, DECK_Y + 1, 19), Direction.NORTH, state.getPoiSectorIndex());

        if (state.isTrapsEnabled()) {
            BlockPos sp = new BlockPos(x + 2, DECK_Y + 1, 18);
            level.setBlock(sp, Blocks.SPAWNER.defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(sp) instanceof SpawnerBlockEntity sbe) {
                sbe.setEntityId(ModEntities.CINDER_STALKER.get(), rnd);
                sbe.setChanged();
            }
        }

        spawnCinderStalker(level, x - 1, DECK_Y + 1, 17);
        spawnRailWraith(level, x + 1, DECK_Y + 1, 17);
        spawnRailTick(level, x, DECK_Y + 1, 11);
    }

    /**
     * Abandoned dual-sided Fuel Depot Station right along the viaduct so players can top up coal fast.
     */
    private static void buildFuelDepotStation(ServerLevel level, int x, RandomSource rnd) {
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState hazard = ModBlocks.HAZARD_STEEL.get().defaultBlockState();
        BlockState strutY = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Y);
        BlockState roof = ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState air = Blocks.AIR.defaultBlockState();

        for (int side : new int[]{-1, 1}) {
            int zInner = side * 4;
            int zOuter = side * 7;
            int zMin = Math.min(zInner, zOuter);
            int zMax = Math.max(zInner, zOuter);

            for (int dx = -4; dx <= 4; dx++) {
                for (int z = zMin; z <= zMax; z++) {
                    level.setBlock(new BlockPos(x + dx, DECK_Y, z), z == zInner ? hazard : masonry, Block.UPDATE_CLIENTS);
                    for (int y = DECK_Y + 1; y <= DECK_Y + 4; y++) {
                        level.setBlock(new BlockPos(x + dx, y, z), air, Block.UPDATE_CLIENTS);
                    }
                    if (Math.abs(z) >= 5) {
                        level.setBlock(new BlockPos(x + dx, DECK_Y + 4, z), roof, Block.UPDATE_CLIENTS);
                    }
                }
                if (dx == -4 || dx == 4) {
                    for (int y = DECK_Y + 1; y <= DECK_Y + 3; y++) {
                        level.setBlock(new BlockPos(x + dx, y, zOuter), strutY, Block.UPDATE_CLIENTS);
                    }
                }
            }
            level.setBlock(new BlockPos(x, DECK_Y + 3, side * 6), lantern, Block.UPDATE_CLIENTS);
            placeLootBarrel(level, new BlockPos(x - 2, DECK_Y + 1, side * 6), rnd);
            placeLootBarrel(level, new BlockPos(x + 2, DECK_Y + 1, side * 6), rnd);
            if (side == 1) {
                placeLootChest(level, new BlockPos(x, DECK_Y + 1, 6), Direction.NORTH, rnd, true);
            } else {
                placeBlackBox(level, new BlockPos(x, DECK_Y + 1, -6), Direction.SOUTH, Math.abs(x / SECTOR_SPACING));
            }
        }
        if (rnd.nextFloat() < 0.70F) {
            spawnRailTick(level, x + 2, DECK_Y + 1, rnd.nextBoolean() ? -5 : 5);
        }
    }

    /**
     * Track Switch Signal Gate (when SWITCHES setting is ON): places a glowing red hazard barricade
     * across the viaduct track with a linked {@link TrackSwitchBlock} lever on a short side tower (~11m away).
     */
    private static void buildTrackSwitchGate(ServerLevel level, GameStateSavedData state, int x, RandomSource rnd, int side) {
        BlockState hazard = ModBlocks.HAZARD_STEEL.get().defaultBlockState();
        BlockState strutY = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Y);
        BlockState strutZ = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Z);
        BlockState sigRed = ModBlocks.SIGNAL_LAMP.get().defaultBlockState()
                .setValue(SignalLampBlock.FACING, Direction.WEST)
                .setValue(SignalLampBlock.SIGNAL, SignalLampBlock.SignalColor.RED);
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState planks = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // High-clearance gantry frame over the tracks (DR-1047 roof & smokestack reach y = DECK_Y + 7, z = ±2)
        // Side posts at z = ±4, crossbeam at DECK_Y + 9, signals at DECK_Y + 8 — generous clearance for VS2 physics!
        for (int y = DECK_Y + 1; y <= DECK_Y + 9; y++) {
            level.setBlock(new BlockPos(x, y, -4), strutY, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, y, 4), strutY, Block.UPDATE_CLIENTS);
        }
        for (int z = -4; z <= 4; z++) {
            level.setBlock(new BlockPos(x, DECK_Y + 9, z), strutZ, Block.UPDATE_CLIENTS);
        }
        // Dual bright RED stop signals high overhead facing approaching train
        level.setBlock(new BlockPos(x, DECK_Y + 8, -2), sigRed, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, DECK_Y + 8, 2), sigRed, Block.UPDATE_CLIENTS);

        // Removable hazard barricade beam across z = -1..+1, y = DECK_Y + 2..3 (leaves rail intact!)
        for (int z = -1; z <= 1; z++) {
            level.setBlock(new BlockPos(x, DECK_Y + 2, z), hazard, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, DECK_Y + 3, z), bars, Block.UPDATE_CLIENTS);
        }

        // Short side switch bridge & tower at z = side * 11
        level.setBlock(new BlockPos(x, DECK_Y + 1, side * 4), air, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x - 1, DECK_Y + 1, side * 4), air, Block.UPDATE_CLIENTS);
        for (int step = 5; step <= 11; step++) {
            int z = side * step;
            level.setBlock(new BlockPos(x, DECK_Y, z), planks, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x - 1, DECK_Y, z), planks, Block.UPDATE_CLIENTS);
            for (int y = DECK_Y + 1; y <= DECK_Y + 4; y++) {
                level.setBlock(new BlockPos(x, y, z), air, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x - 1, y, z), air, Block.UPDATE_CLIENTS);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int z = side * 12 + dz;
                level.setBlock(new BlockPos(x + dx, DECK_Y, z), masonry, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 1; y <= DECK_Y + 4; y++) {
                    level.setBlock(new BlockPos(x + dx, y, z), air, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Place the interactive TrackSwitchBlock lever + bonus loot chest!
        BlockPos switchPos = new BlockPos(x, DECK_Y + 1, side * 12);
        level.setBlock(switchPos, ModBlocks.TRACK_SWITCH.get().defaultBlockState()
                .setValue(TrackSwitchBlock.FACING, side < 0 ? Direction.SOUTH : Direction.NORTH)
                .setValue(TrackSwitchBlock.OPEN, false), Block.UPDATE_ALL);
        level.setBlock(switchPos.above(), sigRed, Block.UPDATE_CLIENTS);
        placeLootChest(level, new BlockPos(x - 2, DECK_Y + 1, side * 12), Direction.EAST, rnd, true);

        spawnCinderStalker(level, x + 1, DECK_Y + 1, side * 11);
        spawnRailWraith(level, x + 1, DECK_Y + 1, side * 13);
        spawnRailTick(level, x - 1, DECK_Y + 1, side * 7);

        state.registerClosedGate(x);
    }

    /**
     * Clears the red hazard barricade beam (and any legacy low v2.3 gantry crossbeam/lamps blocking
     * DR-1047's roof/smokestack up to {@code DECK_Y + 7}) on the viaduct closest to {@code switchX},
     * and flips its overhead signal lamps to bright GREEN.
     */
    public static int openGateNear(ServerLevel level, int switchX) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState sigGreen = ModBlocks.SIGNAL_LAMP.get().defaultBlockState()
                .setValue(SignalLampBlock.FACING, Direction.WEST)
                .setValue(SignalLampBlock.SIGNAL, SignalLampBlock.SignalColor.GREEN);

        int foundX = switchX;
        for (int x = switchX - 7; x <= switchX + 7; x++) {
            boolean hasGateHere = false;
            for (int y = DECK_Y + 2; y <= DECK_Y + 6; y++) {
                BlockState st = level.getBlockState(new BlockPos(x, y, 0));
                if (st.is(ModBlocks.HAZARD_STEEL.get()) || st.is(Blocks.IRON_BARS) || st.is(ModBlocks.CATENARY_STRUT.get())) {
                    hasGateHere = true;
                    break;
                }
            }
            if (!hasGateHere) {
                // Also flip high v2.4 signals if present without middle blocks
                for (int z : new int[]{-2, 2}) {
                    BlockPos spHigh = new BlockPos(x, DECK_Y + 8, z);
                    if (level.getBlockState(spHigh).is(ModBlocks.SIGNAL_LAMP.get())) {
                        level.setBlock(spHigh, sigGreen, Block.UPDATE_ALL);
                        foundX = x;
                    }
                }
                continue;
            }

            foundX = x;
            // Clear the entire locomotive envelope (z = -3..+3, y = DECK_Y + 2..7) leaving track rails at DECK_Y+1 intact!
            for (int z = -3; z <= 3; z++) {
                for (int y = DECK_Y + 2; y <= DECK_Y + 7; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState bs = level.getBlockState(p);
                    if (bs.is(ModBlocks.HAZARD_STEEL.get())
                            || bs.is(Blocks.IRON_BARS)
                            || bs.is(ModBlocks.CATENARY_STRUT.get())
                            || bs.is(ModBlocks.SIGNAL_LAMP.get())) {
                        level.setBlock(p, air, Block.UPDATE_ALL);
                    }
                }
            }
            // Flip overhead v2.4 signal lamps (DECK_Y + 8) to bright GREEN!
            for (int z : new int[]{-2, 2}) {
                BlockPos spHigh = new BlockPos(x, DECK_Y + 8, z);
                if (level.getBlockState(spHigh).is(ModBlocks.SIGNAL_LAMP.get())) {
                    level.setBlock(spHigh, sigGreen, Block.UPDATE_ALL);
                }
            }
        }
        return foundX;
    }

    /**
     * Subterranean Dungeon Airlock Entrance connected to the viaduct via an armored side bridge.
     * Distinct architectural silhouette & lighting per {@link DungeonType}!
     */
    private static void buildDungeonEntrance(ServerLevel level, GameStateSavedData state, int x,
                                             RandomSource rnd, DungeonType type, int side, int sectorIdx, boolean isLarge) {
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState hazard = ModBlocks.HAZARD_STEEL.get().defaultBlockState();
        BlockState wallBlock = switch (type) {
            case REACTOR_VAULT -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            case CRYO_ARCHIVE -> Blocks.PRISMARINE_BRICKS.defaultBlockState();
            case NEST_MINE -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            case ARMORY_BUNKER -> ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState();
            case VOID_LAB -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        };
        BlockState accent = switch (type) {
            case REACTOR_VAULT -> ModBlocks.EMBER_SLATE.get().defaultBlockState();
            case CRYO_ARCHIVE -> Blocks.BLUE_ICE.defaultBlockState();
            case NEST_MINE -> Blocks.MOSS_BLOCK.defaultBlockState();
            case ARMORY_BUNKER -> ModBlocks.TRAIN_HULL_CRIMSON.get().defaultBlockState();
            case VOID_LAB -> Blocks.AMETHYST_BLOCK.defaultBlockState();
        };
        BlockState lamp = switch (type) {
            case REACTOR_VAULT -> Blocks.SHROOMLIGHT.defaultBlockState();
            case CRYO_ARCHIVE -> Blocks.SEA_LANTERN.defaultBlockState();
            case NEST_MINE -> Blocks.VERDANT_FROGLIGHT.defaultBlockState();
            case ARMORY_BUNKER -> Blocks.REDSTONE_BLOCK.defaultBlockState();
            case VOID_LAB -> Blocks.PEARLESCENT_FROGLIGHT.defaultBlockState();
        };
        BlockState air = Blocks.AIR.defaultBlockState();

        // Parapet entry gap at z = side * 4
        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(new BlockPos(x + dx, DECK_Y + 1, side * 4), air, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x + dx, DECK_Y + 2, side * 4), air, Block.UPDATE_CLIENTS);
        }
        // Short beacon columns marking the dungeon turnoff right on the viaduct rim
        level.setBlock(new BlockPos(x - 2, DECK_Y + 2, side * 4), hazard, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x - 2, DECK_Y + 3, side * 4), lamp, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x + 2, DECK_Y + 2, side * 4), hazard, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x + 2, DECK_Y + 3, side * 4), lamp, Block.UPDATE_CLIENTS);

        // Reinforced bridge from z = side * 5 .. side * 11
        for (int step = 5; step <= 11; step++) {
            int z = side * step;
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlock(new BlockPos(x + dx, DECK_Y, z), dx == 0 ? wallBlock : masonry, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 1; y <= DECK_Y + 4; y++) {
                    level.setBlock(new BlockPos(x + dx, y, z), air, Block.UPDATE_CLIENTS);
                }
            }
            if ((step & 1) == 1) {
                level.setBlock(new BlockPos(x - 1, DECK_Y + 1, z), Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x + 1, DECK_Y + 1, z), Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        // Bunker headhouse platform (zCenter = side * 15, 7x7)
        int zc = side * 15;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean rim = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                boolean doorSide = (side < 0 && dz == 3 && Math.abs(dx) <= 1) || (side > 0 && dz == -3 && Math.abs(dx) <= 1);
                level.setBlock(new BlockPos(x + dx, DECK_Y, zc + dz),
                        (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? hazard : wallBlock, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 1; y <= DECK_Y + 5; y++) {
                    if (y == DECK_Y + 5) {
                        level.setBlock(new BlockPos(x + dx, y, zc + dz),
                                (dx == 0 && dz == 0) ? lamp : wallBlock, Block.UPDATE_CLIENTS);
                    } else if (rim && !doorSide) {
                        boolean corner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                        level.setBlock(new BlockPos(x + dx, y, zc + dz),
                                corner && y == DECK_Y + 3 ? lamp : (y == DECK_Y + 2 ? accent : wallBlock), Block.UPDATE_CLIENTS);
                    } else {
                        level.setBlock(new BlockPos(x + dx, y, zc + dz), air, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        // Tall surface beacon mast visible from the locomotive cab! (Golden crown & double height for MEGA-DUNGEONS!)
        int mastTop = isLarge ? DECK_Y + 14 : DECK_Y + 10;
        for (int y = DECK_Y + 6; y <= mastTop; y++) {
            BlockState mb = (y == mastTop) ? lamp
                    : (isLarge && y >= mastTop - 2 ? Blocks.GOLD_BLOCK.defaultBlockState()
                    : ModBlocks.CATENARY_STRUT.get().defaultBlockState());
            level.setBlock(new BlockPos(x, y, zc), mb, Block.UPDATE_CLIENTS);
        }
        if (isLarge) {
            level.setBlock(new BlockPos(x - 1, mastTop, zc), lamp, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x + 1, mastTop, zc), lamp, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, DECK_Y + 6, zc - 2), Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, DECK_Y + 6, zc + 2), Blocks.GOLD_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        // Place interactive DungeonPortalBlock elevator hatch in center of the bunker
        BlockPos portalPos = new BlockPos(x, DECK_Y + 1, zc);
        level.setBlock(portalPos, ModBlocks.DUNGEON_PORTAL.get().defaultBlockState()
                .setValue(DungeonPortalBlock.DUNGEON_KIND, type.getIndex())
                .setValue(DungeonPortalBlock.IS_EXIT, false), Block.UPDATE_ALL);
        if (level.getBlockEntity(portalPos) instanceof DungeonPortalBlockEntity pbe) {
            int dungeonId = state.allocateDungeonId();
            int tier = Math.max(1, MobScalingHelper.computeTier(Math.max(0, x)) + 1);
            pbe.configureEntrance(dungeonId, type, tier, isLarge);
        }

        // Entry crate + guardian patrol outside dungeon entrance
        placeLootBarrel(level, new BlockPos(x - 2, DECK_Y + 1, zc), rnd);
        if (type == DungeonType.REACTOR_VAULT || type == DungeonType.ARMORY_BUNKER) {
            spawnCinderStalker(level, x + 2, DECK_Y + 1, zc - side);
            spawnCinderStalker(level, x - 1, DECK_Y + 1, zc - side * 2);
        } else if (type == DungeonType.CRYO_ARCHIVE || type == DungeonType.VOID_LAB) {
            spawnRailWraith(level, x + 2, DECK_Y + 1, zc - side);
            spawnCinderStalker(level, x - 1, DECK_Y + 1, zc - side * 2);
        } else {
            spawnRailTick(level, x + 2, DECK_Y + 1, zc - side);
            spawnRailTick(level, x, DECK_Y + 1, zc - side * 2);
            spawnRailTick(level, x - 2, DECK_Y + 1, zc - side);
        }
    }

    /**
     * Wrecked rusted cargo car perched beside the viaduct on a shattered siding with a black box & salvage crate.
     */
    private static void buildDerailmentWreck(ServerLevel level, GameStateSavedData state, int x, RandomSource rnd, int side) {
        BlockState dark = ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState();
        BlockState crimson = ModBlocks.TRAIN_HULL_CRIMSON.get().defaultBlockState();
        BlockState hazard = ModBlocks.HAZARD_STEEL.get().defaultBlockState();
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        for (int dx = -5; dx <= 5; dx++) {
            level.setBlock(new BlockPos(x + dx, DECK_Y + 1, side * 4), air, Block.UPDATE_CLIENTS);
            for (int step = 5; step <= 9; step++) {
                int z = side * step;
                if (rnd.nextFloat() < 0.88F || step <= 7) {
                    level.setBlock(new BlockPos(x + dx, DECK_Y, z), step == 5 ? hazard : masonry, Block.UPDATE_CLIENTS);
                }
                for (int y = DECK_Y + 1; y <= DECK_Y + 5; y++) {
                    level.setBlock(new BlockPos(x + dx, y, z), air, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Broken half-open railcar body at z = side * 6..8
        for (int dx = -4; dx <= 4; dx++) {
            for (int step = 6; step <= 8; step++) {
                int z = side * step;
                boolean sideWall = step == 8 || (step == 6 && Math.abs(dx) >= 2);
                boolean endWall = Math.abs(dx) == 4;
                level.setBlock(new BlockPos(x + dx, DECK_Y + 1, z), dark, Block.UPDATE_CLIENTS);
                if (sideWall || endWall) {
                    if (rnd.nextFloat() < 0.78F) level.setBlock(new BlockPos(x + dx, DECK_Y + 2, z), crimson, Block.UPDATE_CLIENTS);
                    if (rnd.nextFloat() < 0.62F) level.setBlock(new BlockPos(x + dx, DECK_Y + 3, z), dark, Block.UPDATE_CLIENTS);
                }
                if (rnd.nextFloat() < 0.55F && dx < 3) {
                    level.setBlock(new BlockPos(x + dx, DECK_Y + 4, z), dark, Block.UPDATE_CLIENTS);
                }
            }
        }
        int zMid = side * 7;
        level.setBlock(new BlockPos(x - 3, DECK_Y + 2, zMid), Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x + 2, DECK_Y + 2, zMid), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        placeLootBarrel(level, new BlockPos(x - 1, DECK_Y + 2, zMid), rnd);
        placeBlackBox(level, new BlockPos(x + 1, DECK_Y + 2, zMid), side > 0 ? Direction.NORTH : Direction.SOUTH, state.getPoiSectorIndex());
        spawnRailTick(level, x, DECK_Y + 2, side * 5);
        spawnCinderStalker(level, x + 3, DECK_Y + 1, side * 6);
    }

    /**
     * Tall overhead industrial refueling crane spanning the viaduct at safe high clearance ({@code DECK_Y + 9}).
     */
    private static void buildGantryRefuelCrane(ServerLevel level, GameStateSavedData state, int x, RandomSource rnd) {
        BlockState strutY = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Y);
        BlockState strutZ = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Z);
        BlockState hazard = ModBlocks.HAZARD_STEEL.get().defaultBlockState();
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState copper = Blocks.OXIDIZED_CUT_COPPER.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // High crane towers at z = ±5 (zero collision with DR-1047!)
        for (int side : new int[]{-1, 1}) {
            for (int dx = -2; dx <= 2; dx++) {
                level.setBlock(new BlockPos(x + dx, DECK_Y + 1, side * 4), air, Block.UPDATE_CLIENTS);
                for (int step = 5; step <= 8; step++) {
                    level.setBlock(new BlockPos(x + dx, DECK_Y, side * step), step == 5 ? hazard : masonry, Block.UPDATE_CLIENTS);
                    for (int y = DECK_Y + 1; y <= DECK_Y + 4; y++) {
                        level.setBlock(new BlockPos(x + dx, y, side * step), air, Block.UPDATE_CLIENTS);
                    }
                }
            }
            for (int y = DECK_Y + 1; y <= DECK_Y + 10; y++) {
                level.setBlock(new BlockPos(x - 2, y, side * 5), strutY, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x + 2, y, side * 5), strutY, Block.UPDATE_CLIENTS);
            }
        }
        for (int z = -5; z <= 5; z++) {
            level.setBlock(new BlockPos(x - 2, DECK_Y + 10, z), strutZ, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x + 2, DECK_Y + 10, z), strutZ, Block.UPDATE_CLIENTS);
            if (Math.abs(z) <= 2) {
                level.setBlock(new BlockPos(x, DECK_Y + 10, z), copper, Block.UPDATE_CLIENTS);
            }
        }
        // Fuel silo tank on north platform + single fuel locker on south platform
        for (int y = DECK_Y + 1; y <= DECK_Y + 5; y++) {
            level.setBlock(new BlockPos(x, y, -7), copper, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x - 1, y, -7), copper, Block.UPDATE_CLIENTS);
        }
        level.setBlock(new BlockPos(x, DECK_Y + 6, -7), Blocks.SHROOMLIGHT.defaultBlockState(), Block.UPDATE_CLIENTS);
        placeLootChest(level, new BlockPos(x, DECK_Y + 1, 7), Direction.NORTH, rnd, true);
        placeLootBarrel(level, new BlockPos(x + 1, DECK_Y + 1, -6), rnd);
        spawnRailWraith(level, x, DECK_Y + 1, 6);
    }

    /**
     * Elevated steel Signal Relay Outpost on a short side catwalk with glowing twin antennas & watcher turret.
     */
    private static void buildSignalRelayOutpost(ServerLevel level, GameStateSavedData state, int x, RandomSource rnd, int side) {
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState strutY = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Y);
        BlockState dark = ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        for (int dx = -1; dx <= 1; dx++) {
            level.setBlock(new BlockPos(x + dx, DECK_Y + 1, side * 4), air, Block.UPDATE_CLIENTS);
        }
        for (int step = 5; step <= 10; step++) {
            int z = side * step;
            level.setBlock(new BlockPos(x, DECK_Y, z), masonry, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x + 1, DECK_Y, z), masonry, Block.UPDATE_CLIENTS);
            for (int y = DECK_Y + 1; y <= DECK_Y + 3; y++) {
                level.setBlock(new BlockPos(x, y, z), air, Block.UPDATE_CLIENTS);
                level.setBlock(new BlockPos(x + 1, y, z), air, Block.UPDATE_CLIENTS);
            }
        }
        int zc = side * 13;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(new BlockPos(x + dx, DECK_Y, zc + dz), dark, Block.UPDATE_CLIENTS);
                for (int y = DECK_Y + 1; y <= DECK_Y + 4; y++) {
                    level.setBlock(new BlockPos(x + dx, y, zc + dz), air, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Tall twin antenna masts with red warning lamps
        for (int ax : new int[]{-2, 2}) {
            for (int y = DECK_Y + 1; y <= DECK_Y + 11; y++) {
                level.setBlock(new BlockPos(x + ax, y, zc + side * 2),
                        y == DECK_Y + 11 ? ModBlocks.WATCHER_EYE.get().defaultBlockState() : strutY, Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(new BlockPos(x, DECK_Y + 1, zc + side * 2), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        placeLootChest(level, new BlockPos(x, DECK_Y + 1, zc), side > 0 ? Direction.NORTH : Direction.SOUTH, rnd, false);
        spawnRailWraith(level, x - 1, DECK_Y + 1, zc - side);
        spawnCinderStalker(level, x + 1, DECK_Y + 1, zc - side);
    }

    /**
     * Rebalanced v2.4 surface Supply Locker loot — intentionally leaner & scarcer than v2.3
     * so fuel conservation, armor crafting, and raiding underground Dungeons truly matter!
     */
    private static void placeLootChest(ServerLevel level, BlockPos pos, Direction facing, RandomSource rnd, boolean fuelHeavy) {
        float lm = GameStateSavedData.get(level).getDifficulty().getPoiLootMult();
        level.setBlock(pos, ModBlocks.SUPPLY_LOCKER.get().defaultBlockState()
                        .setValue(com.deadreckoning.train.SupplyLockerBlock.FACING, facing),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (level.getBlockEntity(pos) instanceof com.deadreckoning.train.SupplyLockerBlockEntity c) {
            int slot = 0;
            if (fuelHeavy) {
                c.setItem(slot++, new ItemStack(ModItems.COAL_BRIQUETTE.get(), Math.max(2, Math.round((2 + rnd.nextInt(4)) * lm))));
                if (rnd.nextFloat() < 0.32F * lm) {
                    c.setItem(slot++, new ItemStack(ModItems.REFINED_FUEL_CELL.get(), 1));
                }
                if (rnd.nextFloat() < 0.70F) {
                    c.setItem(slot++, new ItemStack(ModItems.ABYSS_SCRAP.get(), Math.max(1, Math.round((1 + rnd.nextInt(3)) * lm))));
                }
                if (rnd.nextFloat() < 0.45F) {
                    c.setItem(slot++, new ItemStack(ModItems.RATION_PACK.get(), 1));
                }
                if (rnd.nextInt(6) == 0) {
                    c.setItem(slot++, new ItemStack(ModItems.ABYSS_CORE.get(), 1));
                }
            } else {
                c.setItem(slot++, new ItemStack(ModItems.ABYSS_SCRAP.get(), Math.max(1, Math.round((2 + rnd.nextInt(3)) * lm))));
                if (rnd.nextFloat() < 0.65F) {
                    c.setItem(slot++, new ItemStack(ModItems.COAL_BRIQUETTE.get(), Math.max(1, Math.round((1 + rnd.nextInt(3)) * lm))));
                }
                if (rnd.nextFloat() < 0.50F) {
                    c.setItem(slot++, new ItemStack(ModItems.SIGNAL_FLARE.get(), 1 + rnd.nextInt(2)));
                }
                if (rnd.nextFloat() < 0.50F) {
                    c.setItem(slot++, new ItemStack(ModItems.RATION_PACK.get(), 1));
                }
                if (rnd.nextFloat() < 0.35F) {
                    c.setItem(slot++, new ItemStack(ModItems.MED_INJECTOR.get(), 1));
                }
                if (rnd.nextFloat() < 0.35F) {
                    c.setItem(slot++, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 1));
                }
                if (rnd.nextInt(5) == 0) {
                    c.setItem(slot++, new ItemStack(ModItems.ABYSS_CORE.get(), 1));
                }
                if (rnd.nextInt(14) == 0) {
                    c.setItem(slot++, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
                }
                if (rnd.nextInt(20) == 0) {
                    c.setItem(slot++, new ItemStack(ModItems.REVIVE_BEACON.get(), 1));
                }
            }
            c.setChanged();
        }
    }

    private static void placeLootBarrel(ServerLevel level, BlockPos pos, RandomSource rnd) {
        float lm = GameStateSavedData.get(level).getDifficulty().getPoiLootMult();
        Direction f = Direction.Plane.HORIZONTAL.getRandomDirection(rnd);
        level.setBlock(pos, ModBlocks.CARGO_CRATE.get().defaultBlockState()
                        .setValue(com.deadreckoning.train.CargoCrateBlock.FACING, f),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (level.getBlockEntity(pos) instanceof com.deadreckoning.train.CargoCrateBlockEntity b) {
            int slot = 0;
            if (rnd.nextFloat() < 0.78F) {
                b.setItem(slot++, new ItemStack(ModItems.COAL_BRIQUETTE.get(), Math.max(1, Math.round((1 + rnd.nextInt(3)) * lm))));
            }
            if (rnd.nextFloat() < 0.65F) {
                b.setItem(slot++, new ItemStack(ModItems.ABYSS_SCRAP.get(), Math.max(1, Math.round((1 + rnd.nextInt(2)) * lm))));
            }
            if (rnd.nextInt(6) == 0) {
                b.setItem(slot++, new ItemStack(ModItems.MED_INJECTOR.get(), 1));
            }
            if (slot == 0) {
                b.setItem(0, new ItemStack(ModItems.ABYSS_SCRAP.get(), 1));
            }
            b.setChanged();
        }
    }

    private static void placeBlackBox(ServerLevel level, BlockPos pos, Direction facing, int sectorIndex) {
        int tapeId = (Math.abs(sectorIndex) % 4) + 1;
        level.setBlock(pos, ModBlocks.BLACK_BOX.get().defaultBlockState()
                .setValue(BlackBoxBlock.FACING, facing)
                .setValue(BlackBoxBlock.OPENED, false)
                .setValue(BlackBoxBlock.CASSETTE, tapeId), Block.UPDATE_CLIENTS);
    }

    private static void spawnRailWraith(ServerLevel level, int x, int y, int z) {
        RailWraithEntity rw = ModEntities.RAIL_WRAITH.get().create(level);
        if (rw != null) {
            rw.moveTo(x + 0.5D, y + 0.1D, z + 0.5D, 0.0F, 0.0F);
            rw.setPersistenceRequired();
            MobScalingHelper.applyScaling(level, rw, x);
            level.addFreshEntity(rw);
        }
    }

    private static void spawnCinderStalker(ServerLevel level, int x, int y, int z) {
        CinderStalkerEntity cs = ModEntities.CINDER_STALKER.get().create(level);
        if (cs != null) {
            cs.moveTo(x + 0.5D, y + 0.1D, z + 0.5D, 0.0F, 0.0F);
            cs.setPersistenceRequired();
            MobScalingHelper.applyScaling(level, cs, x);
            level.addFreshEntity(cs);
        }
    }

    private static void spawnRailTick(ServerLevel level, int x, int y, int z) {
        RailTickEntity rt = ModEntities.RAIL_TICK.get().create(level);
        if (rt != null) {
            rt.moveTo(x + 0.5D, y + 0.1D, z + 0.5D, 0.0F, 0.0F);
            rt.setPersistenceRequired();
            MobScalingHelper.applyScaling(level, rt, x);
            level.addFreshEntity(rt);
        }
    }
}
