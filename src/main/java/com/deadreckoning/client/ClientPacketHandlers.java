package com.deadreckoning.client;

import com.deadreckoning.network.SyncPlayerRolePacket;
import com.deadreckoning.network.SyncSonarDataPacket;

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
}
