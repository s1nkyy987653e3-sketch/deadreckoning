package com.deadreckoning.network;

import com.deadreckoning.train.TrainPhysicsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> Server interactive 3D cab control packet sent when the Dispatcher scrolls,
 * right-clicks, or left-clicks directly on the 3D Throttle lever, Brake lever, CRT monitor,
 * or any of the 8 backlit toggle switches.
 */
public class CabControlPacket {
    private final BlockPos consolePos;
    private final ControlTarget target;
    private final int delta; // +1 forward/apply, -1 backward/release, 0 toggle

    public CabControlPacket(BlockPos consolePos, ControlTarget target, int delta) {
        this.consolePos = consolePos;
        this.target = target;
        this.delta = delta;
    }

    public static void encode(CabControlPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.consolePos);
        buf.writeEnum(msg.target);
        buf.writeByte(msg.delta);
    }

    public static CabControlPacket decode(FriendlyByteBuf buf) {
        return new CabControlPacket(buf.readBlockPos(), buf.readEnum(ControlTarget.class), buf.readByte());
    }

    public static void handle(CabControlPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                TrainPhysicsManager.handleCabControl(sender, msg.consolePos, msg.target, msg.delta);
            }
        });
        ctx.setPacketHandled(true);
    }

    public enum ControlTarget {
        THROTTLE,
        BRAKE,
        SW_HEADLIGHTS,
        SW_CAB_LIGHT,
        SW_WIPER,
        SW_HORN,
        SW_SAND,
        SW_DOORS,
        SW_WINCH,
        SW_RADAR,
        CRT_SCREEN
    }
}
