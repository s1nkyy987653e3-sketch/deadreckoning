package com.deadreckoning.world;

import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.registry.ModItems;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.sonar.SonarConsoleBlock;
import com.deadreckoning.sonar.SonarScanner;
import com.deadreckoning.tether.TetherAnchorBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Builds and seamlessly relocates the 7x5x7 industrial Mobile Walker Bunker ("Шагоход"),
 * preserving all interior blocks, inventories, linked sonar coordinates, and tethered Diver cables.
 */
public final class WalkerBaseBuilder {
    public static final int HALF_WIDTH = 3;   // X/Z from -3 to +3 (7x7 footprint)
    public static final int MAX_REL_Y = 7;    // Floor=0, walls=1..3, roof=4, antenna mast=5..7
    public static final int LEG_MAX_DEPTH = 18;
    public static final int MAX_SAFE_STEP_DROP = 6;
    public static final int MAX_SAFE_STEP_CLIMB = 5;

    private static final int SILENT_SET_FLAGS =
            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static boolean movingWalker = false;

    private WalkerBaseBuilder() {
    }

    public static boolean isMovingWalker() {
        return movingWalker || com.deadreckoning.train.TrainBuilder.isMovingTrain();
    }

    public static BlockPos getSonarOffset() {
        return new BlockPos(2, 1, 0);
    }

    public static BlockPos getDriveOffset() {
        return new BlockPos(2, 1, -1);
    }

    public static BlockPos getTetherAnchorOffset() {
        return new BlockPos(3, 1, 2);
    }

    public static BlockPos getTransferBarrelOffset() {
        return new BlockPos(3, 1, -2);
    }

    public static BlockPos getDispatcherSpawnOffset() {
        return new BlockPos(0, 1, 0);
    }

    public static BlockPos getDiverSpawnOffset() {
        return new BlockPos(5, 1, 1);
    }

    public static boolean isInsideWalkerFootprint(@Nullable BlockPos walkerOrigin, BlockPos pos) {
        if (walkerOrigin == null) {
            return false;
        }
        int dx = pos.getX() - walkerOrigin.getX();
        int dy = pos.getY() - walkerOrigin.getY();
        int dz = pos.getZ() - walkerOrigin.getZ();
        return dx >= -HALF_WIDTH && dx <= HALF_WIDTH + 1
                && dz >= -HALF_WIDTH && dz <= HALF_WIDTH
                && dy >= -1 && dy <= MAX_REL_Y;
    }

    /**
     * Picks a safe surface floor Y (2 blocks elevated on walker legs) and builds the full starter bunker.
     */
    public static BlockPos buildNewWalker(ServerLevel level, int centerX, int centerZ) {
        int groundY = sampleMedianGroundY(level, centerX, centerZ);
        int seaFloorMin = Math.max(level.getSeaLevel() + 1, groundY);
        int floorY = Mth.clamp(seaFloorMin + 2, level.getMinBuildHeight() + 10, level.getMaxBuildHeight() - 12);
        BlockPos origin = new BlockPos(centerX, floorY, centerZ);

        movingWalker = true;
        try {
            // Clear volume around and slightly above the walker so trees/hills never clip inside
            for (int dx = -HALF_WIDTH - 1; dx <= HALF_WIDTH + 2; dx++) {
                for (int dz = -HALF_WIDTH - 1; dz <= HALF_WIDTH + 1; dz++) {
                    for (int dy = 0; dy <= MAX_REL_Y + 1; dy++) {
                        BlockPos target = origin.offset(dx, dy, dz);
                        BlockState existing = level.getBlockState(target);
                        if (!existing.isAir() && existing.getDestroySpeed(level, target) >= 0.0F) {
                            clearBlockSilently(level, target);
                        }
                    }
                }
            }

            // 1. Floor (dy = 0): sturdy insulated deepslate/iron deck with visual East (+X) compass stripe
            for (int dx = -HALF_WIDTH; dx <= HALF_WIDTH; dx++) {
                for (int dz = -HALF_WIDTH; dz <= HALF_WIDTH; dz++) {
                    boolean edge = Math.abs(dx) == HALF_WIDTH || Math.abs(dz) == HALF_WIDTH;
                    BlockState floorState;
                    if (edge) {
                        floorState = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                    } else if (dz == 0 && dx >= 0) {
                        // Copper stripe guiding the Dispatcher directly toward the East console (+X)
                        floorState = Blocks.WAXED_CUT_COPPER.defaultBlockState();
                    } else if (dx == -2) {
                        floorState = Blocks.IRON_BLOCK.defaultBlockState();
                    } else {
                        floorState = Blocks.DEEPSLATE_TILES.defaultBlockState();
                    }
                    level.setBlock(origin.offset(dx, 0, dz), floorState, Block.UPDATE_ALL);
                }
            }

            // 2. Solid blind walls (dy = 1..3) - ZERO windows to protect Dispatcher from sky exposure
            for (int dy = 1; dy <= 3; dy++) {
                for (int dx = -HALF_WIDTH; dx <= HALF_WIDTH; dx++) {
                    for (int dz = -HALF_WIDTH; dz <= HALF_WIDTH; dz++) {
                        boolean isBorder = Math.abs(dx) == HALF_WIDTH || Math.abs(dz) == HALF_WIDTH;
                        if (!isBorder) {
                            continue;
                        }
                        boolean isCorner = Math.abs(dx) == HALF_WIDTH && Math.abs(dz) == HALF_WIDTH;
                        BlockState wallState;
                        if (isCorner) {
                            wallState = (dy == 2)
                                    ? Blocks.WAXED_COPPER_BLOCK.defaultBlockState()
                                    : Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                        } else if (dx == -HALF_WIDTH && dy == 2) {
                            // Red hazard band on West (-X) wall facing the Void Wall
                            wallState = Blocks.RED_CONCRETE.defaultBlockState();
                        } else if (dx == HALF_WIDTH && dy == 2) {
                            // Green/copper forward stripe on East (+X) wall
                            wallState = Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState();
                        } else if (dy == 2) {
                            wallState = Blocks.POLISHED_ANDESITE.defaultBlockState();
                        } else {
                            wallState = Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                        }
                        level.setBlock(origin.offset(dx, dy, dz), wallState, Block.UPDATE_ALL);
                    }
                }
            }

            // 3. Heavy solid armor roof (dy = 4) + overhang over exterior boarding step
            for (int dx = -HALF_WIDTH; dx <= HALF_WIDTH; dx++) {
                for (int dz = -HALF_WIDTH; dz <= HALF_WIDTH; dz++) {
                    boolean edge = Math.abs(dx) == HALF_WIDTH || Math.abs(dz) == HALF_WIDTH;
                    boolean centerCross = dx == 0 || dz == 0;
                    BlockState roofState;
                    if (edge) {
                        roofState = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
                    } else if (centerCross) {
                        roofState = Blocks.IRON_BLOCK.defaultBlockState();
                    } else {
                        roofState = Blocks.DEEPSLATE_TILES.defaultBlockState();
                    }
                    level.setBlock(origin.offset(dx, 4, dz), roofState, Block.UPDATE_ALL);
                }
            }

            // 4. Roof radar dish & beacon antenna masts so Diver can spot the base from afar (dy = 5..7)
            level.setBlock(origin.offset(0, 5, 0), Blocks.WAXED_COPPER_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(0, 6, 0), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(0, 7, 0), Blocks.LIGHTNING_ROD.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(2, 5, 2), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(2, 6, 2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(2, 5, -2), Blocks.IRON_BARS.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(2, 6, -2), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(origin.offset(-2, 5, 0), Blocks.BLAST_FURNACE.defaultBlockState()
                    .setValue(BlastFurnaceBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
            level.setBlock(origin.offset(-2, 6, 0), Blocks.COBBLESTONE_WALL.defaultBlockState(), Block.UPDATE_ALL);

            // 5. Key interactive mod blocks
            // Sonar Console at East center, facing West toward Dispatcher
            level.setBlock(
                    origin.offset(getSonarOffset()),
                    ModBlocks.SONAR_CONSOLE.get().defaultBlockState().setValue(SonarConsoleBlock.FACING, Direction.WEST),
                    Block.UPDATE_ALL
            );

            // Base Drive Helm directly next to Sonar Console, facing West
            level.setBlock(
                    origin.offset(getDriveOffset()),
                    ModBlocks.BASE_DRIVE.get().defaultBlockState().setValue(BaseDriveBlock.FACING, Direction.WEST),
                    Block.UPDATE_ALL
            );

            // Tether Anchor Winch embedded in the East wall (accessible both inside AND outside!)
            level.setBlock(
                    origin.offset(getTetherAnchorOffset()),
                    ModBlocks.TETHER_ANCHOR.get().defaultBlockState().setValue(TetherAnchorBlock.ACTIVE, false),
                    Block.UPDATE_ALL
            );

            // Pass-through Transfer Barrel embedded in the East wall (opens even under solid blocks!)
            BlockPos transferPos = origin.offset(getTransferBarrelOffset());
            level.setBlock(
                    transferPos,
                    Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.EAST),
                    Block.UPDATE_ALL
            );
            populateTransferBarrel(level, transferPos);

            // 6. Dispatcher interior workstations along West wall
            level.setBlock(origin.offset(-2, 1, -2), Blocks.CRAFTING_TABLE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(
                    origin.offset(-2, 1, -1),
                    Blocks.FURNACE.defaultBlockState().setValue(FurnaceBlock.FACING, Direction.EAST),
                    Block.UPDATE_ALL
            );
            level.setBlock(
                    origin.offset(-2, 1, 0),
                    Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlastFurnaceBlock.FACING, Direction.EAST),
                    Block.UPDATE_ALL
            );

            BlockPos chestPos1 = origin.offset(-2, 1, 1);
            BlockPos chestPos2 = origin.offset(-2, 1, 2);
            level.setBlock(chestPos1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), SILENT_SET_FLAGS);
            level.setBlock(chestPos2, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.EAST), SILENT_SET_FLAGS);
            populateStarterChests(level, chestPos1, chestPos2);

            // Cozy green bed tucked along the North interior wall
            BlockPos bedFoot = origin.offset(0, 1, -2);
            BlockPos bedHead = origin.offset(-1, 1, -2);
            level.setBlock(
                    bedFoot,
                    Blocks.GREEN_BED.defaultBlockState()
                            .setValue(BedBlock.FACING, Direction.WEST)
                            .setValue(BedBlock.PART, BedPart.FOOT),
                    SILENT_SET_FLAGS
            );
            level.setBlock(
                    bedHead,
                    Blocks.GREEN_BED.defaultBlockState()
                            .setValue(BedBlock.FACING, Direction.WEST)
                            .setValue(BedBlock.PART, BedPart.HEAD),
                    SILENT_SET_FLAGS
            );

            // Warm interior ceiling lighting
            level.setBlock(
                    origin.offset(-1, 3, -1),
                    Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true),
                    Block.UPDATE_ALL
            );
            level.setBlock(
                    origin.offset(1, 3, 1),
                    Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true),
                    Block.UPDATE_ALL
            );

            // 7. Sealed Iron Airlock Door on South wall with inside/outside buttons
            BlockPos doorLow = origin.offset(0, 1, HALF_WIDTH);
            BlockPos doorHigh = origin.offset(0, 2, HALF_WIDTH);
            level.setBlock(
                    doorLow,
                    Blocks.IRON_DOOR.defaultBlockState()
                            .setValue(DoorBlock.FACING, Direction.SOUTH)
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER)
                            .setValue(DoorBlock.OPEN, false),
                    SILENT_SET_FLAGS
            );
            level.setBlock(
                    doorHigh,
                    Blocks.IRON_DOOR.defaultBlockState()
                            .setValue(DoorBlock.FACING, Direction.SOUTH)
                            .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
                            .setValue(DoorBlock.OPEN, false),
                    SILENT_SET_FLAGS
            );
            level.setBlock(
                    origin.offset(1, 2, HALF_WIDTH - 1),
                    Blocks.STONE_BUTTON.defaultBlockState()
                            .setValue(ButtonBlock.FACE, AttachFace.WALL)
                            .setValue(ButtonBlock.FACING, Direction.NORTH),
                    SILENT_SET_FLAGS
            );
            level.setBlock(
                    origin.offset(1, 2, HALF_WIDTH + 1),
                    Blocks.STONE_BUTTON.defaultBlockState()
                            .setValue(ButtonBlock.FACE, AttachFace.WALL)
                            .setValue(ButtonBlock.FACING, Direction.SOUTH),
                    SILENT_SET_FLAGS
            );

            // 8. Exterior East docking ledge & glowing indicator lanterns (physically supported on roof rim!)
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(origin.offset(HALF_WIDTH + 1, 0, dz), Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.setBlock(
                    origin.offset(HALF_WIDTH, 5, 2),
                    Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false),
                    Block.UPDATE_ALL
            );
            level.setBlock(
                    origin.offset(HALF_WIDTH, 5, -2),
                    Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false),
                    Block.UPDATE_ALL
            );

            // 9. Build the 4 adaptive walker stilt legs extending down to solid ground
            buildWalkerLegs(level, origin);
        } finally {
            movingWalker = false;
        }

        spawnExhaustAndSound(level, origin);
        return origin;
    }

    /**
     * Moves the entire walker bunker by (stepX, stepZ) horizontally, adapting smoothly to terrain height.
     */
    public static MoveResult moveWalker(
            ServerLevel level,
            GameStateSavedData gameState,
            int stepX,
            int stepZ,
            boolean consumeFuel,
            boolean isAutopilot
    ) {
        BlockPos oldOrigin = gameState.getWalkerOrigin();
        if (!gameState.isWalkerBuilt() || oldOrigin == null) {
            return new MoveResult(MoveStatus.NOT_BUILT, 0);
        }

        int fuelCost = Math.max(1, (Math.abs(stepX) + Math.abs(stepZ)) * BaseDriveBlock.FUEL_PER_BLOCK);
        if (consumeFuel && gameState.getWalkerFuel() < fuelCost) {
            return new MoveResult(MoveStatus.NO_FUEL, 0);
        }

        int newCx = oldOrigin.getX() + stepX;
        int newCz = oldOrigin.getZ() + stepZ;

        // Verify destination chunks are loaded so we never stall or lose blocks
        for (int cxOff = -HALF_WIDTH - 1; cxOff <= HALF_WIDTH + 2; cxOff += 4) {
            for (int czOff = -HALF_WIDTH - 1; czOff <= HALF_WIDTH + 1; czOff += 4) {
                if (!level.isLoaded(new BlockPos(newCx + cxOff, oldOrigin.getY(), newCz + czOff))) {
                    return new MoveResult(MoveStatus.UNLOADED, 0);
                }
            }
        }

        // Remove old legs temporarily ONLY in calculation? No, sample ground outside old cabin footprint or after ignoring walker!
        int targetGroundY = sampleGroundIgnoringWalker(level, newCx, newCz, oldOrigin);
        int oldExpectedGroundY = oldOrigin.getY() - 2;
        int dropDepth = oldExpectedGroundY - targetGroundY;

        int safeDropLimit = isAutopilot ? 5 : MAX_SAFE_STEP_DROP;
        if (dropDepth >= safeDropLimit && targetGroundY > level.getSeaLevel() - 1) {
            return new MoveResult(MoveStatus.CLIFF_BLOCKED, dropDepth);
        }
        // Also catch deep dry chasms below sea level
        if (dropDepth >= safeDropLimit && level.getBlockState(new BlockPos(newCx, Math.max(level.getMinBuildHeight(), targetGroundY + 1), newCz)).getFluidState().isEmpty()) {
            return new MoveResult(MoveStatus.CLIFF_BLOCKED, dropDepth);
        }

        int effectiveGround = Math.max(level.getSeaLevel() + 1, targetGroundY);
        int desiredFloorY = effectiveGround + 2;
        int clampedDeltaY = Mth.clamp(desiredFloorY - oldOrigin.getY(), -MAX_SAFE_STEP_DROP, MAX_SAFE_STEP_CLIMB);
        int newFloorY = Mth.clamp(oldOrigin.getY() + clampedDeltaY, level.getMinBuildHeight() + 10, level.getMaxBuildHeight() - 12);

        BlockPos newOrigin = new BlockPos(newCx, newFloorY, newCz);
        int deltaX = newOrigin.getX() - oldOrigin.getX();
        int deltaY = newOrigin.getY() - oldOrigin.getY();
        int deltaZ = newOrigin.getZ() - oldOrigin.getZ();

        if (consumeFuel && !gameState.consumeFuel(fuelCost)) {
            return new MoveResult(MoveStatus.NO_FUEL, 0);
        }

        // Capture all entities currently inside the bunker cabin (Dispatcher, pets, loose items)
        AABB cabinInterior = new AABB(
                oldOrigin.getX() - HALF_WIDTH + 0.1D,
                oldOrigin.getY() + 0.5D,
                oldOrigin.getZ() - HALF_WIDTH + 0.1D,
                oldOrigin.getX() + HALF_WIDTH + 0.9D,
                oldOrigin.getY() + 4.1D,
                oldOrigin.getZ() + HALF_WIDTH + 0.9D
        );
        List<Entity> riders = level.getEntities((Entity) null, cabinInterior, e -> !e.isRemoved());

        movingWalker = true;
        try {
            // 1. Snapshot every block + BlockEntity NBT in the walker bounds (including East dock ledge & South exterior button)
            List<SavedBlock> solidPass = new ArrayList<>();
            List<SavedBlock> fragilePass = new ArrayList<>();

            for (int dx = -HALF_WIDTH; dx <= HALF_WIDTH + 1; dx++) {
                for (int dz = -HALF_WIDTH; dz <= HALF_WIDTH + 1; dz++) {
                    for (int dy = 0; dy <= MAX_REL_Y; dy++) {
                        if (!isPartOfWalkerBounds(dx, dy, dz)) {
                            continue;
                        }
                        BlockPos srcPos = oldOrigin.offset(dx, dy, dz);
                        BlockState state = level.getBlockState(srcPos);
                        if (state.isAir()) {
                            continue;
                        }
                        if (state.getDestroySpeed(level, srcPos) < 0.0F) {
                            continue;
                        }
                        CompoundTag beTag = null;
                        BlockEntity be = level.getBlockEntity(srcPos);
                        if (be != null) {
                            beTag = be.saveWithoutMetadata();
                        }
                        SavedBlock entry = new SavedBlock(dx, dy, dz, state, beTag);
                        if (state.isSolidRender(level, srcPos)) {
                            solidPass.add(entry);
                        } else {
                            fragilePass.add(entry);
                        }
                    }
                }
            }

            // 2. Remove old walker stilt legs cleanly
            clearWalkerLegs(level, oldOrigin);

            // 3. Remove old walker blocks (fragile top-down first, clearing containers so NOTHING drops/duplicates)
            for (SavedBlock b : fragilePass) {
                clearBlockSilently(level, oldOrigin.offset(b.dx(), b.dy(), b.dz()));
            }
            for (SavedBlock b : solidPass) {
                clearBlockSilently(level, oldOrigin.offset(b.dx(), b.dy(), b.dz()));
            }

            // 4. Clear overlapping terrain/foliage at the new destination interior & shell
            for (int dx = -HALF_WIDTH; dx <= HALF_WIDTH + 1; dx++) {
                for (int dz = -HALF_WIDTH; dz <= HALF_WIDTH + 1; dz++) {
                    for (int dy = 0; dy <= MAX_REL_Y; dy++) {
                        if (!isPartOfWalkerBounds(dx, dy, dz)) {
                            continue;
                        }
                        BlockPos dst = newOrigin.offset(dx, dy, dz);
                        BlockState existing = level.getBlockState(dst);
                        if (!existing.isAir() && existing.getDestroySpeed(level, dst) >= 0.0F) {
                            clearBlockSilently(level, dst);
                        }
                    }
                }
            }

            // 5. Place solid shell/blocks first, then fragile blocks (doors, beds, buttons, lanterns)
            for (SavedBlock b : solidPass) {
                placeSavedBlock(level, newOrigin, b);
            }
            for (SavedBlock b : fragilePass) {
                placeSavedBlock(level, newOrigin, b);
            }

            // 6. Rebuild fresh adaptive stilt legs down to terrain beneath new corners
            buildWalkerLegs(level, newOrigin);
        } finally {
            movingWalker = false;
        }

        // 7. Carry interior riders (Dispatcher, items, etc.) smoothly along with the moving cabin
        for (Entity rider : riders) {
            double nx = rider.getX() + deltaX;
            double ny = rider.getY() + deltaY + 0.05D;
            double nz = rider.getZ() + deltaZ;
            if (rider instanceof ServerPlayer sp) {
                sp.teleportTo(level, nx, ny, nz, sp.getYRot(), sp.getXRot());
                sp.resetFallDistance();
            } else {
                rider.teleportTo(nx, ny, nz);
                rider.resetFallDistance();
            }
        }

        // 8. Translate linked Sonar Console positions, Diver Tether Anchors, and Dispatcher respawn point
        BlockPos oldAnchorMin = oldOrigin.offset(-HALF_WIDTH, 0, -HALF_WIDTH);
        BlockPos oldAnchorMax = oldOrigin.offset(HALF_WIDTH + 1, MAX_REL_Y, HALF_WIDTH + 1);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
            if (data == null) {
                continue;
            }
            boolean changed = false;

            if (data.isTethered()
                    && data.getTetherPos() != null
                    && level.dimension().equals(data.getTetherDimension())
                    && isInBox(data.getTetherPos(), oldAnchorMin, oldAnchorMax)) {
                BlockPos shiftedAnchor = data.getTetherPos().offset(deltaX, deltaY, deltaZ);
                data.attachTether(shiftedAnchor, level.dimension());
                changed = true;
            }

            if (data.getLinkedSonarPos() != null
                    && player.serverLevel() == level
                    && isInBox(data.getLinkedSonarPos(), oldAnchorMin, oldAnchorMax)) {
                data.setLinkedSonarPos(data.getLinkedSonarPos().offset(deltaX, deltaY, deltaZ));
                changed = true;
            }

            if (data.getRole() == PlayerRole.DISPATCHER && player.serverLevel() == level) {
                BlockPos respawn = newOrigin.offset(getDispatcherSpawnOffset());
                player.setRespawnPosition(level.dimension(), respawn, -90.0F, true, false);
            } else if (data.getRole() == PlayerRole.DIVER && player.serverLevel() == level) {
                int rx = newOrigin.getX() + HALF_WIDTH + 2;
                int rz = newOrigin.getZ();
                int ry = Math.max(level.getSeaLevel() + 1,
                        level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, rx, rz));
                player.setRespawnPosition(level.dimension(), new BlockPos(rx, ry, rz), -90.0F, true, false);
            }

            if (changed) {
                PlayerRoleCapability.sync(player);
            }
        }

        // 9. Save updated walker state & refresh Dispatcher sonar overlays
        gameState.setWalkerOrigin(newOrigin);
        gameState.setLastMoveGameTime(level.getGameTime());
        gameState.updateDistanceFromOriginX(newOrigin.getX());
        gameState.setCorridorZ(newOrigin.getZ());

        spawnExhaustAndSound(level, newOrigin);

        for (ServerPlayer player : level.players()) {
            if (PlayerRoleCapability.getRole(player) == PlayerRole.DISPATCHER) {
                SonarScanner.sendScanToDispatcher(level, player, false);
            }
        }

        return new MoveResult(MoveStatus.MOVED, Math.max(0, dropDepth));
    }

    private static boolean isPartOfWalkerBounds(int dx, int dy, int dz) {
        // Core 7x7 hull & roof & antenna masts
        if (dx >= -HALF_WIDTH && dx <= HALF_WIDTH && dz >= -HALF_WIDTH && dz <= HALF_WIDTH) {
            return dy >= 0 && dy <= MAX_REL_Y;
        }
        // East boarding ledge
        if (dx == HALF_WIDTH + 1 && dz >= -2 && dz <= 2 && dy == 0) {
            return true;
        }
        // South exterior airlock button
        if (dz == HALF_WIDTH + 1 && dx == 1 && dy == 2) {
            return true;
        }
        return false;
    }

    private static void placeSavedBlock(ServerLevel level, BlockPos newOrigin, SavedBlock b) {
        BlockPos dst = newOrigin.offset(b.dx(), b.dy(), b.dz());
        level.setBlock(dst, b.state(), SILENT_SET_FLAGS);
        if (b.beTag() != null) {
            BlockEntity newBe = level.getBlockEntity(dst);
            if (newBe != null) {
                newBe.load(b.beTag());
                newBe.setChanged();
            }
        }
    }

    private static void clearBlockSilently(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be != null) {
            Clearable.tryClear(be);
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), SILENT_SET_FLAGS);
    }

    private static void buildWalkerLegs(ServerLevel level, BlockPos origin) {
        int[][] corners = {
                {-HALF_WIDTH, -HALF_WIDTH},
                {-HALF_WIDTH, HALF_WIDTH},
                {HALF_WIDTH, -HALF_WIDTH},
                {HALF_WIDTH, HALF_WIDTH}
        };
        int minY = level.getMinBuildHeight() + 1;

        for (int[] c : corners) {
            int lx = origin.getX() + c[0];
            int lz = origin.getZ() + c[1];
            for (int depth = 1; depth <= LEG_MAX_DEPTH; depth++) {
                int ly = origin.getY() - depth;
                if (ly <= minY) {
                    break;
                }
                BlockPos legPos = new BlockPos(lx, ly, lz);
                BlockState existing = level.getBlockState(legPos);
                if (existing.blocksMotion() && existing.getFluidState().isEmpty() && !isWalkerLegBlock(existing)) {
                    break;
                }
                BlockState legState;
                if (depth == 1) {
                    legState = Blocks.WAXED_OXIDIZED_COPPER.defaultBlockState();
                } else if (depth % 3 == 0) {
                    legState = Blocks.IRON_BLOCK.defaultBlockState();
                } else {
                    legState = Blocks.POLISHED_DEEPSLATE_WALL.defaultBlockState();
                }
                level.setBlock(legPos, legState, SILENT_SET_FLAGS);
            }
        }
    }

    private static void clearWalkerLegs(ServerLevel level, BlockPos origin) {
        int[][] corners = {
                {-HALF_WIDTH, -HALF_WIDTH},
                {-HALF_WIDTH, HALF_WIDTH},
                {HALF_WIDTH, -HALF_WIDTH},
                {HALF_WIDTH, HALF_WIDTH}
        };
        int minY = level.getMinBuildHeight() + 1;

        for (int[] c : corners) {
            int lx = origin.getX() + c[0];
            int lz = origin.getZ() + c[1];
            for (int depth = 1; depth <= LEG_MAX_DEPTH; depth++) {
                int ly = origin.getY() - depth;
                if (ly <= minY) {
                    break;
                }
                BlockPos legPos = new BlockPos(lx, ly, lz);
                BlockState state = level.getBlockState(legPos);
                if (isWalkerLegBlock(state)) {
                    BlockState replacement = (ly <= level.getSeaLevel() - 1 && hasAdjacentWater(level, legPos))
                            ? Blocks.WATER.defaultBlockState()
                            : Blocks.AIR.defaultBlockState();
                    level.setBlock(legPos, replacement, SILENT_SET_FLAGS);
                } else {
                    break;
                }
            }
        }
    }

    private static boolean hasAdjacentWater(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).is(Blocks.WATER)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isWalkerLegBlock(BlockState state) {
        return state.is(Blocks.WAXED_OXIDIZED_COPPER)
                || state.is(Blocks.POLISHED_DEEPSLATE_WALL)
                || state.is(Blocks.IRON_BLOCK);
    }

    private static int sampleMedianGroundY(ServerLevel level, int cx, int cz) {
        int[] samples = new int[]{
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx - HALF_WIDTH, cz - HALF_WIDTH) - 1,
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx - HALF_WIDTH, cz + HALF_WIDTH) - 1,
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + HALF_WIDTH, cz - HALF_WIDTH) - 1,
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + HALF_WIDTH, cz + HALF_WIDTH) - 1,
                level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1
        };
        Arrays.sort(samples);
        return samples[2];
    }

    private static int sampleGroundIgnoringWalker(ServerLevel level, int cx, int cz, BlockPos oldOrigin) {
        int[][] pts = {
                {cx - HALF_WIDTH, cz - HALF_WIDTH},
                {cx - HALF_WIDTH, cz + HALF_WIDTH},
                {cx + HALF_WIDTH, cz - HALF_WIDTH},
                {cx + HALF_WIDTH, cz + HALF_WIDTH},
                {cx, cz}
        };
        int[] samples = new int[pts.length];
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minY = level.getMinBuildHeight() + 1;

        for (int i = 0; i < pts.length; i++) {
            int px = pts[i][0];
            int pz = pts[i][1];
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, px, pz) - 1;
            while (y > minY) {
                cursor.set(px, y, pz);
                boolean inOldWalker = Math.abs(px - oldOrigin.getX()) <= HALF_WIDTH + 1
                        && Math.abs(pz - oldOrigin.getZ()) <= HALF_WIDTH + 1
                        && y >= oldOrigin.getY() - 1
                        && y <= oldOrigin.getY() + MAX_REL_Y;
                if (inOldWalker) {
                    y = oldOrigin.getY() - 2;
                    continue;
                }
                BlockState st = level.getBlockState(cursor);
                if (st.blocksMotion() && !isWalkerLegBlock(st)) {
                    break;
                }
                y--;
            }
            samples[i] = y;
        }
        Arrays.sort(samples);
        return samples[2];
    }

    private static void populateStarterChests(ServerLevel level, BlockPos pos1, BlockPos pos2) {
        if (level.getBlockEntity(pos1) instanceof ChestBlockEntity c1) {
            c1.setItem(0, new ItemStack(Items.COAL, 32));
            c1.setItem(1, new ItemStack(Items.OAK_LOG, 32));
            c1.setItem(2, new ItemStack(Items.COBBLESTONE, 64));
            c1.setItem(3, new ItemStack(Items.IRON_INGOT, 16));
            c1.setItem(4, new ItemStack(Items.COPPER_INGOT, 12));
            c1.setItem(5, new ItemStack(Items.REDSTONE, 16));
            c1.setItem(6, new ItemStack(Items.GLOWSTONE_DUST, 8));
            c1.setItem(7, new ItemStack(Items.TORCH, 32));
            c1.setItem(8, new ItemStack(ModItems.SIGNAL_FLARE.get(), 12));
            c1.setChanged();
        }
        if (level.getBlockEntity(pos2) instanceof ChestBlockEntity c2) {
            c2.setItem(0, new ItemStack(Items.COOKED_BEEF, 24));
            c2.setItem(1, new ItemStack(Items.BREAD, 24));
            c2.setItem(2, new ItemStack(Items.GOLDEN_APPLE, 2));
            c2.setItem(3, new ItemStack(Items.IRON_PICKAXE, 1));
            c2.setItem(4, new ItemStack(Items.IRON_AXE, 1));
            c2.setItem(5, new ItemStack(Items.IRON_SHOVEL, 1));
            c2.setItem(6, new ItemStack(Items.IRON_SWORD, 1));
            c2.setItem(7, new ItemStack(Items.SHIELD, 1));
            c2.setItem(8, new ItemStack(Items.WATER_BUCKET, 1));
            c2.setChanged();
        }
    }

    private static void populateTransferBarrel(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel) {
            barrel.setItem(0, new ItemStack(ModItems.SIGNAL_FLARE.get(), 8));
            barrel.setItem(1, new ItemStack(Items.TORCH, 24));
            barrel.setItem(2, new ItemStack(Items.COOKED_BEEF, 12));
            barrel.setItem(3, new ItemStack(Items.COAL, 16));
            barrel.setChanged();
        }
    }

    private static void spawnExhaustAndSound(ServerLevel level, BlockPos origin) {
        level.playSound(null, origin, SoundEvents.IRON_GOLEM_STEP, SoundSource.BLOCKS, 1.0F, 0.55F);
        level.playSound(null, origin, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.9F, 0.65F);

        int[][] corners = {
                {-HALF_WIDTH, -HALF_WIDTH},
                {-HALF_WIDTH, HALF_WIDTH},
                {HALF_WIDTH, -HALF_WIDTH},
                {HALF_WIDTH, HALF_WIDTH}
        };
        for (int[] c : corners) {
            level.sendParticles(
                    ParticleTypes.LARGE_SMOKE,
                    origin.getX() + c[0] + 0.5D,
                    origin.getY() - 0.5D,
                    origin.getZ() + c[1] + 0.5D,
                    6,
                    0.4D, 0.3D, 0.4D,
                    0.03D
            );
        }
        // Exhaust puff from roof chimney
        level.sendParticles(
                ParticleTypes.CAMPFIRE_COSY_SMOKE,
                origin.getX() - 1.5D,
                origin.getY() + 7.2D,
                origin.getZ() + 0.5D,
                5,
                0.2D, 0.4D, 0.2D,
                0.02D
        );
    }

    private static boolean isInBox(BlockPos p, BlockPos min, BlockPos max) {
        return p.getX() >= min.getX() && p.getX() <= max.getX()
                && p.getY() >= min.getY() && p.getY() <= max.getY()
                && p.getZ() >= min.getZ() && p.getZ() <= max.getZ();
    }

    public enum MoveStatus {
        MOVED,
        NO_FUEL,
        CLIFF_BLOCKED,
        UNLOADED,
        NOT_BUILT
    }

    public record MoveResult(MoveStatus status, int dropDepth) {
    }

    private record SavedBlock(int dx, int dy, int dz, BlockState state, @Nullable CompoundTag beTag) {
    }
}
