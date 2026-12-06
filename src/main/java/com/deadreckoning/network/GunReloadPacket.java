package com.deadreckoning.network;

import com.deadreckoning.gun.FirearmItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S packet sent when the player presses [R] to reload their held {@link FirearmItem}.
 */
public class GunReloadPacket {
    public GunReloadPacket() {
    }

    public static void encode(GunReloadPacket msg, FriendlyByteBuf buf) {
    }

    public static GunReloadPacket decode(FriendlyByteBuf buf) {
        return new GunReloadPacket();
    }

    public static void handle(GunReloadPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sp = ctx.getSender();
            if (sp == null) return;
            ItemStack main = sp.getMainHandItem();
            if (main.getItem() instanceof FirearmItem firearm && !sp.getCooldowns().isOnCooldown(firearm)) {
                firearm.tryReload(sp, main);
                return;
            }
            ItemStack off = sp.getOffhandItem();
            if (off.getItem() instanceof FirearmItem firearm && !sp.getCooldowns().isOnCooldown(firearm)) {
                firearm.tryReload(sp, off);
            }
        });
        ctx.setPacketHandled(true);
    }
}
