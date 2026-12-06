package com.deadreckoning.client;

import com.deadreckoning.network.LobbyActionPacket;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncLobbyStatePacket;
import com.deadreckoning.network.SyncPlayerRolePacket;
import com.deadreckoning.network.SyncSonarDataPacket;
import com.deadreckoning.network.SyncTrainStatePacket;
import net.minecraft.client.Minecraft;

public final class ClientPacketHandlers {
    private ClientPacketHandlers() {
    }

    public static void handleRoleSync(SyncPlayerRolePacket packet) {
        ClientRoleState.update(
                packet.getRole(),
                packet.getOxygen(),
                packet.isTethered(),
                packet.getTetherPos(),
                packet.isWinching(),
                packet.isSonarHudEnabled()
        );
    }

    public static void handleSonarSync(SyncSonarDataPacket packet) {
        ClientSonarState.update(packet);
    }

    public static void handleLobbySync(SyncLobbyStatePacket packet) {
        ClientLobbyState.update(packet);
    }

    public static void handleTrainSync(SyncTrainStatePacket packet) {
        ClientTrainState.update(packet);
    }

    public static void openLobbyMenu() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            ModNetwork.sendToServer(new LobbyActionPacket(LobbyActionPacket.Action.REQUEST_SYNC, 0));
            mc.setScreen(new LobbyMenuScreen());
        }
    }
}
