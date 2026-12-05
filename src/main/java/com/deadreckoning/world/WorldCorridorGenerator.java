package com.deadreckoning.world;

import com.deadreckoning.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Dynamically generates post-apocalyptic expedition POIs (supply drop pods, ruined outposts
 * with hostile guards, surface ore rigs, field med-bunkers, road markers, and canyon chasms)
 * along the +X escape corridor inside already-loaded chunks.
 */
public final class WorldCorridorGenerator {
    private static final int LOOKAHEAD_BLOCKS = 140;
    private static final int SECTOR_STEP_MIN = 38;
    private static final int SECTOR_STEP_MAX = 54;

    private WorldCorridorGenerator() {
    }

    /**
     * Generates any loaded corridor sectors ahead of anchorX (bounded per tick to keep 20 TPS).
     */
    public static int tickGenerateAhead(ServerLevel level, GameStateSavedData state, int anchorX, int maxSectorsThisCall) {
        if (!state.isPoiGenerationEnabled()) {
            return 0;
        }

        int generated = 0;
        while (generated < maxSectorsThisCall && state.getNextPoiSectorX() <= anchorX + LOOKAHEAD_BLOCKS) {
            int sectorX = state.getNextPoiSectorX();
            int corridorZ = state.getCorridorZ();
            int sectorIdx = state.getPoiSectorIndex();

            // Wait until chunks around this sector are loaded naturally around players
            if (!isAreaLoaded(level, sectorX, corridorZ, 44)) {
                break;
            }

            RandomSource rng = RandomSource.create(level.getSeed() ^ (sectorX * 341873128712L) ^ (sectorIdx * 132897987541L));
            generateSector(level, state.getWalkerOrigin(), sectorX, corridorZ, sectorIdx, rng);

            int nextStep = SECTOR_STEP_MIN + rng.nextInt(SECTOR_STEP_MAX - SECTOR_STEP_MIN + 1);
            state.advancePoiSector(nextStep);
            generated++;
        }
        return generated;
    }

    /**
     * Spawns a single random POI near the specified point (used by /dr_base poi).
     */
    public static String spawnRandomPoiAt(ServerLevel level, int x, int z) {
        RandomSource rng = level.getRandom();
        int roll = rng.nextInt(4);
        return switch (roll) {
            case 0 -> {
                buildSupplyDropPod(level, x, z, rng);
                yield "Капсула снабжения";
            }
            case 1 -> {
                buildRuinedOutpost(level, x, z, rng);
                yield "Разрушенный аванпост";
            }
            case 2 -> {
                buildSurfaceOreRig(level, x, z, rng);
                yield "Буровая установка (руда)";
            }
            default -> {
                buildMedicalBunker(level, x, z, rng);
                yield "Полевой медпункт";
            }
        };
    }

    private static void generateSector(
            ServerLevel level,
            BlockPos walkerOrigin,
            int sectorX,
            int corridorZ,
            int sectorIdx,
            RandomSource rng
    ) {
        // Every sector gets a faint rusted road marker guiding East along the center line
        int markerZ = corridorZ + rng.nextInt(13) - 6;
        if (!isTooCloseToWalker(walkerOrigin, sectorX, markerZ, 12)) {
            buildRoadMarker(level, sectorX, markerZ);
        }

        // Primary POI on one side of the corridor (reachable inside Diver's 60m tether!)
        int side = (sectorIdx % 2 == 0) ? 1 : -1;
        int z1 = corridorZ + side * (16 + rng.nextInt(26));
        int x1 = sectorX + rng.nextInt(11) - 5;

        if (!isTooCloseToWalker(walkerOrigin, x1, z1, 14)) {
            switch (sectorIdx % 4) {
                case 0 -> buildSupplyDropPod(level, x1, z1, rng);
                case 1 -> buildSurfaceOreRig(level, x1, z1, rng);
                case 2 -> buildRuinedOutpost(level, x1, z1, rng);
                default -> buildMedicalBunker(level, x1, z1, rng);
            }
        }

        // Secondary opposite-side POI (~65% chance) so every stop gives rich tactical choices
        if (rng.nextFloat() < 0.65F) {
            int z2 = corridorZ - side * (18 + rng.nextInt(24));
            int x2 = sectorX + rng.nextInt(17) - 8;
            if (!isTooCloseToWalker(walkerOrigin, x2, z2, 14)) {
                int secondaryRoll = rng.nextInt(3);
                if (secondaryRoll == 0) {
                    buildSupplyDropPod(level, x2, z2, rng);
                } else if (secondaryRoll == 1) {
                    buildSurfaceOreRig(level, x2, z2, rng);
                } else {
                    buildRuinedOutpost(level, x2, z2, rng);
                }
            }
        }

        // Every 4th sector (starting after sector 2), carve an avoidable canyon rift directly on +X
        // so the Dispatcher's cliff-hazard radar warning creates real steering tension!
        if (sectorIdx >= 2 && sectorIdx % 4 == 2) {
            int chasmX = sectorX + 14;
            int chasmZ = corridorZ + rng.nextInt(7) - 3;
            if (!isTooCloseToWalker(walkerOrigin, chasmX, chasmZ, 18)) {
                carveWastelandChasm(level, chasmX, chasmZ, rng);
            }
        }
    }

    private static void buildRoadMarker(ServerLevel level, int x, int z) {
        int y = surfaceY(level, x, z);
        if (y <= level.getSeaLevel() - 1) {
            return;
        }
        level.setBlock(new BlockPos(x, y, z), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, y + 1, z), Blocks.COBBLED_DEEPSLATE_WALL.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, y + 2, z), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, y + 3, z), Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(new BlockPos(x, y + 4, z), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static void buildSupplyDropPod(ServerLevel level, int cx, int cz, RandomSource rng) {
        int gy = Math.max(level.getSeaLevel(), surfaceY(level, cx, cz));
        BlockPos base = new BlockPos(cx, gy, cz);

        // 3x3 metallic crash pad with crater foundation
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                BlockState pad = corner ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.IRON_BLOCK.defaultBlockState();
                fillColumnDown(level, base.offset(dx, 0, dz), 4, pad);
                for (int dy = 1; dy <= 4; dy++) {
                    level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }

        // Corner copper struts & top beacon
        level.setBlock(base.offset(-1, 1, -1), Blocks.WAXED_CUT_COPPER.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(1, 1, 1), Blocks.WAXED_CUT_COPPER.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(-1, 1, 1), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(1, 1, -1), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(-1, 2, -1), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(1, 2, 1), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Central loot chest packed with fuel & expedition goods
        BlockPos chestPos = base.offset(0, 1, 0);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.COAL, 10 + rng.nextInt(14)));
            chest.setItem(1, new ItemStack(Items.IRON_INGOT, 3 + rng.nextInt(7)));
            chest.setItem(2, new ItemStack(Items.COPPER_INGOT, 4 + rng.nextInt(8)));
            chest.setItem(3, new ItemStack(Items.COOKED_BEEF, 4 + rng.nextInt(7)));
            chest.setItem(4, new ItemStack(Items.TORCH, 8 + rng.nextInt(12)));
            chest.setItem(5, new ItemStack(ModItems.SIGNAL_FLARE.get(), 2 + rng.nextInt(4)));
            if (rng.nextFloat() < 0.45F) {
                chest.setItem(6, new ItemStack(Items.GOLD_INGOT, 2 + rng.nextInt(4)));
            }
            if (rng.nextFloat() < 0.28F) {
                chest.setItem(7, new ItemStack(Items.DIAMOND, 1 + rng.nextInt(2)));
            }
            if (rng.nextFloat() < 0.35F) {
                chest.setItem(8, new ItemStack(Items.COAL_BLOCK, 1 + rng.nextInt(2)));
            }
            chest.setChanged();
        }
    }

    private static void buildRuinedOutpost(ServerLevel level, int cx, int cz, RandomSource rng) {
        int gy = Math.max(level.getSeaLevel(), surfaceY(level, cx, cz));
        BlockPos base = new BlockPos(cx, gy, cz);

        // 5x5 weathered stone brick floor
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockState floor = rng.nextInt(3) == 0
                        ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState()
                        : (rng.nextInt(3) == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                fillColumnDown(level, base.offset(dx, 0, dz), 5, floor);
                for (int dy = 1; dy <= 5; dy++) {
                    level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }

        // Crumbling perimeter walls
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean border = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (!border) {
                    continue;
                }
                // Entrance gap on West side facing the base
                if (dx == -2 && dz == 0) {
                    continue;
                }
                boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
                int wallH = corner ? (3 + rng.nextInt(2)) : (1 + rng.nextInt(3));
                for (int dy = 1; dy <= wallH; dy++) {
                    BlockState wall = (dy == 2 && !corner && rng.nextInt(3) == 0)
                            ? Blocks.IRON_BARS.defaultBlockState()
                            : (rng.nextInt(2) == 0 ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                    level.setBlock(base.offset(dx, dy, dz), wall, Block.UPDATE_CLIENTS);
                }
            }
        }

        level.setBlock(base.offset(2, 4, 2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(-1, 1, -1), Blocks.COBWEB.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Loot chest + supply barrel
        BlockPos chestPos = base.offset(1, 1, 0);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.COAL, 12 + rng.nextInt(16)));
            chest.setItem(1, new ItemStack(Items.IRON_INGOT, 4 + rng.nextInt(8)));
            chest.setItem(2, new ItemStack(Items.REDSTONE, 6 + rng.nextInt(10)));
            chest.setItem(3, new ItemStack(Items.ARROW, 12 + rng.nextInt(16)));
            chest.setItem(4, new ItemStack(Items.BREAD, 6 + rng.nextInt(8)));
            chest.setItem(5, new ItemStack(ModItems.SIGNAL_FLARE.get(), 2 + rng.nextInt(3)));
            if (rng.nextFloat() < 0.4F) {
                chest.setItem(6, new ItemStack(Items.BOW, 1));
            }
            if (rng.nextFloat() < 0.35F) {
                chest.setItem(7, new ItemStack(Items.IRON_CHESTPLATE, 1));
            }
            if (rng.nextFloat() < 0.30F) {
                chest.setItem(8, new ItemStack(Items.EMERALD, 2 + rng.nextInt(4)));
            }
            chest.setChanged();
        }

        BlockPos barrelPos = base.offset(1, 1, -1);
        level.setBlock(barrelPos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Block.UPDATE_ALL);
        if (level.getBlockEntity(barrelPos) instanceof BarrelBlockEntity barrel) {
            barrel.setItem(0, new ItemStack(Items.OAK_LOG, 8 + rng.nextInt(12)));
            barrel.setItem(1, new ItemStack(Items.CHARCOAL, 8 + rng.nextInt(10)));
            barrel.setItem(2, new ItemStack(Items.TORCH, 10 + rng.nextInt(10)));
            barrel.setChanged();
        }

        // Spawn 2-3 guards so the Dispatcher's [HOSTILE] radar catches real threats around loot
        int guardCount = 2 + rng.nextInt(2);
        for (int i = 0; i < guardCount; i++) {
            double gx = cx + (rng.nextDouble() * 4.0D - 2.0D);
            double gz = cz + (rng.nextDouble() * 4.0D - 2.0D);
            if (rng.nextBoolean()) {
                Zombie z = EntityType.ZOMBIE.create(level);
                if (z != null) {
                    z.moveTo(gx, gy + 1.2D, gz, rng.nextFloat() * 360.0F, 0.0F);
                    z.setPersistenceRequired();
                    level.addFreshEntity(z);
                }
            } else {
                Skeleton s = EntityType.SKELETON.create(level);
                if (s != null) {
                    s.moveTo(gx, gy + 1.2D, gz, rng.nextFloat() * 360.0F, 0.0F);
                    s.setPersistenceRequired();
                    level.addFreshEntity(s);
                }
            }
        }
    }

    private static void buildSurfaceOreRig(ServerLevel level, int cx, int cz, RandomSource rng) {
        int gy = Math.max(level.getSeaLevel(), surfaceY(level, cx, cz));
        BlockPos base = new BlockPos(cx, gy, cz);

        // Rich exposed surface ore deposit cluster
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > 3) {
                    continue;
                }
                int h = (dx == 0 && dz == 0) ? 1 : (rng.nextInt(3) == 0 ? 1 : 0);
                for (int dy = -1; dy <= h; dy++) {
                    BlockPos p = base.offset(dx, dy, dz);
                    float roll = rng.nextFloat();
                    BlockState ore;
                    if (roll < 0.34F) {
                        ore = Blocks.COAL_ORE.defaultBlockState();
                    } else if (roll < 0.62F) {
                        ore = Blocks.IRON_ORE.defaultBlockState();
                    } else if (roll < 0.80F) {
                        ore = Blocks.COPPER_ORE.defaultBlockState();
                    } else if (roll < 0.90F) {
                        ore = Blocks.REDSTONE_ORE.defaultBlockState();
                    } else if (roll < 0.96F) {
                        ore = Blocks.GOLD_ORE.defaultBlockState();
                    } else {
                        ore = Blocks.DIAMOND_ORE.defaultBlockState();
                    }
                    level.setBlock(p, ore, Block.UPDATE_CLIENTS);
                }
            }
        }

        // Small wooden/iron drill derrick overhead
        int[][] posts = {{-2, -2}, {-2, 2}, {2, -2}, {2, 2}};
        for (int[] post : posts) {
            fillColumnDown(level, base.offset(post[0], 0, post[1]), 4, Blocks.COBBLESTONE.defaultBlockState());
            for (int dy = 1; dy <= 4; dy++) {
                level.setBlock(base.offset(post[0], dy, post[1]), Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        for (int dx = -2; dx <= 2; dx++) {
            level.setBlock(base.offset(dx, 4, -2), Blocks.SPRUCE_SLAB.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(base.offset(dx, 4, 2), Blocks.SPRUCE_SLAB.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        level.setBlock(base.offset(0, 4, 0), Blocks.HOPPER.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(0, 3, 0), Blocks.CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(0, 2, 0), Blocks.CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(2, 4, 2), Blocks.SPRUCE_PLANKS.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(2, 5, 2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);

        // Miner's barrel beside the rig
        BlockPos barrelPos = base.offset(-2, 1, 0);
        fillColumnDown(level, base.offset(-2, 0, 0), 3, Blocks.COBBLESTONE.defaultBlockState());
        level.setBlock(barrelPos, Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP), Block.UPDATE_ALL);
        if (level.getBlockEntity(barrelPos) instanceof BarrelBlockEntity barrel) {
            barrel.setItem(0, new ItemStack(Items.COAL, 14 + rng.nextInt(14)));
            barrel.setItem(1, new ItemStack(Items.RAW_IRON, 5 + rng.nextInt(8)));
            barrel.setItem(2, new ItemStack(Items.TORCH, 12 + rng.nextInt(12)));
            if (rng.nextFloat() < 0.5F) {
                barrel.setItem(3, new ItemStack(Items.IRON_PICKAXE, 1));
            }
            barrel.setChanged();
        }
    }

    private static void buildMedicalBunker(ServerLevel level, int cx, int cz, RandomSource rng) {
        int gy = Math.max(level.getSeaLevel(), surfaceY(level, cx, cz));
        BlockPos base = new BlockPos(cx, gy, cz);

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                fillColumnDown(level, base.offset(dx, 0, dz), 4, Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
                for (int dy = 1; dy <= 3; dy++) {
                    level.setBlock(base.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                level.setBlock(base.offset(dx, 3, dz), Blocks.WHITE_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }

        for (int dy = 1; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                BlockState wall = (dx == 0 && dy == 2)
                        ? Blocks.RED_CONCRETE.defaultBlockState()
                        : Blocks.WHITE_CONCRETE.defaultBlockState();
                level.setBlock(base.offset(dx, dy, -1), wall, Block.UPDATE_CLIENTS);
                level.setBlock(base.offset(dx, dy, 1), wall, Block.UPDATE_CLIENTS);
            }
            level.setBlock(base.offset(2, dy, 0), Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        level.setBlock(base.offset(0, 4, 0), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(base.offset(2, 4, 0), Blocks.RED_CONCRETE.defaultBlockState(), Block.UPDATE_CLIENTS);

        BlockPos chestPos = base.offset(1, 1, 0);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest) {
            chest.setItem(0, new ItemStack(Items.GOLDEN_APPLE, 1 + rng.nextInt(2)));
            chest.setItem(1, new ItemStack(Items.COOKED_BEEF, 8 + rng.nextInt(8)));
            chest.setItem(2, new ItemStack(Items.COAL_BLOCK, 1 + rng.nextInt(3)));
            chest.setItem(3, new ItemStack(ModItems.SIGNAL_FLARE.get(), 4 + rng.nextInt(5)));
            chest.setItem(4, new ItemStack(Items.GLOWSTONE_DUST, 4 + rng.nextInt(6)));
            if (rng.nextFloat() < 0.45F) {
                chest.setItem(5, new ItemStack(Items.SHIELD, 1));
            }
            if (rng.nextFloat() < 0.35F) {
                chest.setItem(6, new ItemStack(Items.IRON_HELMET, 1));
            }
            if (rng.nextFloat() < 0.35F) {
                chest.setItem(7, new ItemStack(Items.IRON_BOOTS, 1));
            }
            chest.setChanged();
        }
    }

    private static void carveWastelandChasm(ServerLevel level, int cx, int cz, RandomSource rng) {
        int baseY = surfaceY(level, cx, cz);
        if (baseY <= level.getSeaLevel() + 2) {
            return;
        }
        int depth = 8 + rng.nextInt(4);
        int minY = Math.max(level.getMinBuildHeight() + 4, baseY - depth);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int dz = -7; dz <= 7; dz++) {
            int halfThickness = Math.abs(dz) > 5 ? 1 : (2 + rng.nextInt(2));
            for (int dx = -halfThickness; dx <= halfThickness; dx++) {
                int wx = cx + dx;
                int wz = cz + dz;
                int topY = surfaceY(level, wx, wz);
                for (int y = topY + 1; y >= minY; y--) {
                    cursor.set(wx, y, wz);
                    BlockState existing = level.getBlockState(cursor);
                    if (existing.getDestroySpeed(level, cursor) < 0.0F) {
                        continue;
                    }
                    if (y == minY) {
                        BlockState bottom = rng.nextInt(5) == 0
                                ? Blocks.MAGMA_BLOCK.defaultBlockState()
                                : Blocks.COBBLED_DEEPSLATE.defaultBlockState();
                        level.setBlock(cursor, bottom, Block.UPDATE_CLIENTS);
                    } else {
                        level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    private static void fillColumnDown(ServerLevel level, BlockPos top, int maxDepth, BlockState state) {
        int minY = level.getMinBuildHeight() + 1;
        for (int d = 0; d < maxDepth; d++) {
            BlockPos p = top.below(d);
            if (p.getY() <= minY) {
                break;
            }
            if (d == 0 || !level.getBlockState(p).blocksMotion()) {
                level.setBlock(p, state, Block.UPDATE_CLIENTS);
            } else {
                break;
            }
        }
    }

    private static int surfaceY(ServerLevel level, int x, int z) {
        return Mth.clamp(
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1,
                level.getMinBuildHeight() + 2,
                level.getMaxBuildHeight() - 10
        );
    }

    private static boolean isAreaLoaded(ServerLevel level, int cx, int cz, int radius) {
        return level.isLoaded(new BlockPos(cx - radius, 64, cz - radius))
                && level.isLoaded(new BlockPos(cx + radius, 64, cz - radius))
                && level.isLoaded(new BlockPos(cx - radius, 64, cz + radius))
                && level.isLoaded(new BlockPos(cx + radius, 64, cz + radius));
    }

    private static boolean isTooCloseToWalker(BlockPos walkerOrigin, int x, int z, int minDist) {
        if (walkerOrigin == null) {
            return false;
        }
        int dx = x - walkerOrigin.getX();
        int dz = z - walkerOrigin.getZ();
        return dx * dx + dz * dz < minDist * minDist;
    }
}
