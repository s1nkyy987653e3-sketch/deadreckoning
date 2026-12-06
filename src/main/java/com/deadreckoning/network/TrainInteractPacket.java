package com.deadreckoning.network;

import com.deadreckoning.train.TrainContraptionManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S virtual right-click interaction on onboard devices while the train is smoothly gliding.
 */
public class TrainInteractPacket {
    private final Target target;
    private final boolean mainHand;

    public TrainInteractPacket(Target target, InteractionHand hand) {
        this.target = target;
        this.mainHand = hand == InteractionHand.MAIN_HAND;
    }

    public static void encode(TrainInteractPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.target);
        buf.writeBoolean(msg.mainHand);
    }

    public static TrainInteractPacket decode(FriendlyByteBuf buf) {
        return new TrainInteractPacket(buf.readEnum(Target.class),
                buf.readBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
    }

    public static void handle(TrainInteractPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                TrainContraptionManager.handleVirtualInteract(sender, msg.target,
                        msg.mainHand ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            }
        });
        ctx.setPacketHandled(true);
    }

    public enum Target {
        SEAT,
        SONAR,
        FIREBOX,
        CASSETTE_DECK,
        REPAIR_BOILER,
        REPAIR_BRAKES,
        REPAIR_SONAR,
        UPGRADE_STATION,
        GUN_WORKBENCH,
        TETHER,
        STORAGE_HINT,
        BOARD
    }
}
