package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class OpenUpgradeScreenPacket {
    public OpenUpgradeScreenPacket() {}
    public static void encode(OpenUpgradeScreenPacket msg, FriendlyByteBuf buf) {}
    public static OpenUpgradeScreenPacket decode(FriendlyByteBuf buf) { return new OpenUpgradeScreenPacket(); }
    public static void handle(OpenUpgradeScreenPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientPacketHandlers::openUpgradeScreen));
        ctx.setPacketHandled(true);
    }
}
