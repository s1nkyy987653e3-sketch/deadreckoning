package com.deadreckoning.network;

import com.deadreckoning.lobby.LobbyManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class LobbyActionPacket {
    public enum Action {
        REQUEST_SYNC,
        PICK_DISPATCHER,
        PICK_DIVER,
        CLEAR_ROLE,
        SET_WALL_SPEED,
        TOGGLE_PVP,
        TOGGLE_SWITCHES,
        TOGGLE_TRAPS,
        TOGGLE_RAIN,
        CYCLE_FUEL,
        STEP_FUEL,
        TOGGLE_INFINITE_MAP,
        STEP_TARGET_DISTANCE,
        STEP_MOB_STAT,
        STEP_LOOT_MULT,
        TOGGLE_RADIATION,
        TOGGLE_DUNGEONS,
        CYCLE_ANOMALY,
        STEP_DISPATCHER_KIT,
        STEP_DIVER_KIT,
        START_GAME,
        RETURN_TO_LOBBY
    }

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
}
