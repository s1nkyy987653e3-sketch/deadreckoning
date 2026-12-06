package com.deadreckoning.client;

import com.deadreckoning.network.SyncTrainContraptionPacket;
import com.deadreckoning.network.SyncTrainStatePacket;
import com.deadreckoning.train.RepairNodeType;
import com.deadreckoning.train.TrainUpgradeType;
import com.deadreckoning.world.CanyonAnomalyType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Client-side cache for DR-1047 locomotive state with smooth per-frame interpolation
 * for the gliding contraption, 3D levers, analog dials, windshield wipers,
 * subsystem repair health, 5 persistent upgrades, anomalies, and animated 3D cassette deck.
 */
public final class ClientTrainState {
    public record SnapshotBlock(int dx, int dy, int dz, BlockState state) {
    }

    private static boolean trainBuilt = false;
    private static boolean trainAssembled = false;
    private static double exactTrainX = 0.0D;
    private static double prevRenderTrainX = 0.0D;
    private static double renderTrainX = 0.0D;

    private static int trainX = 0;
    private static int trainY = 66;
    private static int trainZ = 0;
    private static int throttle = 0;
    private static int brake = 1;
    private static float velocityBps = 0.0F;
    private static float tractionKn = 0.0F;
    private static float brakeBar = 8.4F;
    private static int fuel = 350;
    private static int maxFuel = 500;
    private static int distanceTraveled = 0;
    private static boolean wallActive = false;
    private static boolean wallArmed = false;
    private static float wallDistance = 999.0F;
    private static float wallSpeedBps = 0.65F;
    private static boolean headlightsOn = true;
    private static boolean cabLightOn = true;
    private static boolean wiperOn = true;
    private static boolean doorsOpen = false;
    private static boolean sanderActive = false;
    private static boolean hornActive = false;
    private static boolean radarPingActive = false;
    private static int gateBlockedDist = -1;
    private static String nextStationName = "IRON FOUNDRY";
    private static int nextStationDist = 80;
    private static int stationIndex = 0;

    // v2.2 gameplay caches
    private static int boilerHp = 100;
    private static int brakesHp = 100;
    private static int sonarHp = 100;
    private static int latchedTickCount = 0;
    private static CanyonAnomalyType anomalyType = CanyonAnomalyType.NONE;
    private static int anomalyTicksRemaining = 0;
    private static final int[] upgradeLevels = new int[5];
    private static int loadedCassetteId = 0;
    private static boolean cassettePlaying = false;
    private static int cassettePlayTick = 0;
    private static int threatTier = 0;

    // 3D animated cassette insert / eject timestamps
    private static int animCassetteId = 0;
    private static boolean animEjecting = false;
    private static long cassetteAnimStartMs = 0L;
    private static float reelAngleDeg = 0.0F;

    // Contraption visual snapshot
    private static List<SnapshotBlock> contraptionBlocks = Collections.emptyList();

    // Smooth visual animation fields updated on render ticks
    private static float smoothThrottle = 0.0F;
    private static float smoothBrake = 1.0F;
    private static float smoothSpeed = 0.0F;
    private static float smoothTraction = 0.0F;
    private static float smoothBrakeBar = 8.4F;
    private static float wiperPhase = 0.0F;
    private static long lastFrameNanos = System.nanoTime();

    private ClientTrainState() {
    }

    public static void update(SyncTrainStatePacket p) {
        boolean wasAssembled = trainAssembled;
        trainBuilt = p.isTrainBuilt();
        trainAssembled = p.isTrainAssembled();
        exactTrainX = p.getExactTrainX();
        if (!wasAssembled && trainAssembled) {
            prevRenderTrainX = exactTrainX;
            renderTrainX = exactTrainX;
        } else if (!trainAssembled) {
            prevRenderTrainX = p.getTrainX();
            renderTrainX = p.getTrainX();
        }
        trainX = p.getTrainX();
        trainY = p.getTrainY();
        trainZ = p.getTrainZ();
        throttle = p.getThrottle();
        brake = p.getBrake();
        velocityBps = p.getVelocityBps();
        tractionKn = p.getTractionKn();
        brakeBar = p.getBrakeBar();
        fuel = p.getFuel();
        maxFuel = Math.max(1, p.getMaxFuel());
        distanceTraveled = p.getDistanceTraveled();
        wallActive = p.isWallActive();
        wallArmed = p.isWallArmed();
        wallDistance = p.getWallDistance();
        wallSpeedBps = p.getWallSpeedBps();
        headlightsOn = p.isHeadlightsOn();
        cabLightOn = p.isCabLightOn();
        wiperOn = p.isWiperOn();
        doorsOpen = p.isDoorsOpen();
        sanderActive = p.isSanderActive();
        hornActive = p.isHornActive();
        radarPingActive = p.isRadarPingActive();
        gateBlockedDist = p.getGateBlockedDist();
        nextStationName = p.getNextStationName();
        nextStationDist = p.getNextStationDist();
        stationIndex = p.getStationIndex();

        boilerHp = p.getBoilerHp();
        brakesHp = p.getBrakesHp();
        sonarHp = p.getSonarHp();
        latchedTickCount = p.getLatchedTickCount();
        anomalyType = CanyonAnomalyType.byId(p.getAnomalyTypeId());
        anomalyTicksRemaining = p.getAnomalyTicksRemaining();
        int[] upg = p.getUpgradeLevels();
        for (int i = 0; i < 5 && i < upg.length; i++) upgradeLevels[i] = upg[i];
        loadedCassetteId = p.getLoadedCassetteId();
        cassettePlaying = p.isCassettePlaying();
        cassettePlayTick = p.getCassettePlayTick();
        threatTier = p.getThreatTier();
    }

    public static void updateContraptionSnapshot(List<SyncTrainContraptionPacket.BlockEntry> raw) {
        if (raw == null || raw.isEmpty()) {
            contraptionBlocks = Collections.emptyList();
            return;
        }
        List<SnapshotBlock> list = new ArrayList<>(raw.size());
        for (SyncTrainContraptionPacket.BlockEntry e : raw) {
            BlockState bs = Block.stateById(e.stateId());
            if (!bs.isAir()) {
                list.add(new SnapshotBlock(e.dx(), e.dy(), e.dz(), bs));
            }
        }
        contraptionBlocks = list;
    }

    public static List<SnapshotBlock> getContraptionBlocks() {
        return contraptionBlocks;
    }

    public static void setRenderTrainX(double prev, double cur) {
        prevRenderTrainX = prev;
        renderTrainX = cur;
    }

    public static double getInterpolatedTrainX(float partialTick) {
        if (!trainAssembled) return trainX;
        return Mth.lerp(partialTick, prevRenderTrainX, renderTrainX);
    }

    public static void triggerCassetteInsertAnim(int cassetteId) {
        animCassetteId = cassetteId;
        animEjecting = false;
        cassetteAnimStartMs = System.currentTimeMillis();
    }

    public static void triggerCassetteEjectAnim(int cassetteId) {
        animCassetteId = cassetteId;
        animEjecting = true;
        cassetteAnimStartMs = System.currentTimeMillis();
    }

    public static int getAnimCassetteId() {
        return animCassetteId > 0 ? animCassetteId : loadedCassetteId;
    }

    public static boolean isAnimEjecting() { return animEjecting; }

    public static float getCassetteAnimElapsedSec() {
        if (cassetteAnimStartMs <= 0L) return 99.0F;
        return (System.currentTimeMillis() - cassetteAnimStartMs) * 0.001F;
    }

    public static float getReelAngleDeg() { return reelAngleDeg; }

    public static void reset() {
        trainBuilt = false;
        trainAssembled = false;
        exactTrainX = 0.0D;
        prevRenderTrainX = 0.0D;
        renderTrainX = 0.0D;
        contraptionBlocks = Collections.emptyList();
        throttle = 0;
        brake = 1;
        velocityBps = 0.0F;
        tractionKn = 0.0F;
        brakeBar = 8.4F;
        fuel = 350;
        maxFuel = 500;
        distanceTraveled = 0;
        wallActive = false;
        wallArmed = false;
        wallDistance = 999.0F;
        gateBlockedDist = -1;
        boilerHp = 100;
        brakesHp = 100;
        sonarHp = 100;
        latchedTickCount = 0;
        anomalyType = CanyonAnomalyType.NONE;
        anomalyTicksRemaining = 0;
        for (int i = 0; i < 5; i++) upgradeLevels[i] = 0;
        loadedCassetteId = 0;
        cassettePlaying = false;
        cassettePlayTick = 0;
        threatTier = 0;
        animCassetteId = 0;
        animEjecting = false;
        cassetteAnimStartMs = 0L;
        smoothThrottle = 0.0F;
        smoothBrake = 1.0F;
        smoothSpeed = 0.0F;
        smoothTraction = 0.0F;
        smoothBrakeBar = 8.4F;
    }

    public static void stepAnimation() {
        long now = System.nanoTime();
        float dt = Mth.clamp((now - lastFrameNanos) * 1.0E-9F, 0.0F, 0.1F);
        if (dt < 0.0002F) return;
        lastFrameNanos = now;
        float k = Mth.clamp(dt * 11.0F, 0.02F, 0.45F);
        smoothThrottle = Mth.lerp(k, smoothThrottle, throttle);
        smoothBrake = Mth.lerp(k, smoothBrake, brake);
        smoothSpeed = Mth.lerp(k * 0.7F, smoothSpeed, Math.abs(velocityBps) * 30.0F);
        smoothTraction = Mth.lerp(k * 0.7F, smoothTraction, tractionKn);
        smoothBrakeBar = Mth.lerp(k * 0.7F, smoothBrakeBar, brakeBar);
        if (wiperOn) {
            wiperPhase += dt * 3.2F;
        } else {
            wiperPhase = Mth.lerp(dt * 4.0F, wiperPhase % ((float) Math.PI * 2.0F), 0.0F);
        }
        if (cassettePlaying && loadedCassetteId > 0) {
            // Smooth spin of dual magnetic tape reels once the slide-in door closes!
            float animSec = getCassetteAnimElapsedSec();
            if (animEjecting || animSec > 0.85F) {
                reelAngleDeg = (reelAngleDeg + dt * 210.0F) % 360.0F;
            }
        }
    }

    public static boolean isTrainBuilt() { return trainBuilt; }
    public static boolean isTrainAssembled() { return trainAssembled; }
    public static double getExactTrainX() { return exactTrainX; }
    public static double getRenderTrainX() { return renderTrainX; }
    public static double getPrevRenderTrainX() { return prevRenderTrainX; }
    public static int getTrainX() { return trainX; }
    public static int getTrainY() { return trainY; }
    public static int getTrainZ() { return trainZ; }
    public static int getThrottle() { return throttle; }
    public static int getBrake() { return brake; }
    public static float getVelocityBps() { return velocityBps; }
    public static float getSmoothThrottle() { return smoothThrottle; }
    public static float getSmoothBrake() { return smoothBrake; }
    public static float getSmoothSpeedKmh() { return smoothSpeed; }
    public static float getSmoothTractionKn() { return smoothTraction; }
    public static float getSmoothBrakeBar() { return smoothBrakeBar; }
    public static float getWiperPhase() { return wiperPhase; }
    public static int getFuel() { return fuel; }
    public static int getMaxFuel() { return maxFuel; }
    public static int getDistanceTraveled() { return distanceTraveled; }
    public static boolean isWallActive() { return wallActive; }
    public static boolean isWallArmed() { return wallArmed; }
    public static float getWallDistance() { return wallDistance; }
    public static float getWallSpeedBps() { return wallSpeedBps; }
    public static boolean isHeadlightsOn() { return headlightsOn; }
    public static boolean isCabLightOn() { return cabLightOn; }
    public static boolean isWiperOn() { return wiperOn; }
    public static boolean isDoorsOpen() { return doorsOpen; }
    public static boolean isSanderActive() { return sanderActive; }
    public static boolean isHornActive() { return hornActive; }
    public static boolean isRadarPingActive() { return radarPingActive; }
    public static int getGateBlockedDist() { return gateBlockedDist; }
    public static String getNextStationName() { return nextStationName; }
    public static int getNextStationDist() { return nextStationDist; }
    public static int getStationIndex() { return stationIndex; }

    public static int getBoilerHp() { return boilerHp; }
    public static int getBrakesHp() { return brakesHp; }
    public static int getSonarHp() { return sonarHp; }
    public static int getSystemHp(RepairNodeType t) {
        return switch (t) {
            case BOILER -> boilerHp;
            case BRAKES -> brakesHp;
            case SONAR -> sonarHp;
        };
    }
    public static int getLatchedTickCount() { return latchedTickCount; }
    public static CanyonAnomalyType getAnomalyType() { return anomalyType; }
    public static int getAnomalyTicksRemaining() { return anomalyTicksRemaining; }
    public static int getUpgradeLevel(TrainUpgradeType t) { return upgradeLevels[t.getIndex()]; }
    public static int getLoadedCassetteId() { return loadedCassetteId; }
    public static boolean isCassettePlaying() { return cassettePlaying; }
    public static int getCassettePlayTick() { return cassettePlayTick; }
    public static int getThreatTier() { return threatTier; }
}
