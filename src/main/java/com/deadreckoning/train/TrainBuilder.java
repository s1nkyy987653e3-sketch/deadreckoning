package com.deadreckoning.train;

import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncTrainStepPacket;
import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.registry.ModItems;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.sonar.SonarConsoleBlock;
import com.deadreckoning.tether.TetherAnchorBlock;
import com.deadreckoning.world.AbyssCanyonChunkGenerator;
import com.deadreckoning.world.BaseDriveBlock;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import java.util.EnumSet;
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
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds and seamlessly relocates the 3-car Armored Expedition Train ("DR-1047"):
 * <ol>
 *   <li>Locomotive & Panoramic 3D Dispatcher Cab (dx = +1..+10)</li>
 *   <li>Windowed Workshop & Dual-Airlock Tether Carriage (dx = -9..-1)</li>
 *   <li>Rear Armored Cargo & Observation Flatcar (dx = -15..-11)</li>
 * </ol>
 */
public final class TrainBuilder {
    public static final int MIN_REL_X = -15;
    public static final int MAX_REL_X = 10;
    public static final int MIN_REL_Z = -2;
    public static final int MAX_REL_Z = 2;
    public static final int MIN_REL_Y = -1;
    public static final int MAX_REL_Y = 5;

    public static final BlockPos OFFSET_SEAT = new BlockPos(4, 1, 0);
    public static final BlockPos OFFSET_CONTROLS = new BlockPos(5, 1, 0);
    public static final BlockPos OFFSET_GAUGES = new BlockPos(6, 1, 0);
    public static final BlockPos OFFSET_CRT = new BlockPos(5, 1, 1);
    public static final BlockPos OFFSET_SWITCH_PANEL = new BlockPos(4, 1, 1);
    public static final BlockPos OFFSET_LINE_MAP = new BlockPos(5, 1, -1);
    public static final BlockPos OFFSET_SONAR = new BlockPos(2, 1, 1);
    public static final BlockPos OFFSET_FIREBOX = new BlockPos(2, 1, -1);
    public static final BlockPos OFFSET_TETHER = new BlockPos(-6, 1, -1);
    public static final BlockPos OFFSET_SMOKESTACK = new BlockPos(2, 5, 0);
    public static final BlockPos OFFSET_DISPATCHER_SPAWN = new BlockPos(3, 1, 0);
    public static final BlockPos OFFSET_DIVER_SPAWN = new BlockPos(-5, 1, 0);
    // v2.2 onboard 3D devices
    public static final BlockPos OFFSET_CASSETTE_DECK = new BlockPos(3, 1, 1);
    public static final BlockPos OFFSET_UPGRADE_STATION = new BlockPos(-7, 1, -1);
    public static final BlockPos OFFSET_GUN_WORKBENCH = new BlockPos(-8, 1, -1);
    public static final BlockPos OFFSET_REPAIR_BOILER = new BlockPos(3, 1, -1);
    public static final BlockPos OFFSET_REPAIR_BRAKES = new BlockPos(-6, 1, 1);
    public static final BlockPos OFFSET_REPAIR_SONAR = new BlockPos(2, 2, 1);

    private static final int SILENT_SET_FLAGS =
            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static final int[] BEAM_OFFSETS_X = {13, 19, 26};

    private static boolean movingTrain = false;

    private TrainBuilder() {
    }

    public static boolean isMovingTrain() {
        return movingTrain;
    }

    public static void setMovingFlag(boolean moving) {
        movingTrain = moving;
    }

    public static boolean isInsideTrainFootprint(@Nullable BlockPos origin, BlockPos target) {
        if (origin == null) {
            return false;
        }
        int dx = target.getX() - origin.getX();
        int dy = target.getY() - origin.getY();
        int dz = target.getZ() - origin.getZ();
        return dx >= MIN_REL_X - 1 && dx <= MAX_REL_X + 1
                && dy >= MIN_REL_Y && dy <= MAX_REL_Y + 1
                && dz >= MIN_REL_Z - 1 && dz <= MAX_REL_Z + 1;
    }

    public static void clearOldTrain(ServerLevel level, BlockPos origin) {
        movingTrain = true;
        try {
            clearHeadlightBeam(level, origin);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int dx = MIN_REL_X - 1; dx <= MAX_REL_X; dx++) {
                for (int dz = MIN_REL_Z - 1; dz <= MAX_REL_Z + 1; dz++) {
                    boolean exterior = dx < MIN_REL_X || dz < MIN_REL_Z || dz > MAX_REL_Z;
                    for (int dy = MAX_REL_Y; dy >= MIN_REL_Y; dy--) {
                        p.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                        if (!level.isLoaded(p)) {
                            continue;
                        }
                        if (exterior) {
                            if (level.getBlockState(p).is(ModBlocks.TRAIN_LADDER.get())) {
                                level.setBlock(p, Blocks.AIR.defaultBlockState(), SILENT_SET_FLAGS);
                            }
                            continue;
                        }
                        BlockEntity be = level.getBlockEntity(p);
                        if (be != null) {
                            Clearable.tryClear(be);
                        }
                        if (dy == -1) {
                            restoreTrackBlock(level, p.getX(), p.getY(), p.getZ());
                        } else {
                            level.setBlock(p, Blocks.AIR.defaultBlockState(), SILENT_SET_FLAGS);
                        }
                    }
                }
            }
        } finally {
            movingTrain = false;
        }
    }

    public static void buildNewTrain(ServerLevel level, BlockPos origin) {
        // Ensure all chunks covering the train & immediate track are loaded
        for (int cx = (origin.getX() + MIN_REL_X - 4) >> 4; cx <= (origin.getX() + MAX_REL_X + 32) >> 4; cx++) {
            for (int cz = (origin.getZ() - 8) >> 4; cz <= (origin.getZ() + 8) >> 4; cz++) {
                level.getChunk(cx, cz);
            }
        }

        // First clear volume to air and make sure viaduct track deck exists underneath
        movingTrain = true;
        try {
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int dx = MIN_REL_X; dx <= MAX_REL_X; dx++) {
                for (int dz = MIN_REL_Z; dz <= MAX_REL_Z; dz++) {
                    for (int dy = MIN_REL_Y; dy <= MAX_REL_Y; dy++) {
                        BlockPos p = origin.offset(dx, dy, dz);
                        BlockEntity be = level.getBlockEntity(p);
                        if (be != null) {
                            Clearable.tryClear(be);
                        }
                        level.setBlock(p, air, SILENT_SET_FLAGS);
                    }
                }
            }

            BlockState hullDark = ModBlocks.TRAIN_HULL_DARK.get().defaultBlockState();
            BlockState hullRed = ModBlocks.TRAIN_HULL_CRIMSON.get().defaultBlockState();
            BlockState grate = ModBlocks.TRAIN_GRATE_FLOOR.get().defaultBlockState();
            BlockState hazard = ModBlocks.HAZARD_STEEL.get().defaultBlockState();
            BlockState window = ModBlocks.TRAIN_WINDOW.get().defaultBlockState();
            BlockState headlightEast = ModBlocks.TRAIN_HEADLIGHT.get().defaultBlockState()
                    .setValue(ToggleLampBlock.FACING, Direction.EAST)
                    .setValue(ToggleLampBlock.LIT, true);
            BlockState cabLamp = ModBlocks.CAB_LAMP.get().defaultBlockState()
                    .setValue(ToggleLampBlock.FACING, Direction.WEST)
                    .setValue(ToggleLampBlock.LIT, true);
            BlockState roofSlab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
            BlockState wheel = Blocks.ANVIL.defaultBlockState();
            BlockState axle = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            BlockState bars = Blocks.IRON_BARS.defaultBlockState();
            BlockState chain = Blocks.CHAIN.defaultBlockState();
            BlockState hangLantern = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
            BlockState tailRed = ModBlocks.SIGNAL_LAMP.get().defaultBlockState()
                    .setValue(SignalLampBlock.FACING, Direction.WEST)
                    .setValue(SignalLampBlock.SIGNAL, SignalLampBlock.SignalColor.RED);
            BlockState strutY = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Y);
            BlockState strutZ = ModBlocks.CATENARY_STRUT.get().defaultBlockState().setValue(CatenaryStrutBlock.AXIS, Direction.Axis.Z);

            // Restore continuous rail under entire train baseline, then stamp bogie wheels on top
            for (int dx = MIN_REL_X; dx <= MAX_REL_X; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    restoreTrackBlock(level, origin.getX() + dx, origin.getY() - 1, origin.getZ() + dz);
                }
            }
            int[] wheelXs = {9, 7, 3, -2, -4, -7, -12, -14};
            for (int wx : wheelXs) {
                set(level, origin, wx, -1, -1, wheel);
                set(level, origin, wx, -1, 0, axle);
                set(level, origin, wx, -1, 1, wheel);
            }

            // ═══════════════════════════════════════════════════════════════════
            // CAR 1: LOCOMOTIVE & PANORAMIC 3D DISPATCHER CAB (dx = +1 .. +10)
            // ═══════════════════════════════════════════════════════════════════
            // Floor & armored skirt (dx = +1 .. +10)
            for (int dx = 1; dx <= 10; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (dx == 10) {
                        // Sloped front cowcatcher bumper
                        if (Math.abs(dz) <= 1) {
                            set(level, origin, dx, 0, dz, hazard);
                        }
                    } else if (dx == 9 && Math.abs(dz) == 2) {
                        set(level, origin, dx, 0, dz, hazard);
                    } else {
                        set(level, origin, dx, 0, dz, Math.abs(dz) == 2 ? hullDark : grate);
                    }
                }
            }

            // Sleek low front hood (dx = +8 .. +9, dy = 1 only -> unobstructed panoramic windshield above!)
            for (int dz = -1; dz <= 1; dz++) {
                set(level, origin, 8, 1, dz, hullDark);
                set(level, origin, 9, 1, dz, headlightEast); // 3 iconic glowing lower headlamps!
            }
            set(level, origin, 8, 1, -2, hullRed);
            set(level, origin, 8, 1, 2, hullRed);
            set(level, origin, 9, 1, -2, hullDark);
            set(level, origin, 9, 1, 2, hullDark);

            // Cab walls (dx = +1 .. +7)
            for (int dx = 1; dx <= 7; dx++) {
                for (int dy = 1; dy <= 3; dy++) {
                    for (int dz : new int[]{-2, 2}) {
                        BlockState s;
                        if (dy == 1) {
                            s = hullRed; // Signature crimson & white racing belt stripe
                        } else if (dy == 2 && (dx == 3 || dx == 4 || dx == 6)) {
                            s = window;  // Side cab observation windows
                        } else {
                            s = hullDark;
                        }
                        set(level, origin, dx, dy, dz, s);
                    }
                }
                // Solid armored roof (dy = 4) protects Dispatcher from open sky penalty
                for (int dz = -2; dz <= 2; dz++) {
                    set(level, origin, dx, 4, dz, hullDark);
                }
                // Subtle roof crown slabs
                for (int dz = -1; dz <= 1; dz++) {
                    set(level, origin, dx, 5, dz, roofSlab);
                }
            }

            // Front panoramic windshield bulkhead (dx = +7)
            for (int dz = -1; dz <= 1; dz++) {
                set(level, origin, 7, 1, dz, hullDark);
                set(level, origin, 7, 2, dz, window); // Full 3-wide seamless front glass!
                set(level, origin, 7, 3, dz, hullDark);
            }
            // Iconic upper central locomotive headlamp (Photo #2 1-top + 3-bottom lamp triangle!)
            set(level, origin, 7, 4, 0, headlightEast);
            set(level, origin, 7, 5, 0, hullDark);

            // Locomotive Smokestack (behind cab so it NEVER blocks windshield, streams thick white steam!)
            set(level, origin, 2, 5, 0, hullDark);
            set(level, origin, 3, 5, 0, strutY);

            // Cab rear bulkhead archway (dx = +1)
            for (int dy = 1; dy <= 3; dy++) {
                set(level, origin, 1, dy, -1, hullDark);
                set(level, origin, 1, dy, 1, hullDark);
            }
            set(level, origin, 1, 3, 0, hullDark);

            // ── Interactive 3D Dispatcher Cab Dashboard (Photo #1 faithful layout!) ──
            // Engineer chair centered facing East (+X) straight down the tracks
            set(level, origin, OFFSET_SEAT.getX(), OFFSET_SEAT.getY(), OFFSET_SEAT.getZ(),
                    ModBlocks.CAB_SEAT.get().defaultBlockState().setValue(CabSeatBlock.FACING, Direction.EAST));

            // Center lever desk: 3D Throttle (black) + Brake (red) levers
            set(level, origin, OFFSET_CONTROLS.getX(), OFFSET_CONTROLS.getY(), OFFSET_CONTROLS.getZ(),
                    ModBlocks.CAB_CONTROLS.get().defaultBlockState().setValue(CabControlsBlock.FACING, Direction.WEST));

            // Front analog gauge cluster: 3 backlit 128x128 dials + LED tower + animated 3D wipers!
            set(level, origin, OFFSET_GAUGES.getX(), OFFSET_GAUGES.getY(), OFFSET_GAUGES.getZ(),
                    ModBlocks.CAB_GAUGES.get().defaultBlockState().setValue(CabGaugesBlock.FACING, Direction.WEST));

            // Left desk corner counter + warm amber brass cab lantern (Photo #1!)
            set(level, origin, 6, 1, -1, hullDark);
            set(level, origin, 6, 2, -1, cabLamp);

            // Left console: 3D vertical glowing LINE MAP + status LEDs + Radio + Creeper Mug!
            set(level, origin, OFFSET_LINE_MAP.getX(), OFFSET_LINE_MAP.getY(), OFFSET_LINE_MAP.getZ(),
                    ModBlocks.CAB_LINE_MAP.get().defaultBlockState().setValue(CabLineMapBlock.FACING, Direction.WEST));

            // Right desk corner riser + angled 3D green CRT Dispatch/Sonar terminal + side 8-button switchboard right beside seat!
            set(level, origin, 6, 1, 1, hullDark);
            set(level, origin, OFFSET_CRT.getX(), OFFSET_CRT.getY(), OFFSET_CRT.getZ(),
                    ModBlocks.CAB_CRT_PANEL.get().defaultBlockState().setValue(CabCrtPanelBlock.FACING, Direction.WEST));
            set(level, origin, OFFSET_SWITCH_PANEL.getX(), OFFSET_SWITCH_PANEL.getY(), OFFSET_SWITCH_PANEL.getZ(),
                    ModBlocks.CAB_SWITCH_PANEL.get().defaultBlockState().setValue(CabSwitchPanelBlock.FACING, Direction.NORTH));

            // Rear cab systems: Boiler Firebox fuel loader, Sonar Console, 3D Cassette Deck & Repair Nodes!
            set(level, origin, OFFSET_FIREBOX.getX(), OFFSET_FIREBOX.getY(), OFFSET_FIREBOX.getZ(),
                    ModBlocks.BASE_DRIVE.get().defaultBlockState().setValue(BaseDriveBlock.FACING, Direction.EAST));
            set(level, origin, OFFSET_SONAR.getX(), OFFSET_SONAR.getY(), OFFSET_SONAR.getZ(),
                    ModBlocks.SONAR_CONSOLE.get().defaultBlockState().setValue(SonarConsoleBlock.FACING, Direction.EAST));
            set(level, origin, OFFSET_CASSETTE_DECK.getX(), OFFSET_CASSETTE_DECK.getY(), OFFSET_CASSETTE_DECK.getZ(),
                    ModBlocks.CASSETTE_DECK.get().defaultBlockState().setValue(CassetteDeckBlock.FACING, Direction.NORTH));
            set(level, origin, OFFSET_REPAIR_BOILER.getX(), OFFSET_REPAIR_BOILER.getY(), OFFSET_REPAIR_BOILER.getZ(),
                    ModBlocks.REPAIR_NODE.get().defaultBlockState()
                            .setValue(RepairNodeBlock.FACING, Direction.SOUTH)
                            .setValue(RepairNodeBlock.NODE_TYPE, RepairNodeType.BOILER));
            set(level, origin, OFFSET_REPAIR_SONAR.getX(), OFFSET_REPAIR_SONAR.getY(), OFFSET_REPAIR_SONAR.getZ(),
                    ModBlocks.REPAIR_NODE.get().defaultBlockState()
                            .setValue(RepairNodeBlock.FACING, Direction.EAST)
                            .setValue(RepairNodeBlock.NODE_TYPE, RepairNodeType.SONAR));
            set(level, origin, 3, 3, 0, hangLantern);

            // ═══════════════════════════════════════════════════════════════════
            // COUPLER GANGWAY 1 (dx = 0)
            // ═══════════════════════════════════════════════════════════════════
            for (int dz = -1; dz <= 1; dz++) {
                set(level, origin, 0, 0, dz, dz == 0 ? hazard : grate);
                set(level, origin, 0, 4, dz, hullDark); // Covered bellows roof keeps Dispatcher safe!
            }
            for (int dy = 1; dy <= 3; dy++) {
                set(level, origin, 0, dy, -1, bars);
                set(level, origin, 0, dy, 1, bars);
            }
            set(level, origin, 0, 0, -2, chain);
            set(level, origin, 0, 0, 2, chain);

            // ═══════════════════════════════════════════════════════════════════
            // CAR 2: WINDOWED WORKSHOP & TETHER AIRLOCK CARRIAGE (dx = -9 .. -1)
            // ═══════════════════════════════════════════════════════════════════
            for (int dx = -9; dx <= -1; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockState floor = (dx == -5 && Math.abs(dz) == 2) ? hazard
                            : (Math.abs(dz) == 2 ? hullDark : grate);
                    set(level, origin, dx, 0, dz, floor);
                    set(level, origin, dx, 4, dz, hullDark);
                }
                for (int dz = -1; dz <= 1; dz++) {
                    set(level, origin, dx, 5, dz, roofSlab);
                }
                for (int dy = 1; dy <= 3; dy++) {
                    for (int dz : new int[]{-2, 2}) {
                        if (dx == -5 && (dy == 1 || dy == 2)) {
                            continue; // Dual side exit airlock doors placed below
                        }
                        BlockState s;
                        if (dy == 1) {
                            s = hullRed;
                        } else if (dy == 2 && (dx == -2 || dx == -3 || dx == -7 || dx == -8)) {
                            s = window; // Warm glowing side carriage windows (Photo #2!)
                        } else {
                            s = hullDark;
                        }
                        set(level, origin, dx, dy, dz, s);
                    }
                }
            }

            // Front (-1) and Rear (-9) carriage end bulkheads with central walkthrough archway
            for (int endX : new int[]{-1, -9}) {
                for (int dy = 1; dy <= 3; dy++) {
                    set(level, origin, endX, dy, -1, hullDark);
                    set(level, origin, endX, dy, 1, hullDark);
                }
                set(level, origin, endX, 3, 0, hullDark);
            }

            // Roof pantograph frame over Car 2
            set(level, origin, -5, 5, -1, strutY);
            set(level, origin, -5, 5, 0, strutZ);
            set(level, origin, -5, 5, 1, strutY);

            // Dual Side Airlock Exit Doors (Left -Z to Lava Caverns, Right +Z to Waterfall Watchtowers!)
            placeIronDoor(level, origin.offset(-5, 1, -2), Direction.SOUTH, false);
            placeIronDoor(level, origin.offset(-5, 1, 2), Direction.NORTH, false);
            // Manual interior buttons next to airlock doors
            set(level, origin, -4, 2, -1, Blocks.STONE_BUTTON.defaultBlockState()
                    .setValue(ButtonBlock.FACE, AttachFace.WALL)
                    .setValue(ButtonBlock.FACING, Direction.SOUTH));
            set(level, origin, -4, 2, 1, Blocks.STONE_BUTTON.defaultBlockState()
                    .setValue(ButtonBlock.FACE, AttachFace.WALL)
                    .setValue(ButtonBlock.FACING, Direction.NORTH));

            // Left wall (-Z) workstations: Crafting Table, Blast Furnace, Anvil, Tether Anchor, Lantern
            set(level, origin, -2, 1, -1, Blocks.CRAFTING_TABLE.defaultBlockState());
            set(level, origin, -3, 1, -1, Blocks.BLAST_FURNACE.defaultBlockState()
                    .setValue(BlastFurnaceBlock.FACING, Direction.SOUTH));
            set(level, origin, -4, 1, -1, Blocks.ANVIL.defaultBlockState());
            set(level, origin, OFFSET_TETHER.getX(), OFFSET_TETHER.getY(), OFFSET_TETHER.getZ(),
                    ModBlocks.TETHER_ANCHOR.get().defaultBlockState().setValue(TetherAnchorBlock.ACTIVE, false));
            set(level, origin, OFFSET_UPGRADE_STATION.getX(), OFFSET_UPGRADE_STATION.getY(), OFFSET_UPGRADE_STATION.getZ(),
                    ModBlocks.UPGRADE_STATION.get().defaultBlockState().setValue(UpgradeStationBlock.FACING, Direction.SOUTH));
            set(level, origin, OFFSET_GUN_WORKBENCH.getX(), OFFSET_GUN_WORKBENCH.getY(), OFFSET_GUN_WORKBENCH.getZ(),
                    ModBlocks.GUN_WORKBENCH.get().defaultBlockState().setValue(com.deadreckoning.gun.GunWorkbenchBlock.FACING, Direction.SOUTH));
            set(level, origin, -8, 2, -1, cabLamp);

            // Right wall (+Z) stylized armored supply lockers, cargo crate, brake repair node, and bed
            BlockPos fuelChestPos = origin.offset(-2, 1, 1);
            level.setBlock(fuelChestPos, ModBlocks.SUPPLY_LOCKER.get().defaultBlockState()
                    .setValue(SupplyLockerBlock.FACING, Direction.NORTH), SILENT_SET_FLAGS);
            stockFuelLocker(level, fuelChestPos);

            BlockPos gearChestPos = origin.offset(-3, 1, 1);
            level.setBlock(gearChestPos, ModBlocks.SUPPLY_LOCKER.get().defaultBlockState()
                    .setValue(SupplyLockerBlock.FACING, Direction.NORTH), SILENT_SET_FLAGS);
            stockGearLocker(level, gearChestPos);

            BlockPos barrelPos = origin.offset(-4, 1, 1);
            level.setBlock(barrelPos, ModBlocks.CARGO_CRATE.get().defaultBlockState()
                    .setValue(CargoCrateBlock.FACING, Direction.NORTH), SILENT_SET_FLAGS);
            stockTransferCrate(level, barrelPos);

            // Brakes Repair Node & cozy red crew bed
            set(level, origin, OFFSET_REPAIR_BRAKES.getX(), OFFSET_REPAIR_BRAKES.getY(), OFFSET_REPAIR_BRAKES.getZ(),
                    ModBlocks.REPAIR_NODE.get().defaultBlockState()
                            .setValue(RepairNodeBlock.FACING, Direction.NORTH)
                            .setValue(RepairNodeBlock.NODE_TYPE, RepairNodeType.BRAKES));
            set(level, origin, -7, 1, 1, Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.WEST)
                    .setValue(BedBlock.PART, BedPart.FOOT));
            set(level, origin, -8, 1, 1, Blocks.RED_BED.defaultBlockState()
                    .setValue(BedBlock.FACING, Direction.WEST)
                    .setValue(BedBlock.PART, BedPart.HEAD));

            // Warm golden interior hanging lanterns illuminating carriage windows from outside!
            set(level, origin, -3, 3, 0, hangLantern);
            set(level, origin, -7, 3, 0, hangLantern);

            // ═══════════════════════════════════════════════════════════════════
            // COUPLER GANGWAY 2 (dx = -10)
            // ═══════════════════════════════════════════════════════════════════
            for (int dz = -1; dz <= 1; dz++) {
                set(level, origin, -10, 0, dz, dz == 0 ? hazard : grate);
            }
            set(level, origin, -10, 1, -1, bars);
            set(level, origin, -10, 1, 1, bars);

            // ═══════════════════════════════════════════════════════════════════
            // CAR 3: REAR ARMORED CARGO & OBSERVATION FLATCAR (dx = -15 .. -11)
            // ═══════════════════════════════════════════════════════════════════
            for (int dx = -15; dx <= -11; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    boolean rim = (dx == -15 || Math.abs(dz) == 2);
                    set(level, origin, dx, 0, dz, rim ? hazard : grate);
                    // Leave clean central boarding openings at rear (dx=-15, dz=0) and sides (dx=-13, dz=±2)!
                    boolean boardingGap = (dx == -11 && dz == 0)
                            || (dx == -15 && dz == 0)
                            || (dx == -13 && Math.abs(dz) == 2);
                    if (rim && !boardingGap) {
                        set(level, origin, dx, 1, dz, (dx == -15 && Math.abs(dz) == 2) ? hullDark : bars);
                    }
                }
            }
            // Stylized heavy cargo crates (NO vanilla wooden barrels!) & red rear tail markers
            BlockPos rearCrate = origin.offset(-12, 1, -1);
            level.setBlock(rearCrate, ModBlocks.CARGO_CRATE.get().defaultBlockState()
                    .setValue(CargoCrateBlock.FACING, Direction.SOUTH), SILENT_SET_FLAGS);
            if (level.getBlockEntity(rearCrate) instanceof CargoCrateBlockEntity cbe) {
                // Lean emergency reserve only — explore canyon POIs for scrap, cores & upgrades!
                cbe.setItem(0, new ItemStack(ModItems.COAL_BRIQUETTE.get(), 4));
                cbe.setItem(1, new ItemStack(ModItems.SIGNAL_FLARE.get(), 4));
                cbe.setChanged();
            }
            set(level, origin, -12, 1, 1, ModBlocks.CARGO_CRATE.get().defaultBlockState()
                    .setValue(CargoCrateBlock.FACING, Direction.NORTH));
            set(level, origin, -15, 2, -2, tailRed);
            set(level, origin, -15, 2, 2, tailRed);

            // ═══════════════════════════════════════════════════════════════════
            // FREESTANDING STEEL BOARDING LADDERS (climb back aboard from viaduct!)
            // Mounted from dy=-1 (y=65, right beside deck y=64) up to floor dy=0 (y=66)
            // on BOTH sides of Car 2 airlocks, BOTH sides of Rear Flatcar, and Rear Gate!
            // ═══════════════════════════════════════════════════════════════════
            BlockState ladderNorth = ModBlocks.TRAIN_LADDER.get().defaultBlockState()
                    .setValue(TrainLadderBlock.FACING, Direction.NORTH);
            BlockState ladderSouth = ModBlocks.TRAIN_LADDER.get().defaultBlockState()
                    .setValue(TrainLadderBlock.FACING, Direction.SOUTH);
            BlockState ladderWest = ModBlocks.TRAIN_LADDER.get().defaultBlockState()
                    .setValue(TrainLadderBlock.FACING, Direction.WEST);

            // Mid-car airlock ladders (dx = -5, dz = ±3) — step straight through side doors!
            set(level, origin, -5, -1, -3, ladderNorth);
            set(level, origin, -5, 0, -3, ladderNorth);
            set(level, origin, -5, -1, 3, ladderSouth);
            set(level, origin, -5, 0, 3, ladderSouth);

            // Rear flatcar side boarding ladders (dx = -13, dz = ±3) — always open even if airlock doors are shut!
            set(level, origin, -13, -1, -3, ladderNorth);
            set(level, origin, -13, 0, -3, ladderNorth);
            set(level, origin, -13, -1, 3, ladderSouth);
            set(level, origin, -13, 0, 3, ladderSouth);

            // Rear central tail boarding ladder (dx = -16, dz = 0) — climb straight up the back deck!
            set(level, origin, -16, -1, 0, ladderWest);
            set(level, origin, -16, 0, 0, ladderWest);

            // Place forward dynamic headlight beam on viaduct
            updateHeadlightBeam(level, origin, true);
        } finally {
            movingTrain = false;
        }
    }

    /**
     * Losslessly translates the entire 3-car expedition train by {@code stepX} (±1 block along X),
     * preserving all BlockEntities, inventories, seated and standing passengers, sonar links,
     * active Diver oxygen tether, and restoring heavy railway track behind the train.
     */
    public static boolean moveTrain(ServerLevel level, GameStateSavedData state, int stepX) {
        if (stepX == 0 || !state.isTrainBuilt() || state.getTrainOrigin() == null) {
            return false;
        }
        BlockPos oldOrigin = state.getTrainOrigin();
        BlockPos newOrigin = oldOrigin.offset(stepX, 0, 0);

        // Verify destination front/rear chunks are loaded
        int checkEdgeX = stepX > 0 ? newOrigin.getX() + MAX_REL_X + 2 : newOrigin.getX() + MIN_REL_X - 2;
        if (!level.isLoaded(new BlockPos(checkEdgeX, newOrigin.getY(), newOrigin.getZ()))) {
            level.getChunk(checkEdgeX >> 4, newOrigin.getZ() >> 4);
        }

        // 1. Collect all riders & entities aboard the train BEFORE shifting blocks
        AABB trainBox = new AABB(
                oldOrigin.getX() + MIN_REL_X - 0.6D,
                oldOrigin.getY() - 0.2D,
                oldOrigin.getZ() + MIN_REL_Z - 0.4D,
                oldOrigin.getX() + MAX_REL_X + 1.6D,
                oldOrigin.getY() + MAX_REL_Y + 2.0D,
                oldOrigin.getZ() + MAX_REL_Z + 1.4D
        );
        List<Entity> aboard = level.getEntities((Entity) null, trainBox, e -> e.isAlive() && !e.isRemoved());

        movingTrain = true;
        try {
            clearHeadlightBeam(level, oldOrigin);

            // 2. Snapshot every block + BlockEntity NBT
            List<SavedBlock> snapshot = new ArrayList<>(640);
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int dx = MIN_REL_X; dx <= MAX_REL_X; dx++) {
                for (int dy = MIN_REL_Y; dy <= MAX_REL_Y; dy++) {
                    for (int dz = MIN_REL_Z; dz <= MAX_REL_Z; dz++) {
                        p.set(oldOrigin.getX() + dx, oldOrigin.getY() + dy, oldOrigin.getZ() + dz);
                        BlockState bs = level.getBlockState(p);
                        if (bs.isAir() && dy >= 0) {
                            continue;
                        }
                        CompoundTag nbt = null;
                        BlockEntity be = level.getBlockEntity(p);
                        if (be != null) {
                            nbt = be.saveWithoutMetadata();
                            Clearable.tryClear(be);
                        }
                        snapshot.add(new SavedBlock(dx, dy, dz, bs, nbt));
                    }
                }
            }

            // 3. Clear old bounds & restore rail on vacated dy = -1 cells
            BlockState air = Blocks.AIR.defaultBlockState();
            for (int dx = MIN_REL_X; dx <= MAX_REL_X; dx++) {
                for (int dy = MAX_REL_Y; dy >= MIN_REL_Y; dy--) {
                    for (int dz = MIN_REL_Z; dz <= MAX_REL_Z; dz++) {
                        p.set(oldOrigin.getX() + dx, oldOrigin.getY() + dy, oldOrigin.getZ() + dz);
                        if (dy == -1) {
                            restoreTrackBlock(level, p.getX(), p.getY(), p.getZ());
                        } else if (!level.getBlockState(p).isAir()) {
                            level.setBlock(p, air, SILENT_SET_FLAGS);
                        }
                    }
                }
            }

            // 4. Write shifted blocks + restore BlockEntities
            for (SavedBlock sb : snapshot) {
                p.set(newOrigin.getX() + sb.dx, newOrigin.getY() + sb.dy, newOrigin.getZ() + sb.dz);
                level.setBlock(p, sb.state, SILENT_SET_FLAGS);
                if (sb.nbt != null) {
                    BlockEntity be = level.getBlockEntity(p);
                    if (be != null) {
                        be.load(sb.nbt);
                        be.setChanged();
                        level.sendBlockUpdated(p, sb.state, sb.state, Block.UPDATE_CLIENTS);
                    }
                }
            }

            // Ensure leading vacated rail under new bounds is continuous before bogies sit over it
            if (stepX > 0) {
                for (int dz = -1; dz <= 1; dz++) {
                    restoreTrackBlock(level, oldOrigin.getX() + MIN_REL_X, oldOrigin.getY() - 1, oldOrigin.getZ() + dz);
                }
            } else {
                for (int dz = -1; dz <= 1; dz++) {
                    restoreTrackBlock(level, oldOrigin.getX() + MAX_REL_X, oldOrigin.getY() - 1, oldOrigin.getZ() + dz);
                }
            }

            // 5. Re-apply dynamic headlight beam
            updateHeadlightBeam(level, newOrigin, state.isHeadlightsOn());

            // 6. Shift every entity aboard — keeping seated Dispatcher mounted seamlessly!
            int movedSeatId = -1;
            double movedSeatX = 0.0D, movedSeatY = 0.0D, movedSeatZ = 0.0D;
            for (Entity entity : aboard) {
                if (entity.isPassenger() && entity.getVehicle() instanceof SeatEntity) {
                    continue; // Moved together with its SeatEntity right below
                }
                double nx = entity.getX() + stepX;
                double ny = entity.getY();
                double nz = entity.getZ();
                if (entity instanceof SeatEntity seat) {
                    seat.snapSeatAndPassengers(nx, ny, nz);
                    movedSeatId = seat.getId();
                    movedSeatX = nx;
                    movedSeatY = ny;
                    movedSeatZ = nz;
                    level.getChunkSource().broadcastAndSend(seat, new ClientboundTeleportEntityPacket(seat));
                    for (Entity passenger : seat.getPassengers()) {
                        if (passenger instanceof ServerPlayer sp) {
                            sp.resetFallDistance();
                        }
                    }
                } else if (entity instanceof ServerPlayer sp) {
                    // Keep yaw/pitch strictly relative (0.0F delta) so mouse look NEVER snaps while standing!
                    sp.connection.teleport(nx, ny, nz, 0.0F, 0.0F,
                            EnumSet.of(RelativeMovement.X_ROT, RelativeMovement.Y_ROT));
                    sp.resetFallDistance();
                } else {
                    entity.setPos(nx, ny, nz);
                }
            }
            if (movedSeatId >= 0) {
                SyncTrainStepPacket stepPkt = new SyncTrainStepPacket(stepX, movedSeatId, movedSeatX, movedSeatY, movedSeatZ);
                for (ServerPlayer sp : level.players()) {
                    if (sp.distanceToSqr(movedSeatX, movedSeatY, movedSeatZ) <= 96.0D * 96.0D) {
                        ModNetwork.sendToPlayer(sp, stepPkt);
                    }
                }
            }

            // 7. Update saved origin, travel distance, sonar link, tether anchor & safe respawn points
            state.setTrainOrigin(newOrigin);
            state.updateDistanceFromOriginX(newOrigin.getX());
            state.setLastMoveGameTime(level.getGameTime());

            BlockPos oldSonar = oldOrigin.offset(OFFSET_SONAR);
            BlockPos newSonar = newOrigin.offset(OFFSET_SONAR);
            BlockPos oldAnchor = oldOrigin.offset(OFFSET_TETHER);
            BlockPos newAnchor = newOrigin.offset(OFFSET_TETHER);
            BlockPos newDispSpawn = newOrigin.offset(OFFSET_DISPATCHER_SPAWN);
            BlockPos newDiverSpawn = newOrigin.offset(OFFSET_DIVER_SPAWN);

            for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
                IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
                if (data == null) {
                    continue;
                }
                boolean changed = false;
                if (oldSonar.equals(data.getLinkedSonarPos())) {
                    data.setLinkedSonarPos(newSonar);
                    changed = true;
                }
                if (data.isTethered() && oldAnchor.equals(data.getTetherPos())
                        && level.dimension().equals(data.getTetherDimension())) {
                    data.attachTether(newAnchor, level.dimension());
                    changed = true;
                }
                if (data.getRole() == PlayerRole.DISPATCHER && level.dimension().equals(player.level().dimension())) {
                    player.setRespawnPosition(level.dimension(), newDispSpawn, -90.0F, true, false);
                } else if (data.getRole() == PlayerRole.DIVER && level.dimension().equals(player.level().dimension())) {
                    player.setRespawnPosition(level.dimension(), newDiverSpawn, -90.0F, true, false);
                }
                if (changed) {
                    PlayerRoleCapability.sync(player);
                }
            }

            return true;
        } finally {
            movingTrain = false;
        }
    }

    public static void applyHeadlights(ServerLevel level, BlockPos origin, boolean on) {
        BlockPos[] lamps = {
                origin.offset(9, 1, -1),
                origin.offset(9, 1, 0),
                origin.offset(9, 1, 1),
                origin.offset(7, 4, 0)
        };
        for (BlockPos lp : lamps) {
            BlockState s = level.getBlockState(lp);
            if (s.is(ModBlocks.TRAIN_HEADLIGHT.get())) {
                level.setBlock(lp, s.setValue(ToggleLampBlock.LIT, on), Block.UPDATE_ALL);
            }
        }
        // Don't drop phantom world LightBlocks inside VS2's shipyard!
        if (!com.deadreckoning.compat.ValkyrienCompat.isShipBlock(level, origin)) {
            updateHeadlightBeam(level, origin, on);
        }
    }

    public static void applyCabLights(ServerLevel level, BlockPos origin, boolean on) {
        BlockPos[] lamps = {
                origin.offset(6, 2, -1),
                origin.offset(-8, 2, -1)
        };
        for (BlockPos lp : lamps) {
            BlockState s = level.getBlockState(lp);
            if (s.is(ModBlocks.CAB_LAMP.get())) {
                level.setBlock(lp, s.setValue(ToggleLampBlock.LIT, on), Block.UPDATE_ALL);
            }
        }
    }

    public static void applyAirlockDoors(ServerLevel level, BlockPos origin, boolean open) {
        setDoorOpen(level, origin.offset(-5, 1, -2), open);
        setDoorOpen(level, origin.offset(-5, 1, 2), open);
    }

    private static void setDoorOpen(ServerLevel level, BlockPos lowerPos, boolean open) {
        BlockState low = level.getBlockState(lowerPos);
        if (low.getBlock() instanceof DoorBlock) {
            level.setBlock(lowerPos, low.setValue(DoorBlock.OPEN, open), Block.UPDATE_ALL);
        }
        BlockPos upperPos = lowerPos.above();
        BlockState up = level.getBlockState(upperPos);
        if (up.getBlock() instanceof DoorBlock) {
            level.setBlock(upperPos, up.setValue(DoorBlock.OPEN, open), Block.UPDATE_ALL);
        }
    }

    private static void clearHeadlightBeam(ServerLevel level, BlockPos origin) {
        for (int ox : BEAM_OFFSETS_X) {
            BlockPos bp = origin.offset(ox, 1, 0);
            if (level.isLoaded(bp) && level.getBlockState(bp).is(Blocks.LIGHT)) {
                level.setBlock(bp, Blocks.AIR.defaultBlockState(), SILENT_SET_FLAGS);
            }
        }
    }

    public static void updateHeadlightBeam(ServerLevel level, BlockPos origin, boolean on) {
        clearHeadlightBeam(level, origin);
        if (!on) {
            return;
        }
        int[] levels = {15, 13, 10};
        for (int i = 0; i < BEAM_OFFSETS_X.length; i++) {
            BlockPos bp = origin.offset(BEAM_OFFSETS_X[i], 1, 0);
            if (level.isLoaded(bp) && level.getBlockState(bp).isAir()) {
                level.setBlock(bp, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, levels[i]), SILENT_SET_FLAGS);
            }
        }
    }

    public static void restoreTrackBlock(ServerLevel level, int wx, int wy, int wz) {
        if (wy != AbyssCanyonChunkGenerator.TRACK_Y) {
            return;
        }
        BlockPos p = new BlockPos(wx, wy, wz);
        if (Math.abs(wz) == 1) {
            level.setBlock(p, ModBlocks.VIADUCT_RAIL.get().defaultBlockState()
                    .setValue(ViaductRailBlock.FACING, Direction.EAST), SILENT_SET_FLAGS);
        } else if (wz == 0 && (wx & 1) == 0) {
            level.setBlock(p, Blocks.DARK_OAK_SLAB.defaultBlockState()
                    .setValue(SlabBlock.TYPE, SlabType.BOTTOM), SILENT_SET_FLAGS);
        } else {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), SILENT_SET_FLAGS);
        }
    }

    private static void placeIronDoor(ServerLevel level, BlockPos lowerPos, Direction facing, boolean open) {
        BlockState lower = Blocks.IRON_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.OPEN, open)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState upper = lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        level.setBlock(lowerPos, lower, SILENT_SET_FLAGS);
        level.setBlock(lowerPos.above(), upper, SILENT_SET_FLAGS);
    }

    private static void set(ServerLevel level, BlockPos origin, int dx, int dy, int dz, BlockState state) {
        level.setBlock(origin.offset(dx, dy, dz), state, SILENT_SET_FLAGS);
    }

    private static void stockFuelLocker(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SupplyLockerBlockEntity c) {
            // Rebalanced v2.3: just enough fuel reserve to reach the first canyon sectors — NO free upgrade hoard!
            com.deadreckoning.world.ExpeditionDifficulty diff = GameStateSavedData.get(level).getDifficulty();
            int coal = switch (diff) {
                case EASY -> 16;
                case NORMAL -> 10;
                case HARD -> 6;
            };
            c.setItem(0, new ItemStack(ModItems.COAL_BRIQUETTE.get(), coal));
            if (diff == com.deadreckoning.world.ExpeditionDifficulty.EASY) {
                c.setItem(1, new ItemStack(ModItems.REFINED_FUEL_CELL.get(), 1));
            }
            c.setItem(2, new ItemStack(ModItems.ABYSS_SCRAP.get(), diff == com.deadreckoning.world.ExpeditionDifficulty.HARD ? 0 : 2));
            c.setChanged();
        }
    }

    private static void stockGearLocker(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SupplyLockerBlockEntity c) {
            com.deadreckoning.world.ExpeditionDifficulty diff = GameStateSavedData.get(level).getDifficulty();
            int meds = diff == com.deadreckoning.world.ExpeditionDifficulty.EASY ? 2 : 1;
            int oxy = diff == com.deadreckoning.world.ExpeditionDifficulty.EASY ? 2 : 1;
            int rations = switch (diff) {
                case EASY -> 6;
                case NORMAL -> 4;
                case HARD -> 2;
            };
            c.setItem(0, new ItemStack(ModItems.MED_INJECTOR.get(), meds));
            c.setItem(1, new ItemStack(ModItems.OXYGEN_CANISTER.get(), oxy));
            c.setItem(2, new ItemStack(ModItems.RATION_PACK.get(), rations));
            c.setItem(3, new ItemStack(ModItems.SIGNAL_FLARE.get(), 4));
            c.setItem(4, new ItemStack(ModItems.CAB_LAMP_ITEM.get(), 4));
            c.setItem(5, new ItemStack(ModItems.TRAIN_LADDER_ITEM.get(), 4));
            c.setChanged();
        }
    }

    private static void stockTransferCrate(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CargoCrateBlockEntity b) {
            b.setItem(0, new ItemStack(ModItems.LORE_CASSETTE_1.get(), 1));
            b.setItem(1, new ItemStack(ModItems.RATION_PACK.get(), 2));
            b.setChanged();
        }
    }

    private record SavedBlock(int dx, int dy, int dz, BlockState state, @Nullable CompoundTag nbt) {
    }
}
