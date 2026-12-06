package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C packet launching the voiced Russian narrative intro cutscene when leaving the Lobby.
 */
public class StartCutscenePacket {
    public StartCutscenePacket() {
    }

    public static void encode(StartCutscenePacket msg, FriendlyByteBuf buf) {
    }

    public static StartCutscenePacket decode(FriendlyByteBuf buf) {
        return new StartCutscenePacket();
    }

    public static void handle(StartCutscenePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientPacketHandlers::startIntroCutscene));
        ctx.setPacketHandled(true);
    }
}
