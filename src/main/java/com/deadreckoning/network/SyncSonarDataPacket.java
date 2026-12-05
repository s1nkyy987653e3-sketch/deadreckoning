package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public class SyncSonarDataPacket {
    private static final int MAX_BLIPS = 64;

    private final BlockPos origin;
    private final int scanRadius;
    private final boolean wallActive;
    private final boolean wallInitialized;
    private final double wallX;
    private final double wallSpeed;
    @Nullable
    private final DiverContact diver;
    private final List<BlipContact> blips;
    private final int cliffDistanceAhead;
    private final int cliffDropDepth;
    private final boolean walkerBuilt;
    private final int walkerFuel;
    private final int walkerMaxFuel;
    private final boolean autoDrive;
    private final int distanceTraveled;

    public SyncSonarDataPacket(
            BlockPos origin,
            int scanRadius,
            boolean wallActive,
            boolean wallInitialized,
            double wallX,
            double wallSpeed,
            @Nullable DiverContact diver,
            List<BlipContact> blips,
            int cliffDistanceAhead,
            int cliffDropDepth,
            boolean walkerBuilt,
            int walkerFuel,
            int walkerMaxFuel,
            boolean autoDrive,
            int distanceTraveled
    ) {
        this.origin = origin;
        this.scanRadius = scanRadius;
        this.wallActive = wallActive;
        this.wallInitialized = wallInitialized;
        this.wallX = wallX;
        this.wallSpeed = wallSpeed;
        this.diver = diver;
        int limit = Math.min(blips.size(), MAX_BLIPS);
        this.blips = Collections.unmodifiableList(new ArrayList<>(blips.subList(0, limit)));
        this.cliffDistanceAhead = cliffDistanceAhead;
        this.cliffDropDepth = cliffDropDepth;
        this.walkerBuilt = walkerBuilt;
        this.walkerFuel = walkerFuel;
        this.walkerMaxFuel = walkerMaxFuel;
        this.autoDrive = autoDrive;
        this.distanceTraveled = distanceTraveled;
    }

    public static void encode(SyncSonarDataPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.origin);
        buf.writeVarInt(msg.scanRadius);
        buf.writeBoolean(msg.wallActive);
        buf.writeBoolean(msg.wallInitialized);
        buf.writeDouble(msg.wallX);
        buf.writeDouble(msg.wallSpeed);

        buf.writeBoolean(msg.diver != null);
        if (msg.diver != null) {
            buf.writeUtf(msg.diver.name(), 48);
            buf.writeVarInt(msg.diver.x());
            buf.writeVarInt(msg.diver.y());
            buf.writeVarInt(msg.diver.z());
            buf.writeFloat(msg.diver.distance());
            buf.writeFloat(msg.diver.oxygen());
            buf.writeBoolean(msg.diver.tethered());
            buf.writeBoolean(msg.diver.winching());
        }

        buf.writeVarInt(msg.blips.size());
        for (BlipContact blip : msg.blips) {
            buf.writeEnum(blip.type());
            buf.writeUtf(blip.label(), 48);
            buf.writeVarInt(blip.x());
            buf.writeVarInt(blip.y());
            buf.writeVarInt(blip.z());
            buf.writeFloat(blip.distance());
        }

        buf.writeVarInt(msg.cliffDistanceAhead);
        buf.writeVarInt(msg.cliffDropDepth);
        buf.writeBoolean(msg.walkerBuilt);
        buf.writeVarInt(msg.walkerFuel);
        buf.writeVarInt(msg.walkerMaxFuel);
        buf.writeBoolean(msg.autoDrive);
        buf.writeVarInt(msg.distanceTraveled);
    }

    public static SyncSonarDataPacket decode(FriendlyByteBuf buf) {
        BlockPos origin = buf.readBlockPos();
        int scanRadius = buf.readVarInt();
        boolean wallActive = buf.readBoolean();
        boolean wallInitialized = buf.readBoolean();
        double wallX = buf.readDouble();
        double wallSpeed = buf.readDouble();

        DiverContact diver = null;
        if (buf.readBoolean()) {
            String name = buf.readUtf(48);
            int x = buf.readVarInt();
            int y = buf.readVarInt();
            int z = buf.readVarInt();
            float distance = buf.readFloat();
            float oxygen = buf.readFloat();
            boolean tethered = buf.readBoolean();
            boolean winching = buf.readBoolean();
            diver = new DiverContact(name, x, y, z, distance, oxygen, tethered, winching);
        }

        int count = Math.min(buf.readVarInt(), MAX_BLIPS);
        List<BlipContact> blips = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            BlipType type = buf.readEnum(BlipType.class);
            String label = buf.readUtf(48);
            int x = buf.readVarInt();
            int y = buf.readVarInt();
            int z = buf.readVarInt();
            float distance = buf.readFloat();
            blips.add(new BlipContact(type, label, x, y, z, distance));
        }

        int cliffDistanceAhead = buf.readVarInt();
        int cliffDropDepth = buf.readVarInt();
        boolean walkerBuilt = buf.readBoolean();
        int walkerFuel = buf.readVarInt();
        int walkerMaxFuel = buf.readVarInt();
        boolean autoDrive = buf.readBoolean();
        int distanceTraveled = buf.readVarInt();

        return new SyncSonarDataPacket(
                origin,
                scanRadius,
                wallActive,
                wallInitialized,
                wallX,
                wallSpeed,
                diver,
                blips,
                cliffDistanceAhead,
                cliffDropDepth,
                walkerBuilt,
                walkerFuel,
                walkerMaxFuel,
                autoDrive,
                distanceTraveled
        );
    }

    public static void handle(SyncSonarDataPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context ctx = contextSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleSonarSync(msg))
        );
        ctx.setPacketHandled(true);
    }

    public BlockPos getOrigin() {
        return origin;
    }

    public int getScanRadius() {
        return scanRadius;
    }

    public boolean isWallActive() {
        return wallActive;
    }

    public boolean isWallInitialized() {
        return wallInitialized;
    }

    public double getWallX() {
        return wallX;
    }

    public double getWallSpeed() {
        return wallSpeed;
    }

    @Nullable
    public DiverContact getDiver() {
        return diver;
    }

    public List<BlipContact> getBlips() {
        return blips;
    }

    public int getCliffDistanceAhead() {
        return cliffDistanceAhead;
    }

    public int getCliffDropDepth() {
        return cliffDropDepth;
    }

    public boolean hasCliffHazard() {
        return cliffDistanceAhead > 0 && cliffDropDepth > 0;
    }

    public boolean isWalkerBuilt() {
        return walkerBuilt;
    }

    public int getWalkerFuel() {
        return walkerFuel;
    }

    public int getWalkerMaxFuel() {
        return walkerMaxFuel;
    }

    public boolean isAutoDrive() {
        return autoDrive;
    }

    public int getDistanceTraveled() {
        return distanceTraveled;
    }

    public enum BlipType {
        HOSTILE,
        LOOT,
        ORE,
        FLARE,
        CLIFF
    }

    public record DiverContact(
            String name,
            int x,
            int y,
            int z,
            float distance,
            float oxygen,
            boolean tethered,
            boolean winching
    ) {
    }

    public record BlipContact(
            BlipType type,
            String label,
            int x,
            int y,
            int z,
            float distance
    ) {
    }
}
