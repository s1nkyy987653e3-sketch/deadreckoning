package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import com.deadreckoning.role.PlayerRole;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class SyncLobbyStatePacket {
    public record PlayerEntry(String name, PlayerRole role) {}

    private final int wallSpeedPreset;
    private final boolean pvpEnabled;
    private final boolean switchesEnabled;
    private final boolean trapsEnabled;
    private final boolean rainEnabled;
    private final int startFuel;
    private final boolean gameStarted;
    private final boolean wallArmed;
    private final boolean inAbyssDimension;
    private final boolean infiniteMode;
    private final int targetDistanceMeters;
    private final int mobStatPreset;
    private final int lootMultPreset;
    private final boolean radiationEnabled;
    private final boolean dungeonsEnabled;
    private final int anomalyPreset;
    private final int dispatcherKitIndex;
    private final int diverKitIndex;
    private final boolean victoryReached;
    private final List<PlayerEntry> players;

    public SyncLobbyStatePacket(
            int wallSpeedPreset, boolean pvpEnabled, boolean switchesEnabled, boolean trapsEnabled,
            boolean rainEnabled, int startFuel, boolean gameStarted, boolean wallArmed, boolean inAbyssDimension,
            boolean infiniteMode, int targetDistanceMeters, int mobStatPreset, int lootMultPreset,
            boolean radiationEnabled, boolean dungeonsEnabled, int anomalyPreset,
            int dispatcherKitIndex, int diverKitIndex, boolean victoryReached,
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
        this.infiniteMode = infiniteMode;
        this.targetDistanceMeters = targetDistanceMeters;
        this.mobStatPreset = mobStatPreset;
        this.lootMultPreset = lootMultPreset;
        this.radiationEnabled = radiationEnabled;
        this.dungeonsEnabled = dungeonsEnabled;
        this.anomalyPreset = anomalyPreset;
        this.dispatcherKitIndex = dispatcherKitIndex;
        this.diverKitIndex = diverKitIndex;
        this.victoryReached = victoryReached;
        this.players = players;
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
        buf.writeBoolean(msg.infiniteMode);
        buf.writeVarInt(msg.targetDistanceMeters);
        buf.writeVarInt(msg.mobStatPreset);
        buf.writeVarInt(msg.lootMultPreset);
        buf.writeBoolean(msg.radiationEnabled);
        buf.writeBoolean(msg.dungeonsEnabled);
        buf.writeVarInt(msg.anomalyPreset);
        buf.writeVarInt(msg.dispatcherKitIndex);
        buf.writeVarInt(msg.diverKitIndex);
        buf.writeBoolean(msg.victoryReached);
        buf.writeVarInt(msg.players.size());
        for (PlayerEntry e : msg.players) {
            buf.writeUtf(e.name(), 64);
            buf.writeUtf(e.role().getId(), 24);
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
        boolean inf = buf.readBoolean();
        int targetDist = buf.readVarInt();
        int mobPreset = buf.readVarInt();
        int lootPreset = buf.readVarInt();
        boolean rad = buf.readBoolean();
        boolean dung = buf.readBoolean();
        int anom = buf.readVarInt();
        int dispKit = buf.readVarInt();
        int divKit = buf.readVarInt();
        boolean victory = buf.readBoolean();
        int count = Math.min(64, buf.readVarInt());
        List<PlayerEntry> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(new PlayerEntry(buf.readUtf(64), PlayerRole.fromId(buf.readUtf(24))));
        }
        return new SyncLobbyStatePacket(speed, pvp, switches, traps, rain, fuel, started, armed, inAbyss,
                inf, targetDist, mobPreset, lootPreset, rad, dung, anom, dispKit, divKit, victory, list);
    }

    public static void handle(SyncLobbyStatePacket msg, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientPacketHandlers.handleLobbySync(msg)));
        ctx.setPacketHandled(true);
    }

    public int getWallSpeedPreset() { return wallSpeedPreset; }
    public boolean isPvpEnabled() { return pvpEnabled; }
    public boolean isSwitchesEnabled() { return switchesEnabled; }
    public boolean isTrapsEnabled() { return trapsEnabled; }
    public boolean isRainEnabled() { return rainEnabled; }
    public int getStartFuel() { return startFuel; }
    public boolean isGameStarted() { return gameStarted; }
    public boolean isWallArmed() { return wallArmed; }
    public boolean isInAbyssDimension() { return inAbyssDimension; }
    public boolean isInfiniteMode() { return infiniteMode; }
    public int getTargetDistanceMeters() { return targetDistanceMeters; }
    public int getMobStatPreset() { return mobStatPreset; }
    public int getLootMultPreset() { return lootMultPreset; }
    public boolean isRadiationEnabled() { return radiationEnabled; }
    public boolean isDungeonsEnabled() { return dungeonsEnabled; }
    public int getAnomalyPreset() { return anomalyPreset; }
    public int getDispatcherKitIndex() { return dispatcherKitIndex; }
    public int getDiverKitIndex() { return diverKitIndex; }
    public boolean isVictoryReached() { return victoryReached; }
    public List<PlayerEntry> getPlayers() { return players; }
}
