package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C trigger starting/stopping voiced cassette audio + 3D slide-in / eject animation on clients.
 */
public class CassetteAudioPacket {
    private final Action action;
    private final int cassetteId;

    public CassetteAudioPacket(Action action, int cassetteId) {
        this.action = action;
        this.cassetteId = cassetteId;
    }

    public static void encode(CassetteAudioPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeByte(msg.cassetteId);
    }

    public static CassetteAudioPacket decode(FriendlyByteBuf buf) {
        return new CassetteAudioPacket(buf.readEnum(Action.class), buf.readUnsignedByte());
    }

    public static void handle(CassetteAudioPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleCassetteAudio(msg)));
        ctx.setPacketHandled(true);
    }

    public Action getAction() { return action; }
    public int getCassetteId() { return cassetteId; }

    public enum Action {
        INSERT_AND_PLAY,
        PLAY_ONLY,
        STOP,
        EJECT
    }
}
