package com.deadreckoning.client;

import com.deadreckoning.network.SyncLobbyStatePacket;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.world.StarterKitPreset;

import java.util.Collections;
import java.util.List;

public final class ClientLobbyState {
    private static int wallSpeedPreset = 1;
    private static boolean pvpEnabled = false;
    private static boolean switchesEnabled = true;
    private static boolean trapsEnabled = true;
    private static boolean rainEnabled = true;
    private static int startFuel = 200;
    private static boolean gameStarted = false;
    private static boolean wallArmed = false;
    private static boolean inAbyssDimension = false;
    private static boolean infiniteMode = true;
    private static int targetDistanceMeters = 3000;
    private static int mobStatPreset = 2;
    private static int lootMultPreset = 1;
    private static boolean radiationEnabled = true;
    private static boolean dungeonsEnabled = true;
    private static int anomalyPreset = 2;
    private static int dispatcherKitIndex = 1;
    private static int diverKitIndex = 1;
    private static boolean victoryReached = false;
    private static List<SyncLobbyStatePacket.PlayerEntry> players = Collections.emptyList();

    private ClientLobbyState() {}

    public static void update(SyncLobbyStatePacket p) {
        wallSpeedPreset = p.getWallSpeedPreset();
        pvpEnabled = p.isPvpEnabled();
        switchesEnabled = p.isSwitchesEnabled();
        trapsEnabled = p.isTrapsEnabled();
        rainEnabled = p.isRainEnabled();
        startFuel = p.getStartFuel();
        gameStarted = p.isGameStarted();
        wallArmed = p.isWallArmed();
        inAbyssDimension = p.isInAbyssDimension();
        infiniteMode = p.isInfiniteMode();
        targetDistanceMeters = p.getTargetDistanceMeters();
        mobStatPreset = p.getMobStatPreset();
        lootMultPreset = p.getLootMultPreset();
        radiationEnabled = p.isRadiationEnabled();
        dungeonsEnabled = p.isDungeonsEnabled();
        anomalyPreset = p.getAnomalyPreset();
        dispatcherKitIndex = p.getDispatcherKitIndex();
        diverKitIndex = p.getDiverKitIndex();
        victoryReached = p.isVictoryReached();
        players = p.getPlayers();
    }

    public static void reset() {
        wallSpeedPreset = 1;
        pvpEnabled = false;
        switchesEnabled = true;
        trapsEnabled = true;
        rainEnabled = true;
        startFuel = 200;
        gameStarted = false;
        wallArmed = false;
        inAbyssDimension = false;
        infiniteMode = true;
        targetDistanceMeters = 3000;
        mobStatPreset = 2;
        lootMultPreset = 1;
        radiationEnabled = true;
        dungeonsEnabled = true;
        anomalyPreset = 2;
        dispatcherKitIndex = 1;
        diverKitIndex = 1;
        victoryReached = false;
        players = Collections.emptyList();
    }

    public static int getWallSpeedPreset() { return wallSpeedPreset; }
    public static boolean isPvpEnabled() { return pvpEnabled; }
    public static boolean isSwitchesEnabled() { return switchesEnabled; }
    public static boolean isTrapsEnabled() { return trapsEnabled; }
    public static boolean isRainEnabled() { return rainEnabled; }
    public static int getStartFuel() { return startFuel; }
    public static boolean isGameStarted() { return gameStarted; }
    public static boolean isWallArmed() { return wallArmed; }
    public static boolean isInAbyssDimension() { return inAbyssDimension; }
    public static boolean isInfiniteMode() { return infiniteMode; }
    public static int getTargetDistanceMeters() { return targetDistanceMeters; }
    public static int getMobStatPreset() { return mobStatPreset; }
    public static int getLootMultPreset() { return lootMultPreset; }
    public static boolean isRadiationEnabled() { return radiationEnabled; }
    public static boolean isDungeonsEnabled() { return dungeonsEnabled; }
    public static int getAnomalyPreset() { return anomalyPreset; }
    public static StarterKitPreset getDispatcherKit() { return StarterKitPreset.byIndex(dispatcherKitIndex); }
    public static StarterKitPreset getDiverKit() { return StarterKitPreset.byIndex(diverKitIndex); }
    public static boolean isVictoryReached() { return victoryReached; }
    public static List<SyncLobbyStatePacket.PlayerEntry> getPlayers() { return players; }

    public static PlayerRole getRoleOf(String name) {
        for (SyncLobbyStatePacket.PlayerEntry e : players) {
            if (e.name().equals(name)) return e.role();
        }
        return PlayerRole.NONE;
    }

    public static String getPlayersForRole(PlayerRole role) {
        StringBuilder sb = new StringBuilder();
        for (SyncLobbyStatePacket.PlayerEntry e : players) {
            if (e.role() == role) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(e.name());
            }
        }
        return sb.length() == 0 ? "Свободно" : sb.toString();
    }
}
