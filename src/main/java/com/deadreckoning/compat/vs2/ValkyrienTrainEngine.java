package com.deadreckoning.compat.vs2;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.train.TrainBuilder;
import com.deadreckoning.world.GameStateSavedData;
import kotlin.Unit;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.LoadedServerShip;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;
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
 * Uses VS2's {@link ShipAssembler}, 60Hz {@code physTickEvent} critically-damped rail lock
 * (zero pitch/roll/yaw, zero gravity sag, exact viaduct alignment, zero derailment),
 * automatic static sleep while parked, and native {@link ShipMountingEntity} driver seating.
 */
public final class ValkyrienTrainEngine {
    private static final AtomicBoolean PHYS_LISTENER_REGISTERED = new AtomicBoolean(false);
    private static final Map<Long, RailTarget> ACTIVE_TARGETS = new ConcurrentHashMap<>();

    private static final class RailTarget {
        volatile double targetComX;
        volatile double targetComY;
        volatile double targetComZ;
        volatile double targetVelX;
        volatile boolean moving;

        RailTarget(double x, double y, double z, double vx, boolean moving) {
            this.targetComX = x;
            this.targetComY = y;
            this.targetComZ = z;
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
                if (ACTIVE_TARGETS.isEmpty()) return Unit.INSTANCE;

                double gravity = 10.0D;
                try {
                    gravity = world.getAerodynamicUtils()
                            .getAtmosphereForDimension(world.getDimension())
                            .getThird();
                } catch (Throwable ignored) {
                }

                for (Map.Entry<Long, RailTarget> entry : ACTIVE_TARGETS.entrySet()) {
                    RailTarget rt = entry.getValue();
                    if (!rt.moving) continue;
                    PhysShip ship = world.getShipById(entry.getKey());
                    if (ship == null) continue;
                    applyRailLockForces(ship, rt, gravity);
                }
                return Unit.INSTANCE;
            });
            DeadReckoningMod.LOGGER.info("Registered 60Hz Valkyrien Skies 2 rail-lock physics controller.");
        }
    }

    private static void applyRailLockForces(PhysShip ship, RailTarget rt, double gravity) {
        double mass = ship.getMass();
        if (!Double.isFinite(mass) || mass <= 1.0D) return;

        Vector3dc pos = ship.getTransform().getPositionInWorld();
        Vector3dc vel = ship.getVelocity();
        if (!Double.isFinite(pos.x()) || !Double.isFinite(vel.x())) return;

        // Critically-damped PD rail-lock accelerations (stable at dt = 1/60s, clamped finite!)
        double ax = (rt.targetComX - pos.x()) * 48.0D + (rt.targetVelX - vel.x()) * 16.0D;
        double ay = gravity + (rt.targetComY - pos.y()) * 110.0D - vel.y() * 21.0D;
        double az = (rt.targetComZ - pos.z()) * 110.0D - vel.z() * 21.0D;

        ax = Mth.clamp(ax, -55.0D, 55.0D);
        ay = Mth.clamp(ay, -55.0D, 75.0D);
        az = Mth.clamp(az, -55.0D, 55.0D);

        ship.applyWorldForce(new Vector3d(ax * mass, ay * mass, az * mass));

        // Lock rotation strictly to world identity quaternion (0, 0, 0, 1) — never pitches, rolls, or yaws!
        Quaterniondc q = ship.getTransform().getShipToWorldRotation();
        double sign = q.w() < 0.0D ? -1.0D : 1.0D;
        double ex = -2.0D * q.x() * sign;
        double ey = -2.0D * q.y() * sign;
        double ez = -2.0D * q.z() * sign;

        Vector3dc omega = ship.getAngularVelocity();
        double alphaX = Mth.clamp(ex * 60.0D - omega.x() * 15.0D, -40.0D, 40.0D);
        double alphaY = Mth.clamp(ey * 60.0D - omega.y() * 15.0D, -40.0D, 40.0D);
        double alphaZ = Mth.clamp(ez * 60.0D - omega.z() * 15.0D, -40.0D, 40.0D);

        // Approximate inertia tensor for 26x6x5 armored locomotive hull
        ship.applyWorldTorque(new Vector3d(
                alphaX * mass * 5.2D,
                alphaY * mass * 52.0D,
                alphaZ * mass * 54.0D
        ));
    }

    /**
     * Assembles all non-air blocks of train DR-1047 (including protruding boarding ladders at dy=-1, dz=±3!)
     * into a single persistent Valkyrien Skies 2 {@link ServerShip} locked to the viaduct rails.
     */
    public static boolean assembleTrainShip(ServerLevel level, BlockPos origin, GameStateSavedData state) {
        ensurePhysListener();
        deleteTrainShip(level, state);

        // Clear world headlight LightBlocks before assembling
        TrainBuilder.updateHeadlightBeam(level, origin, false);

        Set<BlockPos> blocks = new HashSet<>();
        for (int dx = TrainBuilder.MIN_REL_X - 1; dx <= TrainBuilder.MAX_REL_X; dx++) {
            for (int dy = -1; dy <= TrainBuilder.MAX_REL_Y; dy++) {
                for (int dz = TrainBuilder.MIN_REL_Z - 1; dz <= TrainBuilder.MAX_REL_Z + 1; dz++) {
                    BlockPos bp = origin.offset(dx, dy, dz);
                    BlockState bs = level.getBlockState(bp);
                    if (bs.isAir() || bs.getBlock() instanceof LightBlock) continue;
                    // On dy == -1 only include our custom hanging boarding ladders (leave viaduct rails on bridge!)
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

            // Compute world offset from logical train origin (exactX, originY, originZ) to ship world CoM
            Vector3dc worldPos = ship.getTransform().getPositionInWorld();
            double offX = worldPos.x() - origin.getX();
            double offY = worldPos.y() - origin.getY();
            double offZ = worldPos.z() - origin.getZ();

            state.setVsShip(ship.getId(), shipOrigin, offX, offY, offZ);
            ACTIVE_TARGETS.put(ship.getId(), new RailTarget(worldPos.x(), worldPos.y(), worldPos.z(), 0.0D, false));

            DeadReckoningMod.LOGGER.info("Assembled DR-1047 as VS2 ServerShip id={} shipOrigin={} comOff=({},{},{})",
                    ship.getId(), shipOrigin, String.format("%.2f", offX), String.format("%.2f", offY), String.format("%.2f", offZ));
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
        if (shipId < 0L || state.getTrainOrigin() == null) return false;

        ServerShip ship = VSGameUtilsKt.getShipObjectWorld(level).getAllShips().getById(shipId);
        if (ship == null) {
            ACTIVE_TARGETS.remove(shipId);
            return false;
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

        double targetX = newExactX + state.getVsComOffX();
        double targetY = y + state.getVsComOffY();
        double targetZ = z + state.getVsComOffZ();
        boolean wantsMove = Math.abs(velocityBps) >= 0.02F;

        RailTarget rt = ACTIVE_TARGETS.computeIfAbsent(shipId,
                id -> new RailTarget(targetX, targetY, targetZ, velocityBps, wantsMove));
        rt.targetComX = targetX;
        rt.targetComY = targetY;
        rt.targetComZ = targetZ;
        rt.targetVelX = wantsMove ? velocityBps : 0.0D;

        Vector3dc curPos = ship.getTransform().getPositionInWorld();
        double distErr = Math.abs(curPos.x() - targetX);

        if (wantsMove || distErr > 0.08D) {
            rt.moving = true;
            if (ship.isStatic()) {
                ship.setStatic(false);
            }
            // Gently keep logical exactTrainX synced if physical ship somehow hit an obstruction
            if (distErr > 4.5D) {
                double synced = curPos.x() - state.getVsComOffX();
                state.setExactTrainX(synced);
                rt.targetComX = curPos.x();
            }
            state.setStopHoldTicks(0);
        } else {
            int hold = state.getStopHoldTicks() + 1;
            state.setStopHoldTicks(hold);
            if (hold >= 10) {
                rt.moving = false;
                if (!ship.isStatic()) {
                    ship.setStatic(true);
                }
            }
        }
        return true;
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
        mount.moveTo(seatPos.getX() + 0.5D, seatPos.getY() + 0.25D, seatPos.getZ() + 0.5D);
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
}
