package com.deadreckoning.network;

import com.deadreckoning.DeadReckoningMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "6";
    private static SimpleChannel channel;
    private static int packetId = 0;

    private ModNetwork() {
    }

    public static void register() {
        if (channel != null) {
            return;
        }
        channel = NetworkRegistry.newSimpleChannel(
                DeadReckoningMod.id("main"),
                () -> PROTOCOL_VERSION,
                PROTOCOL_VERSION::equals,
                PROTOCOL_VERSION::equals
        );

        // S2C packets
        channel.registerMessage(nextId(), SyncPlayerRolePacket.class,
                SyncPlayerRolePacket::encode, SyncPlayerRolePacket::decode, SyncPlayerRolePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), SyncSonarDataPacket.class,
                SyncSonarDataPacket::encode, SyncSonarDataPacket::decode, SyncSonarDataPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), SyncLobbyStatePacket.class,
                SyncLobbyStatePacket::encode, SyncLobbyStatePacket::decode, SyncLobbyStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), SyncTrainStatePacket.class,
                SyncTrainStatePacket::encode, SyncTrainStatePacket::decode, SyncTrainStatePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), SyncTrainContraptionPacket.class,
                SyncTrainContraptionPacket::encode, SyncTrainContraptionPacket::decode, SyncTrainContraptionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), OpenSonarScreenPacket.class,
                OpenSonarScreenPacket::encode, OpenSonarScreenPacket::decode, OpenSonarScreenPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), OpenUpgradeScreenPacket.class,
                OpenUpgradeScreenPacket::encode, OpenUpgradeScreenPacket::decode, OpenUpgradeScreenPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), StartCutscenePacket.class,
                StartCutscenePacket::encode, StartCutscenePacket::decode, StartCutscenePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), SyncTrainStepPacket.class,
                SyncTrainStepPacket::encode, SyncTrainStepPacket::decode, SyncTrainStepPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), CassetteAudioPacket.class,
                CassetteAudioPacket::encode, CassetteAudioPacket::decode, CassetteAudioPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), OpenGunWorkbenchPacket.class,
                OpenGunWorkbenchPacket::encode, OpenGunWorkbenchPacket::decode, OpenGunWorkbenchPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        channel.registerMessage(nextId(), PlayEndingCutscenePacket.class,
                PlayEndingCutscenePacket::encode, PlayEndingCutscenePacket::decode, PlayEndingCutscenePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        // C2S packets
        channel.registerMessage(nextId(), LobbyActionPacket.class,
                LobbyActionPacket::encode, LobbyActionPacket::decode, LobbyActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        channel.registerMessage(nextId(), CabControlPacket.class,
                CabControlPacket::encode, CabControlPacket::decode, CabControlPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        channel.registerMessage(nextId(), SonarActionPacket.class,
                SonarActionPacket::encode, SonarActionPacket::decode, SonarActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        channel.registerMessage(nextId(), TrainInteractPacket.class,
                TrainInteractPacket::encode, TrainInteractPacket::decode, TrainInteractPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        channel.registerMessage(nextId(), UpgradeActionPacket.class,
                UpgradeActionPacket::encode, UpgradeActionPacket::decode, UpgradeActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        channel.registerMessage(nextId(), GunWorkbenchActionPacket.class,
                GunWorkbenchActionPacket::encode, GunWorkbenchActionPacket::decode, GunWorkbenchActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        channel.registerMessage(nextId(), GunReloadPacket.class,
                GunReloadPacket::encode, GunReloadPacket::decode, GunReloadPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private static int nextId() { return packetId++; }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        if (channel != null && player != null && player.connection != null) {
            channel.send(PacketDistributor.PLAYER.with(() -> player), message);
        }
    }

    public static void sendToLevel(ServerLevel level, Object message) {
        if (channel != null && level != null) {
            for (ServerPlayer player : level.players()) {
                sendToPlayer(player, message);
            }
        }
    }

    public static void sendToServer(Object message) {
        if (channel != null) {
            channel.sendToServer(message);
        }
    }
}
