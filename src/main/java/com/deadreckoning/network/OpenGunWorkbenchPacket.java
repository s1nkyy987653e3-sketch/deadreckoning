package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C packet instructing the client to open the {@link com.deadreckoning.client.GunWorkbenchScreen}.
 */
public class OpenGunWorkbenchPacket {
    public OpenGunWorkbenchPacket() {
    }

    public static void encode(OpenGunWorkbenchPacket msg, FriendlyByteBuf buf) {
    }

    public static OpenGunWorkbenchPacket decode(FriendlyByteBuf buf) {
        return new OpenGunWorkbenchPacket();
    }

    public static void handle(OpenGunWorkbenchPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> ClientPacketHandlers::openGunWorkbenchScreen));
        ctx.setPacketHandled(true);
    }
}
