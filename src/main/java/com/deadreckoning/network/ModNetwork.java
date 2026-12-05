package com.deadreckoning.network;

import com.deadreckoning.DeadReckoningMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "1";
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

        channel.registerMessage(
                nextId(),
                SyncPlayerRolePacket.class,
                SyncPlayerRolePacket::encode,
                SyncPlayerRolePacket::decode,
                SyncPlayerRolePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );

        channel.registerMessage(
                nextId(),
                SyncSonarDataPacket.class,
                SyncSonarDataPacket::encode,
                SyncSonarDataPacket::decode,
                SyncSonarDataPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
    }

    private static int nextId() {
        return packetId++;
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        if (channel != null && player != null && player.connection != null) {
            channel.send(PacketDistributor.PLAYER.with(() -> player), message);
        }
    }
}
