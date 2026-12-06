package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * S2C compact block-state snapshot sent when DR-1047 assembles into a gliding {@link com.deadreckoning.train.TrainContraptionEntity}.
 */
public class SyncTrainContraptionPacket {
    private final List<BlockEntry> entries;

    public SyncTrainContraptionPacket(List<BlockEntry> entries) {
        this.entries = entries;
    }

    public static void encode(SyncTrainContraptionPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entries.size());
        for (BlockEntry e : msg.entries) {
            buf.writeByte(e.dx());
            buf.writeByte(e.dy());
            buf.writeByte(e.dz());
            buf.writeVarInt(e.stateId());
        }
    }

    public static SyncTrainContraptionPacket decode(FriendlyByteBuf buf) {
        int n = Math.min(2048, buf.readVarInt());
        List<BlockEntry> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            list.add(new BlockEntry(buf.readByte(), buf.readByte(), buf.readByte(), buf.readVarInt()));
        }
        return new SyncTrainContraptionPacket(list);
    }

    public static void handle(SyncTrainContraptionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleContraptionSnapshot(msg)));
        ctx.setPacketHandled(true);
    }

    public List<BlockEntry> getEntries() { return entries; }

    public record BlockEntry(int dx, int dy, int dz, int stateId) {
    }
}
