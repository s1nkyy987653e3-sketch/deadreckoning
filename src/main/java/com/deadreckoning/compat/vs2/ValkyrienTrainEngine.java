package com.deadreckoning.compat.vs2;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.train.TrainBuilder;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.PhysLevel;
import org.valkyrienskies.mod.common.VSGameUtilsKt;
import org.valkyrienskies.mod.common.ValkyrienSkiesMod;
import org.valkyrienskies.mod.common.assembly.ShipAssembler;
import org.valkyrienskies.mod.common.entity.ShipMountingEntity;
import org.valkyrienskies.mod.common.util.SplittingDisablerAttachment;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Native <b>Valkyrien Skies 2 (2.4.x)</b> rail-locked physics train backend for Armored Train DR-1047.
 * <p>
 * Only classloaded when {@code valkyrienskies} is present in {@code mods/}.
 * Uses VS2's {@link ShipAssembler}, live {@code positionInShip} + {@code momentOfInertia} 60Hz
 * {@code physTickEvent} PD rail lock ({@code applyWorldForceToBodyPos} at exact center of mass,
 * zero pitch/roll/yaw, zero gravity sag, zero derailment), physics-thread {@code setStatic} wake/sleep,
 * and native {@link ShipMountingEntity} driver seating.
 */
public final class ValkyrienTrainEngine {
    // Tiny vertical lift above y=66.0 so hull floor never scrapes any rail decoration or viaduct lip
    private static final double RAIL_CLEARANCE_Y = 0.04D;

    private static final AtomicBoolean PHYS_LISTENER_REGISTERED = new AtomicBoolean(false);
    private static final AtomicBoolean LOGGED_FIRST_DRIVE = new AtomicBoolean(false);
    private static final Map<Long, RailTarget> ACTIVE_TARGETS = new ConcurrentHashMap<>();

    private static final class RailTarget {
        volatile double targetOriginX;
        volatile double targetOriginY;
        volatile double targetOriginZ;
        volatile double shipOriginX;
        volatile double shipOriginY;
        volatile double shipOriginZ;
        volatile double targetVelX;
        volatile boolean moving;

        RailTarget(double ox, double oy, double oz, double sx, double sy, double sz, double vx, boolean moving) {
            this.targetOriginX = ox;
            this.targetOriginY = oy;
            this.targetOriginZ = oz;
            this.shipOriginX = sx;
            this.shipOriginY = sy;
            this.shipOriginZ = sz;
            this.targetVelX = vx;
            this.moving = moving;
        }
    }

    private ValkyrienTrainEngine() {
    }

    private static void ensurePhysListener() {
        if (PHYS_LISTENER_REGISTERED.compareAndSet(false, true)) {
            ValkyrienSkiesMod.getVsCore().getPhysTickEvent().on(event -> {
                PhysLevel world = event.getWorld();
                if (ACTIVE_TARGETS.isEmpty()) return;

                double gravity = 10.0D;
                try {
                    double g = world.getAerodynamicUtils()
                            .getAtmosphereForDimension(world.getDimension())
                            .getThird();
                    if (Double.isFinite(g) && g >= 0.0D && g <= 40.0D) {
                        gravity = g;
                    }
                } catch (Throwable ignored) {
                }

                for (Map.Entry<Long, RailTarget> entry : ACTIVE_TARGETS.entrySet()) {
                    RailTarget rt = entry.getValue();
                    PhysShip ship = world.getShipById(entry.getKey());
                    if (ship == null) continue;

                    if (!rt.moving) {
                        if (!ship.isStatic()) {
                            ship.setStatic(true);
                        }
                        continue;
                    }

                    // Wake the Jolt/Krunch rigid body directly on the physics thread!
                    if (ship.isStatic()) {
                        ship.setStatic(false);
                    }
                    applyRailLockForces(ship, rt, gravity);
                }
            });
            DeadReckoningMod.LOGGER.info("Registered 60Hz Valkyrien Skies 2 rail-lock physics controller.");
        }
    }

    private static void applyRailLockForces(PhysShip ship, RailTarget rt, double gravity) {
        double mass = ship.getMass();
        if (!Double.isFinite(mass) || mass <= 1.0D) return;

        Vector3dc posWorld = ship.getTransform().getPositionInWorld();
        Vector3dc comInShip = ship.getTransform().getPositionInShip();
        Vector3dc vel = ship.getVelocity();
        if (!Double.isFinite(posWorld.x()) || !Double.isFinite(comInShip.x()) || !Double.isFinite(vel.x())) {
            return;
        }

        // Compute exact target world CoM from LIVE positionInShip so even block edits or delayed inertia never drift!
        double targetComX = rt.targetOriginX + (comInShip.x() - rt.shipOriginX);
        double targetComY = rt.targetOriginY + RAIL_CLEARANCE_Y + (comInShip.y() - rt.shipOriginY);
        double targetComZ = rt.targetOriginZ + (comInShip.z() - rt.shipOriginZ);

        // Critically-damped PD rail-lock accelerations (stable at dt = 1/60s, clamped finite!)
        double ax = (targetComX - posWorld.x()) * 56.0D + (rt.targetVelX - vel.x()) * 18.0D;
        double ay = gravity + (targetComY - posWorld.y()) * 120.0D - vel.y() * 22.0D;
        double az = (targetComZ - posWorld.z()) * 120.0D - vel.z() * 22.0D;

        ax = Mth.clamp(ax, -65.0D, 65.0D);
        ay = Mth.clamp(ay, -60.0D, 85.0D);
        az = Mth.clamp(az, -65.0D, 65.0D);

        // Apply directly at body-space (0, 0, 0) = exact center of mass (zero spurious torque!)
        ship.applyWorldForceToBodyPos(
                new Vector3d(ax * mass, ay * mass, az * mass),
                new Vector3d(0.0D, 0.0D, 0.0D)
        );

        // Lock rotation strictly to world identity quaternion (0, 0, 0, 1) using live moment of inertia tensor
        Quaterniondc q = ship.getTransform().getShipToWorldRotation();
        double sign = q.w() < 0.0D ? -1.0D : 1.0D;
        double ex = -2.0D * q.x() * sign;
        double ey = -2.0D * q.y() * sign;
        double ez = -2.0D * q.z() * sign;

        Vector3dc omega = ship.getAngularVelocity();
        Vector3d alphaWorld = new Vector3d(
                Mth.clamp(ex * 72.0D - omega.x() * 16.0D, -40.0D, 40.0D),
                Mth.clamp(ey * 72.0D - omega.y() * 16.0D, -40.0D, 40.0D),
                Mth.clamp(ez * 72.0D - omega.z() * 16.0D, -40.0D, 40.0D)
        );

        // Transform angular acceleration -> ship frame -> multiply real inertia tensor -> world torque
        Vector3d alphaBody = q.transformInverse(alphaWorld, new Vector3d());
        Vector3d torqueBody = ship.getMomentOfInertia().transform(alphaBody, new Vector3d());
        Vector3d torqueWorld = q.transform(torqueBody, new Vector3d());
        if (Double.isFinite(torqueWorld.x()) && Double.isFinite(torqueWorld.y()) && Double.isFinite(torqueWorld.z())) {
            ship.applyWorldTorque(torqueWorld);
        }

        if (LOGGED_FIRST_DRIVE.compareAndSet(false, true)) {
            DeadReckoningMod.LOGGER.info("VS2 DR-1047 active drive tick: mass={} gravity={} posX={} targetX={} velX={} targetVelX={}",
                    String.format("%.1f", mass), String.format("%.2f", gravity),
                    String.format("%.2f", posWorld.x()), String.format("%.2f", targetComX),
                    String.format("%.2f", vel.x()), String.format("%.2f", rt.targetVelX));
        }
    }

    /**
     * Assembles all non-air blocks of train DR-1047 (including protruding boarding ladders at dy=-1, dz=±3!)
     * into a single persistent Valkyrien Skies 2 {@link ServerShip} locked to the viaduct rails.
     */
    public static boolean assembleTrainShip(ServerLevel level, BlockPos origin, GameStateSavedData state) {
        ensurePhysListener();
        deleteTrainShip(level, state);
        LOGGED_FIRST_DRIVE.set(false);

        // Clear world headlight LightBlocks before assembling
        TrainBuilder.updateHeadlightBeam(level, origin, false);

        // Replace static world bogie anvils/axles at dy=-1 with clean continuous rails so nothing snags beneath y=66!
        TrainBuilder.setMovingFlag(true);
        try {
            for (int dx = TrainBuilder.MIN_REL_X; dx <= TrainBuilder.MAX_REL_X; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    TrainBuilder.restoreTrackBlock(level, origin.getX() + dx, origin.getY() - 1, origin.getZ() + dz);
                }
            }
        } finally {
            TrainBuilder.setMovingFlag(false);
        }

        Set<BlockPos> blocks = new HashSet<>();
        for (int dx = TrainBuilder.MIN_REL_X - 1; dx <= TrainBuilder.MAX_REL_X; dx++) {
            for (int dy = -1; dy <= TrainBuilder.MAX_REL_Y; dy++) {
                for (int dz = TrainBuilder.MIN_REL_Z - 1; dz <= TrainBuilder.MAX_REL_Z + 1; dz++) {
                    BlockPos bp = origin.offset(dx, dy, dz);
                    BlockState bs = level.getBlockState(bp);
                    if (bs.isAir() || bs.getBlock() instanceof LightBlock) continue;
                    // On dy == -1 only include our zero-collision hanging boarding ladders (leave rails on bridge!)
                    if (dy == -1 && !(bs.getBlock() instanceof com.deadreckoning.train.TrainLadderBlock)) {
                        continue;
                    }
                    // On dz == ±3 or dx == MIN_REL_X - 1 only include exterior boarding ladders
                    if ((Math.abs(dz) > TrainBuilder.MAX_REL_Z || dx < TrainBuilder.MIN_REL_X)
                            && !(bs.getBlock() instanceof com.deadreckoning.train.TrainLadderBlock)) {
                        continue;
                    }
                    blocks.add(bp);
                }
            }
        }
        if (blocks.isEmpty()) return false;

        TrainBuilder.setMovingFlag(true);
        try {
            ShipAssembler.AssembleContext ctx = ShipAssembler.assembleToShipFull(level, blocks, 1.0D);
            ServerShip ship = ctx.getShip();
            ship.setSlug("dr_1047");
            ship.setStatic(true); // Start stably parked on the rails until driver pushes throttle!

            if (ship instanceof LoadedServerShip loaded) {
                loaded.setAttachment(SplittingDisablerAttachment.class, new SplittingDisablerAttachment(false));
            }

            Vector3dc fromC = ctx.getFromCenter();
            Vector3dc toC = ctx.getToCenter();
            int shipOriginX = (int) Math.round(toC.x() - (fromC.x() - origin.getX()));
            int shipOriginY = (int) Math.round(toC.y() - (fromC.y() - origin.getY()));
            int shipOriginZ = (int) Math.round(toC.z() - (fromC.z() - origin.getZ()));
            BlockPos shipOrigin = new BlockPos(shipOriginX, shipOriginY, shipOriginZ);

            // Store initial CoM offset for fallback diagnostics; runtime uses live positionInShip!
            Vector3dc worldPos = ship.getTransform().getPositionInWorld();
            double offX = worldPos.x() - origin.getX();
            double offY = worldPos.y() - origin.getY();
            double offZ = worldPos.z() - origin.getZ();

            state.setVsShip(ship.getId(), shipOrigin, offX, offY, offZ);
            state.setExactTrainX(origin.getX());
            ACTIVE_TARGETS.put(ship.getId(), new RailTarget(
                    origin.getX(), origin.getY(), origin.getZ(),
                    shipOriginX, shipOriginY, shipOriginZ,
                    0.0D, false
            ));

            DeadReckoningMod.LOGGER.info("Assembled DR-1047 as VS2 ServerShip id={} blocks={} shipOrigin={} worldPos=({},{},{})",
                    ship.getId(), blocks.size(), shipOrigin,
                    String.format("%.2f", worldPos.x()), String.format("%.2f", worldPos.y()), String.format("%.2f", worldPos.z()));
            return true;
        } finally {
            TrainBuilder.setMovingFlag(false);
        }
    }

    /**
     * Advances the rail-locked VS2 ship smoothly every server tick.
     * Returns {@code true} if handled by VS2, or {@code false} if the ship could not be located.
     */
    public static boolean tickTrainShip(ServerLevel level, GameStateSavedData state, float velocityBps, double deltaX) {
        ensurePhysListener();
        long shipId = state.getVsShipId();
        BlockPos shipOrigin = state.getVsShipOrigin();
        if (shipId < 0L || shipOrigin == null || state.getTrainOrigin() == null) return false;

        ServerShip ship = VSGameUtilsKt.getShipObjectWorld(level).getAllShips().getById(shipId);
        if (ship == null) {
            ACTIVE_TARGETS.remove(shipId);
            return false;
        }

        // Re-apply anti-split protection & clear any legacy static anvil wheels left on rails after save/reload
        if (!ACTIVE_TARGETS.containsKey(shipId)) {
            if (ship instanceof LoadedServerShip loaded) {
                loaded.setAttachment(SplittingDisablerAttachment.class, new SplittingDisablerAttachment(false));
            }
            clearLeftoverTrackWheels(level, state.getTrainOrigin());
        }

        double newExactX = state.getExactTrainX() + deltaX;
        int y = state.getTrainOrigin().getY();
        int z = state.getTrainOrigin().getZ();
        state.setExactTrainX(newExactX);

        int rounded = (int) Math.round(newExactX);
        if (rounded != state.getTrainOrigin().getX()) {
            state.setTrainOrigin(new BlockPos(rounded, y, z));
            state.updateDistanceFromOriginX(rounded);
        }

        boolean wantsMove = Math.abs(velocityBps) >= 0.015F || Math.abs(deltaX) >= 0.0005D;

        RailTarget rt = ACTIVE_TARGETS.computeIfAbsent(shipId, id -> new RailTarget(
                newExactX, y, z,
                shipOrigin.getX(), shipOrigin.getY(), shipOrigin.getZ(),
                velocityBps, wantsMove
        ));
        rt.shipOriginX = shipOrigin.getX();
        rt.shipOriginY = shipOrigin.getY();
        rt.shipOriginZ = shipOrigin.getZ();
        rt.targetOriginX = newExactX;
        rt.targetOriginY = y;
        rt.targetOriginZ = z;
        rt.targetVelX = wantsMove ? velocityBps : 0.0D;

        Vector3dc curWorld = ship.getTransform().getPositionInWorld();
        Vector3dc comInShip = ship.getTransform().getPositionInShip();
        double actualOriginX = curWorld.x() - (comInShip.x() - shipOrigin.getX());
        double distErr = Math.abs(actualOriginX - newExactX);

        if (wantsMove || distErr > 0.06D) {
            rt.moving = true;
            if (ship.isStatic()) {
                ship.setStatic(false);
            }
            // Keep logical exactTrainX loosely leashed to physical hull if it ever hits an unexpected block
            if (distErr > 6.5D) {
                state.setExactTrainX(actualOriginX);
                rt.targetOriginX = actualOriginX;
            }
            state.setStopHoldTicks(0);
        } else {
            int hold = state.getStopHoldTicks() + 1;
            state.setStopHoldTicks(hold);
            if (hold >= 12) {
                rt.moving = false;
                if (!ship.isStatic()) {
                    ship.setStatic(true);
                }
            }
        }
        return true;
    }

    private static void clearLeftoverTrackWheels(ServerLevel level, BlockPos origin) {
        TrainBuilder.setMovingFlag(true);
        try {
            for (int dx = TrainBuilder.MIN_REL_X; dx <= TrainBuilder.MAX_REL_X; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos p = origin.offset(dx, -1, dz);
                    if (!level.isLoaded(p)) continue;
                    BlockState bs = level.getBlockState(p);
                    if (bs.is(net.minecraft.world.level.block.Blocks.ANVIL)
                            || bs.is(net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE)) {
                        TrainBuilder.restoreTrackBlock(level, p.getX(), p.getY(), p.getZ());
                    }
                }
            }
        } finally {
            TrainBuilder.setMovingFlag(false);
        }
    }

    public static void deleteTrainShip(ServerLevel level, GameStateSavedData state) {
        long shipId = state.getVsShipId();
        if (shipId < 0L) return;
        ACTIVE_TARGETS.remove(shipId);
        ServerShip ship = VSGameUtilsKt.getShipObjectWorld(level).getAllShips().getById(shipId);
        if (ship != null) {
            TrainBuilder.setMovingFlag(true);
            try {
                ShipAssembler.INSTANCE.deleteShip(level, ship, true, false);
            } finally {
                TrainBuilder.setMovingFlag(false);
            }
        }
    }

    public static boolean tryMountShipSeat(Level level, BlockPos seatPos, Player player, Direction facing) {
        if (!VSGameUtilsKt.isBlockInShipyard(level, seatPos)) {
            return false;
        }
        if (level.isClientSide) return true;
        ShipMountingEntity mount = ValkyrienSkiesMod.SHIP_MOUNTING_ENTITY_TYPE.create(level);
        if (mount == null) return false;
        mount.moveTo(seatPos.getX() + 0.5D, seatPos.getY() + 0.15D, seatPos.getZ() + 0.5D);
        Vec3 lookTarget = mount.position().add(facing.getStepX(), 0.0D, facing.getStepZ());
        mount.lookAt(EntityAnchorArgument.Anchor.EYES, lookTarget);
        mount.setController(false);
        level.addFreshEntity(mount);
        player.startRiding(mount, true);
        return true;
    }

    public static boolean isShipBlock(Level level, BlockPos pos) {
        return VSGameUtilsKt.isBlockInShipyard(level, pos);
    }

    public static Vec3 toShipHitPos(Level level, BlockPos shipyardBlockPos, Vec3 hitPos) {
        if (!VSGameUtilsKt.isBlockInShipyard(level, shipyardBlockPos)) {
            return hitPos;
        }
        // If hitPos is already in ship space right next to shipyardBlockPos, leave untouched!
        double dx = hitPos.x - (shipyardBlockPos.getX() + 0.5D);
        double dy = hitPos.y - (shipyardBlockPos.getY() + 0.5D);
        double dz = hitPos.z - (shipyardBlockPos.getZ() + 0.5D);
        if (dx * dx + dy * dy + dz * dz <= 16.0D) {
            return hitPos;
        }
        Ship ship = VSGameUtilsKt.getShipManagingPos(level, shipyardBlockPos);
        if (ship == null) {
            return hitPos;
        }
        Vector3d v = new Vector3d(hitPos.x, hitPos.y, hitPos.z);
        if (level.isClientSide && ship instanceof ClientShip clientShip) {
            clientShip.getRenderTransform().getWorldToShip().transformPosition(v);
        } else {
            ship.getWorldToShip().transformPosition(v);
        }
        return new Vec3(v.x, v.y, v.z);
    }

    public static Vec3 toWorldPos(Level level, Vec3 pos) {
        if (!VSGameUtilsKt.isBlockInShipyard(level, pos.x, pos.y, pos.z)) {
            return pos;
        }
        Ship ship = VSGameUtilsKt.getShipManagingPos(level, pos.x, pos.y, pos.z);
        if (ship == null) {
            return pos;
        }
        Vector3d v = new Vector3d(pos.x, pos.y, pos.z);
        if (level.isClientSide && ship instanceof ClientShip clientShip) {
            clientShip.getRenderTransform().getShipToWorld().transformPosition(v);
        } else {
            ship.getShipToWorld().transformPosition(v);
        }
        return new Vec3(v.x, v.y, v.z);
    }

    public static boolean isMountedOnShip(Entity entity) {
        return entity.getVehicle() instanceof ShipMountingEntity;
    }
}
