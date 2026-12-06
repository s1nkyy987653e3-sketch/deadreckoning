package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Syncs live locomotive DR-1047 physics, lever notches, gauge values, toggle switches,
 * route station distance, and Void Wall proximity to clients for crisp 3D cab rendering.
 */
public class SyncTrainStatePacket {
    private final boolean trainBuilt;
    private final int trainX;
    private final int trainY;
    private final int trainZ;
    private final int throttle;          // -1 (REV), 0 (N), 1..4 (FWD)
    private final int brake;             // 0..4 (0=REL, 4=EMERG)
    private final float velocityBps;     // continuous blocks/sec
    private final float tractionKn;      // 0..220 kN
    private final float brakeBar;        // 0..10 BAR
    private final int fuel;
    private final int maxFuel;
    private final int distanceTraveled;
    private final boolean wallActive;
    private final boolean wallArmed;
    private final float wallDistance;
    private final float wallSpeedBps;
    private final boolean headlightsOn;
    private final boolean cabLightOn;
    private final boolean wiperOn;
    private final boolean doorsOpen;
    private final boolean sanderActive;
    private final boolean hornActive;
    private final boolean radarPingActive;
    private final int gateBlockedDist;   // <=0 if clear, else meters to closed red barricade ahead
    private final String nextStationName;
    private final int nextStationDist;
    private final int stationIndex;

    public SyncTrainStatePacket(
            boolean trainBuilt,
            int trainX,
            int trainY,
            int trainZ,
            int throttle,
            int brake,
            float velocityBps,
            float tractionKn,
            float brakeBar,
            int fuel,
            int maxFuel,
            int distanceTraveled,
            boolean wallActive,
            boolean wallArmed,
            float wallDistance,
            float wallSpeedBps,
            boolean headlightsOn,
            boolean cabLightOn,
            boolean wiperOn,
            boolean doorsOpen,
            boolean sanderActive,
            boolean hornActive,
            boolean radarPingActive,
            int gateBlockedDist,
            String nextStationName,
            int nextStationDist,
            int stationIndex
    ) {
        this.trainBuilt = trainBuilt;
        this.trainX = trainX;
        this.trainY = trainY;
        this.trainZ = trainZ;
        this.throttle = throttle;
        this.brake = brake;
        this.velocityBps = velocityBps;
        this.tractionKn = tractionKn;
        this.brakeBar = brakeBar;
        this.fuel = fuel;
        this.maxFuel = maxFuel;
        this.distanceTraveled = distanceTraveled;
        this.wallActive = wallActive;
        this.wallArmed = wallArmed;
        this.wallDistance = wallDistance;
        this.wallSpeedBps = wallSpeedBps;
        this.headlightsOn = headlightsOn;
        this.cabLightOn = cabLightOn;
        this.wiperOn = wiperOn;
        this.doorsOpen = doorsOpen;
        this.sanderActive = sanderActive;
        this.hornActive = hornActive;
        this.radarPingActive = radarPingActive;
        this.gateBlockedDist = gateBlockedDist;
        this.nextStationName = nextStationName != null ? nextStationName : "ABYSS";
        this.nextStationDist = nextStationDist;
        this.stationIndex = stationIndex;
    }

    public static void encode(SyncTrainStatePacket m, FriendlyByteBuf b) {
        b.writeBoolean(m.trainBuilt);
        b.writeVarInt(m.trainX);
        b.writeVarInt(m.trainY);
        b.writeVarInt(m.trainZ);
        b.writeByte(m.throttle);
        b.writeByte(m.brake);
        b.writeFloat(m.velocityBps);
        b.writeFloat(m.tractionKn);
        b.writeFloat(m.brakeBar);
        b.writeVarInt(m.fuel);
        b.writeVarInt(m.maxFuel);
        b.writeVarInt(m.distanceTraveled);
        b.writeBoolean(m.wallActive);
        b.writeBoolean(m.wallArmed);
        b.writeFloat(m.wallDistance);
        b.writeFloat(m.wallSpeedBps);
        int flags = 0;
        if (m.headlightsOn) flags |= 1;
        if (m.cabLightOn) flags |= 2;
        if (m.wiperOn) flags |= 4;
        if (m.doorsOpen) flags |= 8;
        if (m.sanderActive) flags |= 16;
        if (m.hornActive) flags |= 32;
        if (m.radarPingActive) flags |= 64;
        b.writeByte(flags);
        b.writeVarInt(m.gateBlockedDist);
        b.writeUtf(m.nextStationName, 32);
        b.writeVarInt(m.nextStationDist);
        b.writeVarInt(m.stationIndex);
    }

    public static SyncTrainStatePacket decode(FriendlyByteBuf b) {
        boolean built = b.readBoolean();
        int tx = b.readVarInt();
        int ty = b.readVarInt();
        int tz = b.readVarInt();
        int throttle = b.readByte();
        int brake = b.readByte();
        float vel = b.readFloat();
        float traction = b.readFloat();
        float bar = b.readFloat();
        int fuel = b.readVarInt();
        int maxFuel = b.readVarInt();
        int dist = b.readVarInt();
        boolean wallActive = b.readBoolean();
        boolean wallArmed = b.readBoolean();
        float wallDist = b.readFloat();
        float wallSpeed = b.readFloat();
        int flags = b.readUnsignedByte();
        int gateDist = b.readVarInt();
        String station = b.readUtf(32);
        int stationDist = b.readVarInt();
        int stationIdx = b.readVarInt();
        return new SyncTrainStatePacket(
                built, tx, ty, tz, throttle, brake, vel, traction, bar,
                fuel, maxFuel, dist, wallActive, wallArmed, wallDist, wallSpeed,
                (flags & 1) != 0, (flags & 2) != 0, (flags & 4) != 0,
                (flags & 8) != 0, (flags & 16) != 0, (flags & 32) != 0, (flags & 64) != 0,
                gateDist, station, stationDist, stationIdx
        );
    }

    public static void handle(SyncTrainStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleTrainSync(msg))
        );
        ctx.setPacketHandled(true);
    }

    public boolean isTrainBuilt() { return trainBuilt; }
    public int getTrainX() { return trainX; }
    public int getTrainY() { return trainY; }
    public int getTrainZ() { return trainZ; }
    public int getThrottle() { return throttle; }
    public int getBrake() { return brake; }
    public float getVelocityBps() { return velocityBps; }
    public float getTractionKn() { return tractionKn; }
    public float getBrakeBar() { return brakeBar; }
    public int getFuel() { return fuel; }
    public int getMaxFuel() { return maxFuel; }
    public int getDistanceTraveled() { return distanceTraveled; }
    public boolean isWallActive() { return wallActive; }
    public boolean isWallArmed() { return wallArmed; }
    public float getWallDistance() { return wallDistance; }
    public float getWallSpeedBps() { return wallSpeedBps; }
    public boolean isHeadlightsOn() { return headlightsOn; }
    public boolean isCabLightOn() { return cabLightOn; }
    public boolean isWiperOn() { return wiperOn; }
    public boolean isDoorsOpen() { return doorsOpen; }
    public boolean isSanderActive() { return sanderActive; }
    public boolean isHornActive() { return hornActive; }
    public boolean isRadarPingActive() { return radarPingActive; }
    public int getGateBlockedDist() { return gateBlockedDist; }
    public String getNextStationName() { return nextStationName; }
    public int getNextStationDist() { return nextStationDist; }
    public int getStationIndex() { return stationIndex; }
}
