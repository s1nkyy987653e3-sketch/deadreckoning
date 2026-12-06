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
        while (generated < maxPerTick && state.getNextPoiSectorX() <= anchorX + 128) {
            int sx = state.getNextPoiSectorX();
            if (!level.isLoaded(new BlockPos(sx, DECK_Y, 0))) {
                break;
            }
            int idx = state.getPoiSectorIndex();
            RandomSource rnd = RandomSource.create(level.getSeed() ^ (sx * 9187231L + idx * 173L));

            // Every 2nd sector (if SWITCHES enabled): spawn a Track Switch Gate + side lever tower!
            if (state.isSwitchesEnabled() && idx > 0 && idx % 2 == 0) {
                buildTrackSwitchGate(level, state, sx, rnd, (idx % 4 == 0) ? -1 : 1);
            } else {
                switch (idx % 3) {
                    case 0 -> buildFuelDepotStation(level, sx, rnd);
                    case 1 -> buildLavaForgeCatwalk(level, state, sx, rnd);
                    default -> buildWaterfallBastionBridge(level, state, sx, rnd);
                }
            }

            state.advancePoiSector(SECTOR_SPACING);
            generated++;
        }
        return generated;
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

        // Gantry frame over the tracks
        for (int y = DECK_Y + 1; y <= DECK_Y + 6; y++) {
            level.setBlock(new BlockPos(x, y, -3), strutY, Block.UPDATE_CLIENTS);
            level.setBlock(new BlockPos(x, y, 3), strutY, Block.UPDATE_CLIENTS);
        }
        for (int z = -3; z <= 3; z++) {
            level.setBlock(new BlockPos(x, DECK_Y + 6, z), strutZ, Block.UPDATE_CLIENTS);
        }
        // Dual bright RED stop signals facing approaching train
        level.setBlock(new BlockPos(x, DECK_Y + 5, -2), sigRed, Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, DECK_Y + 5, 2), sigRed, Block.UPDATE_CLIENTS);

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
     * Clears the red hazard barricade beam on the viaduct closest to {@code switchX}
     * and flips its overhead signal lamps to bright GREEN.
     */
    public static int openGateNear(ServerLevel level, int switchX) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState sigGreen = ModBlocks.SIGNAL_LAMP.get().defaultBlockState()
                .setValue(SignalLampBlock.FACING, Direction.WEST)
                .setValue(SignalLampBlock.SIGNAL, SignalLampBlock.SignalColor.GREEN);

        int foundX = switchX;
        for (int x = switchX - 5; x <= switchX + 5; x++) {
            BlockPos test = new BlockPos(x, DECK_Y + 2, 0);
            if (level.getBlockState(test).is(ModBlocks.HAZARD_STEEL.get())) {
                foundX = x;
                for (int z = -2; z <= 2; z++) {
                    BlockPos p2 = new BlockPos(x, DECK_Y + 2, z);
                    BlockPos p3 = new BlockPos(x, DECK_Y + 3, z);
                    if (level.getBlockState(p2).is(ModBlocks.HAZARD_STEEL.get())
                            || level.getBlockState(p2).is(Blocks.IRON_BARS)) {
                        level.setBlock(p2, air, Block.UPDATE_ALL);
                    }
                    if (level.getBlockState(p3).is(Blocks.IRON_BARS)
                            || level.getBlockState(p3).is(ModBlocks.HAZARD_STEEL.get())) {
                        level.setBlock(p3, air, Block.UPDATE_ALL);
                    }
                }
                for (int z : new int[]{-2, 2}) {
                    BlockPos sp = new BlockPos(x, DECK_Y + 5, z);
                    if (level.getBlockState(sp).is(ModBlocks.SIGNAL_LAMP.get())) {
                        level.setBlock(sp, sigGreen, Block.UPDATE_ALL);
                    }
                }
            }
        }
        return foundX;
    }

    private static void placeLootChest(ServerLevel level, BlockPos pos, Direction facing, RandomSource rnd, boolean fuelHeavy) {
        float lm = GameStateSavedData.get(level).getDifficulty().getPoiLootMult();
        level.setBlock(pos, ModBlocks.SUPPLY_LOCKER.get().defaultBlockState()
                        .setValue(com.deadreckoning.train.SupplyLockerBlock.FACING, facing),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (level.getBlockEntity(pos) instanceof com.deadreckoning.train.SupplyLockerBlockEntity c) {
            if (fuelHeavy) {
                c.setItem(0, new ItemStack(ModItems.COAL_BRIQUETTE.get(), Math.max(2, Math.round((5 + rnd.nextInt(7)) * lm))));
                if (rnd.nextFloat() < 0.70F * lm) {
                    c.setItem(1, new ItemStack(ModItems.REFINED_FUEL_CELL.get(), 1 + (rnd.nextInt(3) == 0 ? 1 : 0)));
                }
                c.setItem(2, new ItemStack(ModItems.ABYSS_SCRAP.get(), Math.max(1, Math.round((3 + rnd.nextInt(5)) * lm))));
                c.setItem(3, new ItemStack(ModItems.RATION_PACK.get(), 2 + rnd.nextInt(3)));
                if (rnd.nextBoolean()) {
                    c.setItem(4, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 1));
                }
                if (rnd.nextInt(3) == 0) {
                    c.setItem(5, new ItemStack(ModItems.ABYSS_CORE.get(), 1));
                }
            } else {
                c.setItem(0, new ItemStack(ModItems.ABYSS_SCRAP.get(), Math.max(2, Math.round((4 + rnd.nextInt(6)) * lm))));
                c.setItem(1, new ItemStack(ModItems.SIGNAL_FLARE.get(), 2 + rnd.nextInt(4)));
                c.setItem(2, new ItemStack(ModItems.RATION_PACK.get(), 2 + rnd.nextInt(3)));
                c.setItem(3, new ItemStack(ModItems.MED_INJECTOR.get(), 1 + (rnd.nextInt(3) == 0 ? 1 : 0)));
                c.setItem(4, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 1));
                c.setItem(5, new ItemStack(ModItems.COAL_BRIQUETTE.get(), Math.max(2, Math.round((3 + rnd.nextInt(5)) * lm))));
                if (rnd.nextInt(2) == 0) {
                    c.setItem(6, new ItemStack(ModItems.ABYSS_CORE.get(), 1));
                }
                if (rnd.nextInt(6) == 0) {
                    c.setItem(7, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
                }
                if (rnd.nextInt(12) == 0) {
                    c.setItem(8, new ItemStack(ModItems.REVIVE_BEACON.get(), 1));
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
            b.setItem(0, new ItemStack(ModItems.COAL_BRIQUETTE.get(), Math.max(2, Math.round((3 + rnd.nextInt(5)) * lm))));
            b.setItem(1, new ItemStack(ModItems.ABYSS_SCRAP.get(), Math.max(1, Math.round((2 + rnd.nextInt(4)) * lm))));
            if (rnd.nextInt(3) == 0) {
                b.setItem(2, new ItemStack(ModItems.MED_INJECTOR.get(), 1));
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
