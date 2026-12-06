package com.deadreckoning.client;

import com.deadreckoning.network.SyncLobbyStatePacket;
import com.deadreckoning.role.PlayerRole;

import java.util.Collections;
import java.util.List;

public final class ClientLobbyState {
    private static int wallSpeedPreset = 1;
    private static boolean pvpEnabled = false;
    private static boolean switchesEnabled = true;
    private static boolean trapsEnabled = true;
    private static boolean rainEnabled = true;
    private static int startFuel = 350;
    private static boolean gameStarted = false;
    private static boolean wallArmed = false;
    private static List<SyncLobbyStatePacket.PlayerEntry> players = Collections.emptyList();

    private ClientLobbyState() {
    }

    public static void update(SyncLobbyStatePacket p) {
        wallSpeedPreset = p.getWallSpeedPreset();
        pvpEnabled = p.isPvpEnabled();
        switchesEnabled = p.isSwitchesEnabled();
        trapsEnabled = p.isTrapsEnabled();
        rainEnabled = p.isRainEnabled();
        startFuel = p.getStartFuel();
        gameStarted = p.isGameStarted();
        wallArmed = p.isWallArmed();
        players = p.getPlayers();
    }

    public static void reset() {
        wallSpeedPreset = 1;
        pvpEnabled = false;
        switchesEnabled = true;
        trapsEnabled = true;
        rainEnabled = true;
        startFuel = 350;
        gameStarted = false;
        wallArmed = false;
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
    public static List<SyncLobbyStatePacket.PlayerEntry> getPlayers() { return players; }

    public static String getPlayersForRole(PlayerRole role) {
        StringBuilder sb = new StringBuilder();
        for (SyncLobbyStatePacket.PlayerEntry e : players) {
            if (e.selectedRole() == role) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(e.name());
            }
        }
        return sb.length() == 0 ? "Свободно" : sb.toString();
    }
}
