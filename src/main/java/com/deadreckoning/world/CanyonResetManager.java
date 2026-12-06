package com.deadreckoning.world;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.lobby.LobbyBuilder;
import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.train.CatenaryStrutBlock;
import com.deadreckoning.train.ViaductRailBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/**
 * Cleanly restores the Abyssal Canyon viaduct, rails, parapets, catenary & side corridors
 * whenever a new expedition starts after death or lobby reset!
 * <ul>
 *   <li>Immediately cleans the launch zone ({@code x = -48 .. +96}) synchronously before building DR-1047.</li>
 *   <li>Progressively restores further slices ({@code +96 .. prevMaxX}) a few X-columns per tick so restarting
 *       even a multi-kilometer run causes zero server freeze!</li>
 *   <li>Removes Void Wall {@code BLACK_CONCRETE}, old POI structures/spawners/gates, lingering monsters & dropped items.</li>
 * </ul>
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CanyonResetManager {
    private static final int DECK_Y = AbyssCanyonChunkGenerator.VIADUCT_DECK_Y;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static int pendingCursorX = 1;
    private static int pendingEndX = 0;
    private static boolean cleaningActive = false;

    private CanyonResetManager() {
    }

    /**
     * Immediately removes old canyon mobs/items and repairs the starting corridor around {@code X = 0},
     * then queues progressive cleanup for any farther explored distance from the previous run.
     */
    public static void resetCanyonForNewRun(ServerLevel level, int previousMaxX) {
        // 1. Purge lingering overworld canyon monsters & ground clutter (never touch lobby or active dungeons)
        List<Entity> toDiscard = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof Monster || e instanceof ItemEntity) {
                if (!LobbyBuilder.isInsideLobby(e.blockPosition()) && !DungeonManager.isInsideDungeon(e)) {
                    toDiscard.add(e);
                }
            }
        }
        for (Entity e : toDiscard) {
            e.discard();
        }

        // 2. Synchronously restore launch corridor around DR-1047 (-105 .. +72) so spawn is spotless
        int syncMin = -105;
        int syncMax = 72;
        for (int x = syncMin; x <= syncMax; x++) {
            if (level.isLoaded(new BlockPos(x, DECK_Y, 0))) {
                restoreSlice(level, x);
            }
        }

        // 3. Queue any further explored sectors for lag-free background restoration
        int targetEnd = Math.max(syncMax, Math.min(previousMaxX + 96, 12000));
        if (targetEnd > syncMax) {
            pendingCursorX = syncMax + 1;
            pendingEndX = targetEnd;
            cleaningActive = true;
        } else {
            cleaningActive = false;
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (!cleaningActive || event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (!(event.level instanceof ServerLevel sl)) return;
        GameStateSavedData gs = GameStateSavedData.get(sl);
        if (!gs.isTrainBuilt()) {
            cleaningActive = false;
            return;
        }

        // Restore up to 8 X-slices ahead of the next POI generator (never overwrite freshly built new POIs!)
        int budget = 8;
        while (budget > 0 && pendingCursorX <= pendingEndX) {
            int x = pendingCursorX;
            if (!sl.isLoaded(new BlockPos(x, DECK_Y, 0))) {
                // Stop waiting when beyond loaded range — will automatically resume as the train approaches!
                break;
            }
            if (x >= gs.getNextPoiSectorX() - 12) {
                restoreSlice(sl, x);
            }
            pendingCursorX++;
            budget--;
        }
        if (pendingCursorX > pendingEndX) {
            cleaningActive = false;
        }
    }

    /**
     * Also called right before {@link CanyonPoiGenerator} generates a new sector at {@code centerX}
     * so an old previous-run POI at that X is always cleanly scrubbed first!
     */
    public static void clearPoiZone(ServerLevel level, int centerX) {
        for (int x = centerX - 10; x <= centerX + 10; x++) {
            if (level.isLoaded(new BlockPos(x, DECK_Y, 0))) {
                restoreSlice(level, x);
            }
        }
    }

    public static void restoreSlice(ServerLevel level, int x) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState masonry = ModBlocks.VIADUCT_MASONRY.get().defaultBlockState();
        BlockState wall = Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
        BlockState rail = ModBlocks.VIADUCT_RAIL.get().defaultBlockState().setValue(ViaductRailBlock.FACING, Direction.EAST);
        BlockState sleeper = Blocks.DARK_OAK_SLAB.get().defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
        BlockState slate = ModBlocks.ABYSS_SLATE.get().defaultBlockState();

        // Scrub side POI platforms & Void Wall black concrete in z = -23 .. +23, y = DECK_Y - 2 .. DECK_Y + 13
        for (int z = -23; z <= 23; z++) {
            int absZ = Math.abs(z);
            if (absZ <= 4) {
                // Solid viaduct deck (y = DECK_Y - 1 .. DECK_Y)
                m.set(x, DECK_Y - 1, z);
                if (!LobbyBuilder.isInsideLobby(m)) level.setBlock(m, masonry, FLAGS);
                m.set(x, DECK_Y, z);
                if (!LobbyBuilder.isInsideLobby(m)) level.setBlock(m, masonry, FLAGS);

                // Clear entire track envelope above deck (y = DECK_Y + 1 .. DECK_Y + 12)
                for (int y = DECK_Y + 1; y <= DECK_Y + 12; y++) {
                    m.set(x, y, z);
                    if (LobbyBuilder.isInsideLobby(m)) continue;
                    BlockState cur = level.getBlockState(m);
                    if (y == DECK_Y + 1 && absZ == 1) {
                        if (!cur.is(ModBlocks.VIADUCT_RAIL.get())) level.setBlock(m, rail, FLAGS);
                    } else if (y == DECK_Y + 1 && z == 0 && (x & 1) == 0) {
                        if (!cur.is(Blocks.DARK_OAK_SLAB)) level.setBlock(m, sleeper, FLAGS);
                    } else if (y == DECK_Y + 1 && absZ == 4) {
                        if (!cur.is(Blocks.DEEPSLATE_BRICK_WALL)) level.setBlock(m, wall, FLAGS);
                    } else if (!cur.isAir()) {
                        level.setBlock(m, air, FLAGS);
                    }
                }
            } else {
                // Side chasm span: clear old POI bridges/bunkers/spawners/lockers and replace black_concrete with slate/air
                for (int y = DECK_Y - 1; y <= DECK_Y + 12; y++) {
                    m.set(x, y, z);
                    if (LobbyBuilder.isInsideLobby(m)) continue;
                    BlockState cur = level.getBlockState(m);
                    if (cur.isAir()) continue;
                    if (cur.is(Blocks.BLACK_CONCRETE)) {
                        level.setBlock(m, absZ >= 18 ? slate : air, FLAGS);
                    } else if (absZ <= 21 && isPoiBlock(cur)) {
                        if (level.getBlockEntity(m) instanceof net.minecraft.world.Clearable cl) {
                            cl.clearContent();
                        }
                        level.setBlock(m, air, FLAGS);
                    }
                }
            }
        }
        // Subtle periodic viaduct support catenary post on outer parapet (safe clearance at absZ=4!)
        if (Math.floorMod(x, 16) == 0) {
            BlockState strutY = ModBlocks.CATENARY_STRUT.get().defaultBlockState()
                    .setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Y);
            for (int side : new int[]{-4, 4}) {
                for (int y = DECK_Y + 2; y <= DECK_Y + 5; y++) {
                    m.set(x, y, side);
                    if (!LobbyBuilder.isInsideLobby(m)) level.setBlock(m, strutY, FLAGS);
                }
            }
        }
    }

    private static boolean isPoiBlock(BlockState s) {
        return s.is(ModBlocks.VIADUCT_MASONRY.get())
                || s.is(ModBlocks.HAZARD_STEEL.get())
                || s.is(ModBlocks.SUPPLY_LOCKER.get())
                || s.is(ModBlocks.CARGO_CRATE.get())
                || s.is(ModBlocks.BLACK_BOX.get())
                || s.is(ModBlocks.TRACK_SWITCH.get())
                || s.is(ModBlocks.SIGNAL_LAMP.get())
                || s.is(ModBlocks.CATENARY_STRUT.get())
                || s.is(ModBlocks.WATCHER_EYE.get())
                || s.is(ModBlocks.DUNGEON_PORTAL.get())
                || s.is(ModBlocks.TRAIN_HULL_DARK.get())
                || s.is(ModBlocks.TRAIN_HULL_CRIMSON.get())
                || s.is(ModBlocks.MOSSY_ABYSS_STONE.get())
                || s.is(ModBlocks.EMBER_SLATE.get())
                || s.is(Blocks.DARK_OAK_PLANKS)
                || s.is(Blocks.DARK_OAK_FENCE)
                || s.is(Blocks.DEEPSLATE_BRICK_WALL)
                || s.is(Blocks.SPAWNER)
                || s.is(Blocks.LANTERN)
                || s.is(Blocks.SOUL_LANTERN)
                || s.is(Blocks.CHAIN)
                || s.is(Blocks.IRON_BARS)
                || s.is(Blocks.SHROOMLIGHT)
                || s.is(Blocks.SEA_LANTERN)
                || s.is(Blocks.VERDANT_FROGLIGHT)
                || s.is(Blocks.POLISHED_BLACKSTONE_BRICKS)
                || s.is(Blocks.PRISMARINE_BRICKS)
                || s.is(Blocks.BLUE_ICE)
                || s.is(Blocks.MOSS_BLOCK)
                || s.is(Blocks.OXIDIZED_CUT_COPPER)
                || s.is(Blocks.MAGMA_BLOCK)
                || s.is(Blocks.COBBLED_DEEPSLATE)
                || s.is(Blocks.AMETHYST_BLOCK)
                || s.is(Blocks.REDSTONE_BLOCK)
                || s.is(Blocks.GOLD_BLOCK)
                || s.is(Blocks.EMERALD_BLOCK);
    }
}
