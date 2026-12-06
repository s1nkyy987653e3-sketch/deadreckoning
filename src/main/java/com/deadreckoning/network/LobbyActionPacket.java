package com.deadreckoning.network;

import com.deadreckoning.lobby.LobbyManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client -> Server lobby configuration, role picking, and game launch packet.
 * Intentionally works for regular Survival players with zero OP commands required!
 */
public class LobbyActionPacket {
    private final Action action;
    private final int value;

    public LobbyActionPacket(Action action, int value) {
        this.action = action;
        this.value = value;
    }

    public static void encode(LobbyActionPacket msg, FriendlyByteBuf buf) {
        buf.writeEnum(msg.action);
        buf.writeVarInt(msg.value);
    }

    public static LobbyActionPacket decode(FriendlyByteBuf buf) {
        return new LobbyActionPacket(buf.readEnum(Action.class), buf.readVarInt());
    }

    public static void handle(LobbyActionPacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                LobbyManager.handleAction(sender.serverLevel(), sender, msg.action, msg.value);
            }
        });
        ctx.setPacketHandled(true);
    }

    public enum Action {
        REQUEST_SYNC,
        SET_WALL_SPEED,
        TOGGLE_PVP,
        TOGGLE_SWITCHES,
        TOGGLE_TRAPS,
        TOGGLE_RAIN,
        CYCLE_FUEL,
        PICK_DISPATCHER,
        PICK_DIVER,
        CLEAR_ROLE,
        START_GAME,
        RETURN_TO_LOBBY
    }
}
