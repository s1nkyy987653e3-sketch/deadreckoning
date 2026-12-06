package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C lockstep train step sync packet so seated & standing clients snap their old/current
 * interpolation positions simultaneously with the shifted block grid — eliminating 1-block camera rubber-banding!
 */
public class SyncTrainStepPacket {
    private final int stepX;
    private final int seatEntityId;
    private final double seatX;
    private final double seatY;
    private final double seatZ;

    public SyncTrainStepPacket(int stepX, int seatEntityId, double seatX, double seatY, double seatZ) {
        this.stepX = stepX;
        this.seatEntityId = seatEntityId;
        this.seatX = seatX;
        this.seatY = seatY;
        this.seatZ = seatZ;
    }

    public static void encode(SyncTrainStepPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.stepX);
        buf.writeVarInt(msg.seatEntityId);
        buf.writeDouble(msg.seatX);
        buf.writeDouble(msg.seatY);
        buf.writeDouble(msg.seatZ);
    }

    public static SyncTrainStepPacket decode(FriendlyByteBuf buf) {
        return new SyncTrainStepPacket(
                buf.readByte(),
                buf.readVarInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble()
        );
    }

    public static void handle(SyncTrainStepPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleTrainStep(msg)));
        ctx.setPacketHandled(true);
    }

    public int getStepX() { return stepX; }
    public int getSeatEntityId() { return seatEntityId; }
    public double getSeatX() { return seatX; }
    public double getSeatY() { return seatY; }
    public double getSeatZ() { return seatZ; }
}
