package com.deadreckoning.compat;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;

/**
 * Zero-dependency compatibility facade for optional <b>Valkyrien Skies 2</b> integration.
 * <p>
 * When {@code valkyrienskies} (Forge 1.20.1 v2.4.x + Kotlin for Forge) is installed,
 * Armored Train DR-1047 runs as a true persistent Valkyrien Skies 2 rail-locked {@code ServerShip}:
 * native 60–240 FPS GPU interpolation, full per-block collisions, native entity dragging for
 * standing crew members in singleplayer & LAN co-op, native seated camera via {@code ShipMountingEntity},
 * and real interactive lockers, ladders, levers, gauges, CRT & 3D cassette deck at full speed.
 * <p>
 * When VS2 is absent, classes under {@code com.deadreckoning.compat.vs2} are never loaded by the JVM
 * and the mod falls back cleanly to its upgraded built-in contraption backend.
 */
public final class ValkyrienCompat {
    public static final String VS2_MOD_ID = "valkyrienskies";
    private static volatile Boolean cachedLoaded = null;
    private static volatile boolean disabledByError = false;

    private ValkyrienCompat() {
    }

    public static boolean isLoaded() {
        if (disabledByError) return false;
        Boolean c = cachedLoaded;
        if (c == null) {
            c = ModList.get().isLoaded(VS2_MOD_ID);
            cachedLoaded = c;
            if (c) {
                DeadReckoningMod.LOGGER.info("Valkyrien Skies 2 detected — enabling native VS2 physics rail train backend!");
            }
        }
        return c;
    }

    public static boolean assembleTrainShip(ServerLevel level, BlockPos origin, GameStateSavedData state) {
        if (!isLoaded()) return false;
        try {
            return com.deadreckoning.compat.vs2.ValkyrienTrainEngine.assembleTrainShip(level, origin, state);
        } catch (Throwable t) {
            DeadReckoningMod.LOGGER.error("VS2 train ship assembly failed; falling back to built-in contraption", t);
            disabledByError = true;
            state.clearVsShip();
            return false;
        }
    }

    public static boolean tickTrainShip(ServerLevel level, GameStateSavedData state, float velocityBps, double deltaX) {
        if (!isLoaded() || !state.hasVsShip()) return false;
        try {
            return com.deadreckoning.compat.vs2.ValkyrienTrainEngine.tickTrainShip(level, state, velocityBps, deltaX);
        } catch (Throwable t) {
            DeadReckoningMod.LOGGER.error("VS2 train ship tick failed; disabling VS2 bridge for session", t);
            disabledByError = true;
            return false;
        }
    }

    public static void deleteTrainShip(ServerLevel level, GameStateSavedData state) {
        if (!isLoaded() || !state.hasVsShip()) {
            state.clearVsShip();
            return;
        }
        try {
            com.deadreckoning.compat.vs2.ValkyrienTrainEngine.deleteTrainShip(level, state);
        } catch (Throwable t) {
            DeadReckoningMod.LOGGER.warn("Failed to remove VS2 train ship cleanly", t);
        }
        state.clearVsShip();
    }

    public static boolean tryMountShipSeat(Level level, BlockPos seatPos, Player player, Direction facing) {
        if (!isLoaded()) return false;
        try {
            return com.deadreckoning.compat.vs2.ValkyrienTrainEngine.tryMountShipSeat(level, seatPos, player, facing);
        } catch (Throwable t) {
            DeadReckoningMod.LOGGER.warn("VS2 seat mount failed; using standard SeatEntity", t);
            return false;
        }
    }

    public static boolean isShipBlock(Level level, BlockPos pos) {
        if (!isLoaded() || level == null || pos == null) return false;
        try {
            return com.deadreckoning.compat.vs2.ValkyrienTrainEngine.isShipBlock(level, pos);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Converts a hit position returned by VS2's {@code clipIncludeShips} (which transforms {@code hit.location}
     * back to world space while leaving {@code hit.blockPos} in shipyard space!) into shipyard-local space
     * matching {@code shipyardBlockPos}. Safe to call even if {@code hitPos} is already in ship space.
     */
    public static Vec3 toShipHitPos(Level level, BlockPos shipyardBlockPos, Vec3 hitPos) {
        if (!isLoaded() || level == null || shipyardBlockPos == null || hitPos == null) return hitPos;
        try {
            return com.deadreckoning.compat.vs2.ValkyrienTrainEngine.toShipHitPos(level, shipyardBlockPos, hitPos);
        } catch (Throwable ignored) {
            return hitPos;
        }
    }

    /**
     * Converts any position (including shipyard coordinates of a player seated on a {@code ShipMountingEntity})
     * into real world coordinates so Void Wall, shelter, anomaly, sonar & reach checks always see true world position.
     */
    public static Vec3 toWorldPos(Level level, Vec3 pos) {
        if (!isLoaded() || level == null || pos == null) return pos;
        try {
            return com.deadreckoning.compat.vs2.ValkyrienTrainEngine.toWorldPos(level, pos);
        } catch (Throwable ignored) {
            return pos;
        }
    }

    /**
     * Returns true if {@code entity} is currently riding a VS2 {@code ShipMountingEntity}.
     */
    public static boolean isMountedOnShip(Entity entity) {
        if (!isLoaded() || entity == null || !entity.isPassenger()) return false;
        try {
            return com.deadreckoning.compat.vs2.ValkyrienTrainEngine.isMountedOnShip(entity);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
