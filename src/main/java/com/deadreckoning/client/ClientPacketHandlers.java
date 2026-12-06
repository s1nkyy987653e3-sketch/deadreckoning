package com.deadreckoning.client;

import com.deadreckoning.network.LobbyActionPacket;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncLobbyStatePacket;
import com.deadreckoning.network.SyncPlayerRolePacket;
import com.deadreckoning.network.SyncSonarDataPacket;
import com.deadreckoning.network.SyncTrainStatePacket;
import com.deadreckoning.network.SyncTrainStepPacket;
import com.deadreckoning.train.SeatEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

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
                packet.isSonarHudEnabled(),
                packet.getSkyShieldTicks(),
                packet.isDowned(),
                packet.getDownedMateName()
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

    public static void handleTrainStep(SyncTrainStepPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        int seatId = packet.getSeatEntityId();
        if (seatId >= 0) {
            Entity seat = mc.level.getEntity(seatId);
            if (seat instanceof SeatEntity seatEntity) {
                seatEntity.snapSeatAndPassengers(packet.getSeatX(), packet.getSeatY(), packet.getSeatZ());
            }
        }
        // For local player riding the seat, ensure old/current camera positions are perfectly matched
        if (mc.player != null && mc.player.getVehicle() instanceof SeatEntity seatEntity) {
            seatEntity.positionRider(mc.player);
            mc.player.xo = mc.player.getX();
            mc.player.yo = mc.player.getY();
            mc.player.zo = mc.player.getZ();
            mc.player.xOld = mc.player.getX();
            mc.player.yOld = mc.player.getY();
            mc.player.zOld = mc.player.getZ();
        }
    }

    public static void openLobbyMenu() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            ModNetwork.sendToServer(new LobbyActionPacket(LobbyActionPacket.Action.REQUEST_SYNC, 0));
            mc.setScreen(new LobbyMenuScreen());
        }
    }

    public static void openSonarScreen() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.setScreen(new SonarConsoleScreen());
        }
    }

    public static void startIntroCutscene() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            mc.setScreen(new IntroCutsceneScreen());
        }
    }
}
