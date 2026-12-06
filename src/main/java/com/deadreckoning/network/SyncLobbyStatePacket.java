package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import com.deadreckoning.role.PlayerRole;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public class SyncLobbyStatePacket {
    private static final int MAX_PLAYERS = 32;

    private final int wallSpeedPreset;
    private final boolean pvpEnabled;
    private final boolean switchesEnabled;
    private final boolean trapsEnabled;
    private final boolean rainEnabled;
    private final int startFuel;
    private final boolean gameStarted;
    private final boolean wallArmed;
    private final boolean inAbyssDimension;
    private final List<PlayerEntry> players;

    public SyncLobbyStatePacket(
            int wallSpeedPreset,
            boolean pvpEnabled,
            boolean switchesEnabled,
            boolean trapsEnabled,
            boolean rainEnabled,
            int startFuel,
            boolean gameStarted,
            boolean wallArmed,
            boolean inAbyssDimension,
            List<PlayerEntry> players
    ) {
        this.wallSpeedPreset = wallSpeedPreset;
        this.pvpEnabled = pvpEnabled;
        this.switchesEnabled = switchesEnabled;
        this.trapsEnabled = trapsEnabled;
        this.rainEnabled = rainEnabled;
        this.startFuel = startFuel;
        this.gameStarted = gameStarted;
        this.wallArmed = wallArmed;
        this.inAbyssDimension = inAbyssDimension;
        int lim = Math.min(players.size(), MAX_PLAYERS);
        this.players = Collections.unmodifiableList(new ArrayList<>(players.subList(0, lim)));
    }

    public static void encode(SyncLobbyStatePacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.wallSpeedPreset);
        buf.writeBoolean(msg.pvpEnabled);
        buf.writeBoolean(msg.switchesEnabled);
        buf.writeBoolean(msg.trapsEnabled);
        buf.writeBoolean(msg.rainEnabled);
        buf.writeVarInt(msg.startFuel);
        buf.writeBoolean(msg.gameStarted);
        buf.writeBoolean(msg.wallArmed);
        buf.writeBoolean(msg.inAbyssDimension);
        buf.writeVarInt(msg.players.size());
        for (PlayerEntry e : msg.players) {
            buf.writeUtf(e.name(), 32);
            buf.writeEnum(e.selectedRole());
        }
    }

    public static SyncLobbyStatePacket decode(FriendlyByteBuf buf) {
        int speed = buf.readVarInt();
        boolean pvp = buf.readBoolean();
        boolean switches = buf.readBoolean();
        boolean traps = buf.readBoolean();
        boolean rain = buf.readBoolean();
        int fuel = buf.readVarInt();
        boolean started = buf.readBoolean();
        boolean armed = buf.readBoolean();
        boolean inAbyss = buf.readBoolean();
        int count = Math.min(buf.readVarInt(), MAX_PLAYERS);
        List<PlayerEntry> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String name = buf.readUtf(32);
            PlayerRole role = buf.readEnum(PlayerRole.class);
            list.add(new PlayerEntry(name, role));
        }
        return new SyncLobbyStatePacket(speed, pvp, switches, traps, rain, fuel, started, armed, inAbyss, list);
    }

    public static void handle(SyncLobbyStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleLobbySync(msg))
        );
        ctx.setPacketHandled(true);
    }

    public int getWallSpeedPreset() {
        return wallSpeedPreset;
    }

    public boolean isPvpEnabled() {
        return pvpEnabled;
    }

    public boolean isSwitchesEnabled() {
        return switchesEnabled;
    }

    public boolean isTrapsEnabled() {
        return trapsEnabled;
    }

    public boolean isRainEnabled() {
        return rainEnabled;
    }

    public int getStartFuel() {
        return startFuel;
    }

    public boolean isGameStarted() {
        return gameStarted;
    }

    public boolean isWallArmed() {
        return wallArmed;
    }

    public boolean isInAbyssDimension() {
        return inAbyssDimension;
    }

    public List<PlayerEntry> getPlayers() {
        return players;
    }

    public record PlayerEntry(String name, PlayerRole selectedRole) {
    }
}
