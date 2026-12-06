package com.deadreckoning.client;

import com.deadreckoning.network.SyncTrainStatePacket;
import net.minecraft.util.Mth;

/**
 * Client-side cache for DR-1047 locomotive state with smooth per-frame interpolation
 * for 3D throttle/brake levers, rotating analog dial needles, and sweeping windshield wipers.
 */
public final class ClientTrainState {
    private static boolean trainBuilt = false;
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
        trainBuilt = p.isTrainBuilt();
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
    }

    public static void reset() {
        trainBuilt = false;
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
        smoothThrottle = 0.0F;
        smoothBrake = 1.0F;
        smoothSpeed = 0.0F;
        smoothTraction = 0.0F;
        smoothBrakeBar = 8.4F;
    }

    public static void stepAnimation() {
        long now = System.nanoTime();
        float dt = Mth.clamp((now - lastFrameNanos) * 1.0E-9F, 0.0F, 0.1F);
        lastFrameNanos = now;
        float k = Mth.clamp(dt * 11.0F, 0.02F, 0.45F);
        smoothThrottle = Mth.lerp(k, smoothThrottle, throttle);
        smoothBrake = Mth.lerp(k, smoothBrake, brake);
        smoothSpeed = Mth.lerp(k * 0.7F, smoothSpeed, Math.abs(velocityBps) * 30.0F); // 0..160 km/h scale
        smoothTraction = Mth.lerp(k * 0.7F, smoothTraction, tractionKn);
        smoothBrakeBar = Mth.lerp(k * 0.7F, smoothBrakeBar, brakeBar);
        if (wiperOn) {
            wiperPhase += dt * 3.2F;
        } else {
            // Park wipers cleanly to resting edge
            wiperPhase = Mth.lerp(dt * 4.0F, wiperPhase % ((float) Math.PI * 2.0F), 0.0F);
        }
    }

    public static boolean isTrainBuilt() { return trainBuilt; }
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
}
