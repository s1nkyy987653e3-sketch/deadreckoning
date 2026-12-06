package com.deadreckoning.world;

import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.train.CatenaryStrutBlock;
import com.deadreckoning.train.CautionSignBlock;
import com.deadreckoning.train.SignalLampBlock;
import com.deadreckoning.train.ViaductRailBlock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * Custom deterministic ChunkGenerator producing the signature Dead Reckoning Abyssal Canyon:
 * <ul>
 *   <li>Central elevated 9-wide gothic stone railway viaduct along Z=0 (deck Y=64) with twin heavy rails,
 *       hanging lanterns, overhead steel catenary gantries, glowing semaphore signals, and "60" signs.</li>
 *   <li>Left wall (-Z, North): fiery Molten Lava Forge chasm with ember-veined slate, recessed glowing caverns,
 *       pouring lava falls, hanging iron chains, and jagged towering spires.</li>
 *   <li>Right wall (+Z, South): misty Waterfall Fortress chasm with mossy slate, cascading waterfalls,
 *       fortified basalt watchtowers, glowing crimson watcher eyes, and towering spires.</li>
 *   <li>High distant arched stone sky-aqueduct bridges spanning overhead every 144 blocks along X.</li>
 * </ul>
 */
public class AbyssCanyonChunkGenerator extends ChunkGenerator {
    public static final int VIADUCT_DECK_Y = 64;
    public static final int TRACK_Y = 65;
    public static final int TRAIN_FLOOR_Y = 66;
    public static final int MIN_Y = 0;
    public static final int GEN_DEPTH = 256;

    public static final Codec<AbyssCanyonChunkGenerator> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
            ).apply(instance, AbyssCanyonChunkGenerator::new)
    );

    public AbyssCanyonChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState,
                             BiomeManager biomeManager, StructureManager structureManager,
                             ChunkAccess chunk, GenerationStep.Carving step) {
        // Canyon cliffs and molten alcoves are sculpted directly inside fillFromNoise.
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structureManager,
                             RandomState randomState, ChunkAccess chunk) {
        // Custom block palette applied during fillFromNoise for speed and precision.
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        // Curated persistent guards and spawners are placed by CanyonPoiGenerator.
    }

    @Override
    public int getGenDepth() {
        return GEN_DEPTH;
    }

    @Override
    public int getSeaLevel() {
        return 6;
    }

    @Override
    public int getMinY() {
        return MIN_Y;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender,
                                                        RandomState randomState,
                                                        StructureManager structureManager,
                                                        ChunkAccess chunk) {
        return CompletableFuture.supplyAsync(() -> generateChunk(chunk), executor);
    }

    private ChunkAccess generateChunk(ChunkAccess chunk) {
        ChunkPos cp = chunk.getPos();
        int startX = cp.getMinBlockX();
        int startZ = cp.getMinBlockZ();

        BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
        BlockState abyssSlate = ModBlocks.ABYSS_SLATE.get().defaultBlockState();
        BlockState emberSlate = ModBlocks.EMBER_SLATE.get().defaultBlockState();
        BlockState mossyStone = ModBlocks.MOSSY_ABYSS_STONE.get().defaultBlockState();
        BlockState viaductStone = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState deepslate = Blocks.DEEPSLATE.defaultBlockState();
        BlockState blackstone = Blocks.BLACKSTONE.defaultBlockState();
        BlockState cobbleDeep = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        BlockState deepslateBricks = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        BlockState basalt = Blocks.BASALT.defaultBlockState();
        BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
        BlockState lava = Blocks.LAVA.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState darkSlab = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState stoneWall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
        BlockState chain = Blocks.CHAIN.defaultBlockState();
        BlockState lantern = Blocks.LANTERN.defaultBlockState();
        BlockState hangingLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        BlockState railEast = ModBlocks.VIADUCT_RAIL.get().defaultBlockState().setValue(ViaductRailBlock.FACING, Direction.EAST);
        BlockState strutY = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Y);
        BlockState strutZ = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Z);
        BlockState sign60 = ModBlocks.CAUTION_SIGN.get().defaultBlockState().setValue(CautionSignBlock.FACING, Direction.WEST);
        BlockState watcherEye = ModBlocks.WATCHER_EYE.get().defaultBlockState();
        BlockState sigRed = ModBlocks.SIGNAL_LAMP.get().defaultBlockState()
                .setValue(SignalLampBlock.FACING, Direction.WEST)
                .setValue(SignalLampBlock.SIGNAL, SignalLampBlock.SignalColor.RED);
        BlockState sigAmber = ModBlocks.SIGNAL_LAMP.get().defaultBlockState()
                .setValue(SignalLampBlock.FACING, Direction.WEST)
                .setValue(SignalLampBlock.SIGNAL, SignalLampBlock.SignalColor.AMBER);
        BlockState sigGreen = ModBlocks.SIGNAL_LAMP.get().defaultBlockState()
                .setValue(SignalLampBlock.FACING, Direction.WEST)
                .setValue(SignalLampBlock.SIGNAL, SignalLampBlock.SignalColor.GREEN);

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        Heightmap surfaceMap = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);

        for (int lx = 0; lx < 16; lx++) {
            int wx = startX + lx;
            int mod20 = Math.floorMod(wx, 20);
            int mod24 = Math.floorMod(wx, 24);
            int mod32 = Math.floorMod(wx, 32);
            int mod48 = Math.floorMod(wx, 48);
            int mod64 = Math.floorMod(wx, 64);
            int mod144 = Math.floorMod(wx, 144);
            int mod10 = Math.floorMod(wx, 10);

            for (int lz = 0; lz < 16; lz++) {
                int wz = startZ + lz;
                int absZ = Math.abs(wz);

                // Keep a clean dark rock shell around the sealed lobby area (-252..-206)
                if (wx >= -254 && wx <= -204 && absZ <= 20) {
                    setBlock(chunk, pos, lx, 0, lz, bedrock, surfaceMap, oceanFloor);
                    for (int y = 66; y <= 88; y++) {
                        setBlock(chunk, pos, lx, y, lz, abyssSlate, surfaceMap, oceanFloor);
                    }
                    continue;
                }

                // 1. Abyss floor & deep lava/mist bottom
                setBlock(chunk, pos, lx, 0, lz, bedrock, surfaceMap, oceanFloor);
                int hHash = hash2(wx, wz);
                setBlock(chunk, pos, lx, 1, lz, (hHash & 3) == 0 ? blackstone : abyssSlate, surfaceMap, oceanFloor);
                if (absZ <= 28) {
                    for (int y = 2; y <= 5; y++) {
                        if (wz < 0) {
                            setBlock(chunk, pos, lx, y, lz, y <= 4 ? lava : (absZ > 11 && (hHash & 7) == 0 ? magma : Blocks.AIR.defaultBlockState()), surfaceMap, oceanFloor);
                        } else {
                            setBlock(chunk, pos, lx, y, lz, y <= 4 ? water : Blocks.AIR.defaultBlockState(), surfaceMap, oceanFloor);
                        }
                    }
                }

                // 2. Central Elevated Railway Viaduct (z = -4 .. +4, deck at y = 64)
                if (wx >= -140 && absZ <= 4) {
                    // Support piers every 20 blocks + sweeping gothic stone arch ribs
                    boolean isPier = (mod20 <= 2 || mod20 == 19) && absZ <= 3;
                    int archDist = Math.min(Math.abs(mod20 - 11), 20);
                    int archBottomY = 62 - (int) ((archDist * archDist) * 0.24D);
                    boolean inArch = absZ <= 3 && archBottomY < 62;

                    if (isPier) {
                        for (int y = 2; y < VIADUCT_DECK_Y; y++) {
                            boolean buttress = absZ == 3 && (y % 12 == 0 || y < 22);
                            BlockState s = buttress ? cobbleDeep : ((y + wx + wz) % 5 == 0 ? deepslateBricks : viaductStone);
                            setBlock(chunk, pos, lx, y, lz, s, surfaceMap, oceanFloor);
                        }
                    } else if (inArch) {
                        int lowY = Math.max(46, archBottomY);
                        for (int y = lowY; y < VIADUCT_DECK_Y; y++) {
                            setBlock(chunk, pos, lx, y, lz, y == lowY ? deepslateBricks : viaductStone, surfaceMap, oceanFloor);
                        }
                    }

                    // Thick upper deck beam (y = 62..64)
                    if (absZ <= 3) {
                        setBlock(chunk, pos, lx, 62, lz, deepslateBricks, surfaceMap, oceanFloor);
                    }
                    setBlock(chunk, pos, lx, 63, lz, absZ == 4 ? cobbleDeep : viaductStone, surfaceMap, oceanFloor);
                    setBlock(chunk, pos, lx, VIADUCT_DECK_Y, lz,
                            absZ <= 1 ? abyssSlate : viaductStone, surfaceMap, oceanFloor);

                    // Wide-gauge railway track down center (z = -1, +1 rails; z = 0 sleepers every 2m)
                    if (absZ == 1) {
                        setBlock(chunk, pos, lx, TRACK_Y, lz, railEast, surfaceMap, oceanFloor);
                    } else if (wz == 0 && (wx & 1) == 0) {
                        setBlock(chunk, pos, lx, TRACK_Y, lz, darkSlab, surfaceMap, oceanFloor);
                    }

                    // Side parapet posts, warm viaduct lanterns, overhead steel catenary gantries
                    if (absZ == 4) {
                        if (mod24 == 0) {
                            // Vertical steel catenary tower
                            for (int y = TRACK_Y; y <= 74; y++) {
                                setBlock(chunk, pos, lx, y, lz, strutY, surfaceMap, oceanFloor);
                            }
                        } else if (mod10 == 0) {
                            setBlock(chunk, pos, lx, TRACK_Y, lz, stoneWall, surfaceMap, oceanFloor);
                            setBlock(chunk, pos, lx, TRACK_Y + 1, lz, lantern, surfaceMap, oceanFloor);
                        } else if ((wx & 1) == 0) {
                            setBlock(chunk, pos, lx, TRACK_Y, lz, stoneWall, surfaceMap, oceanFloor);
                        }
                        // Lower hanging viaduct lamps matching Photo #2's warm rim glow
                        if (mod10 == 5) {
                            setBlock(chunk, pos, lx, 62, lz, hangingLantern, surfaceMap, oceanFloor);
                        }
                    }

                    // Catenary horizontal crossbeam overhead at y = 74
                    if (mod24 == 0 && absZ <= 3) {
                        setBlock(chunk, pos, lx, 74, lz, strutZ, surfaceMap, oceanFloor);
                        if (absZ == 2) {
                            setBlock(chunk, pos, lx, 73, lz, hangingLantern, surfaceMap, oceanFloor);
                        }
                    }

                    // Glowing semaphore railway signals every 32 blocks (Photo #1)
                    if (mod32 == 14 && wz == 4 && mod24 != 0) {
                        setBlock(chunk, pos, lx, TRACK_Y, lz, strutY, surfaceMap, oceanFloor);
                        setBlock(chunk, pos, lx, TRACK_Y + 1, lz, strutY, surfaceMap, oceanFloor);
                        BlockState sig = (Math.floorMod(wx / 32, 3) == 0) ? sigRed
                                : (Math.floorMod(wx / 32, 3) == 1 ? sigAmber : sigGreen);
                        setBlock(chunk, pos, lx, TRACK_Y + 2, lz, sig, surfaceMap, oceanFloor);
                    }
                    if (mod32 == 28 && wz == -4 && mod24 != 0) {
                        setBlock(chunk, pos, lx, TRACK_Y, lz, strutY, surfaceMap, oceanFloor);
                        setBlock(chunk, pos, lx, TRACK_Y + 1, lz, sigAmber, surfaceMap, oceanFloor);
                    }

                    // Classic trackside "60" speed limit sign every 48 blocks (Photo #1)
                    if (mod48 == 20 && wz == 3) {
                        setBlock(chunk, pos, lx, TRACK_Y, lz, sign60, surfaceMap, oceanFloor);
                    }
                }

                // 3. Distant High Sky-Aqueduct Arched Bridge every 144 blocks (Photo #2 background!)
                if (wx >= -90 && mod144 <= 4 && absZ <= 36) {
                    int span = Math.floorMod(wz + 12, 16) - 8;
                    int skyArchY = 126 - (span * span) / 4;
                    boolean skyPier = Math.abs(span) >= 7 && absZ >= 12;
                    int bottom = skyPier ? 102 : Math.max(114, skyArchY);
                    for (int y = bottom; y <= 130; y++) {
                        setBlock(chunk, pos, lx, y, lz, (y == 130 && (mod144 == 0 || mod144 == 4)) ? stoneWall : viaductStone, surfaceMap, oceanFloor);
                    }
                }

                // 4. LEFT Canyon Wall (-Z, North) — FIERY LAVA FORGE CHASM (Photo #2 Left)
                if (wz <= -11) {
                    double wave = Math.sin(wx * 0.085D) * 2.8D + Math.cos(wx * 0.21D) * 1.6D;
                    int cliffBaseEdge = 14 + (int) Math.round(wave);
                    int spireHeight = computeSpireHeight(wx, wz, absZ, cliffBaseEdge);

                    if (absZ >= cliffBaseEdge) {
                        int cavePeriod = Math.floorMod(wx, 28);
                        boolean lavaFallColumn = (cavePeriod == 12 || cavePeriod == 13) && absZ == cliffBaseEdge;
                        boolean inLavaAlcove = cavePeriod >= 7 && cavePeriod <= 18 && absZ <= cliffBaseEdge + 7;

                        for (int y = 2; y <= spireHeight; y++) {
                            // Carve dramatic glowing molten caverns along mid-cliff (y = 32..88)
                            double overhang = Math.sin(y * 0.09D + wx * 0.05D) * 1.8D;
                            if (absZ + overhang < cliffBaseEdge) {
                                continue;
                            }
                            if (inLavaAlcove) {
                                int cdx = cavePeriod - 12;
                                int cdy = (y - 62) / 2;
                                int caveDistSq = cdx * cdx + cdy * cdy * 2;
                                if (caveDistSq < 28 && y >= 28 && y <= 92) {
                                    if (absZ == cliffBaseEdge + 6 && cavePeriod >= 10 && cavePeriod <= 14 && y <= 84) {
                                        setBlock(chunk, pos, lx, y, lz, lava, surfaceMap, oceanFloor);
                                    } else if (y == 28 || (y == 54 && caveDistSq < 18 && absZ == cliffBaseEdge + 2)) {
                                        setBlock(chunk, pos, lx, y, lz, magma, surfaceMap, oceanFloor);
                                    } else if (cavePeriod == 9 && absZ == cliffBaseEdge + 1 && y >= 72 && y <= 86) {
                                        setBlock(chunk, pos, lx, y, lz, chain, surfaceMap, oceanFloor);
                                    }
                                    continue;
                                }
                            }

                            int h3 = hash3(wx, y, wz);
                            BlockState rock;
                            if (lavaFallColumn && y <= 96 && y >= 6) {
                                rock = lava;
                            } else if (y < 92 && absZ <= cliffBaseEdge + 5 && (h3 & 15) == 0) {
                                rock = emberSlate;
                            } else if (y < 76 && absZ <= cliffBaseEdge + 3 && (h3 & 31) == 1) {
                                rock = magma;
                            } else if ((h3 & 7) == 0) {
                                rock = blackstone;
                            } else if ((h3 & 3) == 0) {
                                rock = deepslate;
                            } else {
                                rock = abyssSlate;
                            }
                            setBlock(chunk, pos, lx, y, lz, rock, surfaceMap, oceanFloor);
                        }

                        // Glowing cavern rim lanterns along ledges
                        if (absZ == cliffBaseEdge && cavePeriod == 8 && spireHeight > 66) {
                            setBlock(chunk, pos, lx, 66, lz, lantern, surfaceMap, oceanFloor);
                        }
                    } else if (absZ == cliffBaseEdge - 1) {
                        // Dramatic hanging chains along outer molten overhang
                        int cMod = Math.floorMod(wx, 17);
                        if (cMod == 3) {
                            for (int y = 78; y <= 98; y++) {
                                setBlock(chunk, pos, lx, y, lz, chain, surfaceMap, oceanFloor);
                            }
                            setBlock(chunk, pos, lx, 77, lz, hangingLantern, surfaceMap, oceanFloor);
                        }
                    }
                }

                // 5. RIGHT Canyon Wall (+Z, South) — MISTY WATERFALL FORTRESS (Photo #2 Right)
                if (wz >= 11) {
                    double wave = Math.cos(wx * 0.075D) * 2.8D + Math.sin(wx * 0.19D) * 1.5D;
                    int cliffBaseEdge = 14 + (int) Math.round(wave);
                    int spireHeight = computeSpireHeight(wx, wz, absZ, cliffBaseEdge);

                    if (absZ >= cliffBaseEdge) {
                        int wfPeriod = Math.floorMod(wx, 34);
                        boolean waterfallCol = (wfPeriod == 15 || wfPeriod == 16) && absZ == cliffBaseEdge;

                        for (int y = 2; y <= spireHeight; y++) {
                            double overhang = Math.cos(y * 0.08D + wx * 0.04D) * 1.4D;
                            if (absZ + overhang < cliffBaseEdge) {
                                continue;
                            }
                            int h3 = hash3(wx, y, wz);
                            BlockState rock;
                            if (waterfallCol && y <= 138 && y >= 5) {
                                rock = water;
                            } else if ((wfPeriod >= 13 && wfPeriod <= 18 && absZ <= cliffBaseEdge + 3) || (h3 & 5) == 0) {
                                rock = mossyStone;
                            } else if ((h3 & 7) == 0) {
                                rock = basalt;
                            } else if ((h3 & 3) == 0) {
                                rock = deepslate;
                            } else {
                                rock = abyssSlate;
                            }
                            setBlock(chunk, pos, lx, y, lz, rock, surfaceMap, oceanFloor);
                        }
                    }

                    // Fortified dark basalt watchtowers with glowing crimson watcher eyes every 64m!
                    if (mod64 >= 26 && mod64 <= 32 && wz >= 16 && wz <= 22) {
                        int tx = mod64 - 26; // 0..6
                        int tz = wz - 16;    // 0..6
                        boolean isWall = (tx == 0 || tx == 6 || tz == 0 || tz == 6);
                        int baseY = 74;
                        int topY = 104;
                        for (int y = baseY; y <= topY; y++) {
                            if (y == baseY || y == topY - 1 || isWall) {
                                BlockState s = deepslateBricks;
                                if (tz == 0 && (tx == 2 || tx == 4) && (y == topY - 4 || y == topY - 14)) {
                                    s = watcherEye;
                                } else if (y == topY && ((tx + tz) & 1) == 0) {
                                    s = stoneWall;
                                } else if (y == topY) {
                                    continue;
                                }
                                setBlock(chunk, pos, lx, y, lz, s, surfaceMap, oceanFloor);
                            }
                        }
                        if ((tx == 0 || tx == 6) && tz == 0) {
                            setBlock(chunk, pos, lx, topY + 1, lz, lantern, surfaceMap, oceanFloor);
                        }
                    }
                }
            }
        }

        return chunk;
    }

    private static int computeSpireHeight(int wx, int wz, int absZ, int edge) {
        int depth = Math.max(0, absZ - edge);
        // Inner canyon cliff shelf starts around y=82..118, outer jagged background spires rise to y=145..205!
        double ridge = Math.sin(wx * 0.045D + wz * 0.03D) * 18.0D
                + Math.cos(wx * 0.13D - wz * 0.11D) * 11.0D;
        double spirePeak = Math.pow(Math.abs(Math.sin(wx * 0.09D) * Math.cos(wz * 0.08D)), 1.6D) * 52.0D;
        int base = 86 + Math.min(depth * 3, 56) + (int) ridge + (depth >= 6 ? (int) spirePeak : 0);
        return Mth.clamp(base, 68, 224);
    }

    private static int hash2(int x, int z) {
        int h = x * 374761393 + z * 668265263;
        h = (h ^ (h >> 13)) * 1274126177;
        return h ^ (h >> 16);
    }

    private static int hash3(int x, int y, int z) {
        int h = x * 374761393 + y * 2147483647 + z * 668265263;
        h = (h ^ (h >> 13)) * 1274126177;
        return h ^ (h >> 16);
    }

    private static void setBlock(ChunkAccess chunk, BlockPos.MutableBlockPos pos,
                                 int lx, int y, int lz, BlockState state,
                                 Heightmap surface, Heightmap oceanFloor) {
        if (y < MIN_Y || y >= MIN_Y + GEN_DEPTH) {
            return;
        }
        pos.set(lx, y, lz);
        chunk.setBlockState(pos, state, false);
        surface.update(lx, y, lz, state);
        oceanFloor.update(lx, y, lz, state);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState randomState) {
        int absZ = Math.abs(z);
        if (absZ <= 4) {
            return VIADUCT_DECK_Y + 1;
        }
        if (absZ >= 14) {
            return computeSpireHeight(x, z, absZ, 14);
        }
        return 6;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
        int h = getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
        BlockState[] states = new BlockState[level.getHeight()];
        int minY = level.getMinBuildHeight();
        BlockState stone = Blocks.DEEPSLATE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int i = 0; i < states.length; i++) {
            int y = minY + i;
            if (Math.abs(z) <= 4) {
                states[i] = (y == 0 || (y >= 62 && y <= VIADUCT_DECK_Y)) ? stone : air;
            } else {
                states[i] = y <= h ? stone : air;
            }
        }
        return new NoiseColumn(minY, states);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState randomState, BlockPos pos) {
        info.add("Dead Reckoning: Abyssal Canyon Viaduct (deck Y=" + VIADUCT_DECK_Y + ")");
    }
}
