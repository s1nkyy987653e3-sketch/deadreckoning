package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C packet instructing the client to open the interactive CRT Sonar Console screen.
 */
public class OpenSonarScreenPacket {
    public OpenSonarScreenPacket() {
    }

    public static void encode(OpenSonarScreenPacket msg, FriendlyByteBuf buf) {
    }

    public static OpenSonarScreenPacket decode(FriendlyByteBuf buf) {
        return new OpenSonarScreenPacket();
    }

    public static void handle(OpenSonarScreenPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientPacketHandlers::openSonarScreen));
        ctx.setPacketHandled(true);
    }
}
