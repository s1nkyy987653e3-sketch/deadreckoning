package com.deadreckoning.network;

import com.deadreckoning.client.ClientPacketHandlers;
import com.deadreckoning.role.PlayerRole;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class SyncPlayerRolePacket {
    private final PlayerRole role;
    private final float oxygen;
    private final boolean tethered;
    @Nullable
    private final BlockPos tetherPos;
    private final boolean winching;
    private final boolean sonarHudEnabled;

    public SyncPlayerRolePacket(
            PlayerRole role,
            float oxygen,
            boolean tethered,
            @Nullable BlockPos tetherPos,
            boolean winching,
            boolean sonarHudEnabled
    ) {
        this.role = role;
        this.oxygen = oxygen;
        this.tethered = tethered;
        this.tetherPos = tetherPos;
        this.winching = winching;
        this.sonarHudEnabled = sonarHudEnabled;
    }

    public static void encode(SyncPlayerRolePacket msg, FriendlyByteBuf buf) {
        buf.writeUtf(msg.role.getId(), 32);
        buf.writeFloat(msg.oxygen);
        buf.writeBoolean(msg.tethered && msg.tetherPos != null);
        if (msg.tethered && msg.tetherPos != null) {
            buf.writeBlockPos(msg.tetherPos);
        }
        buf.writeBoolean(msg.winching);
        buf.writeBoolean(msg.sonarHudEnabled);
    }

    public static SyncPlayerRolePacket decode(FriendlyByteBuf buf) {
        PlayerRole role = PlayerRole.fromId(buf.readUtf(32));
        float oxygen = buf.readFloat();
        boolean tethered = buf.readBoolean();
        BlockPos tetherPos = tethered ? buf.readBlockPos() : null;
        boolean winching = buf.readBoolean();
        boolean sonarHudEnabled = buf.readBoolean();
        return new SyncPlayerRolePacket(role, oxygen, tethered, tetherPos, winching, sonarHudEnabled);
    }

    public static void handle(SyncPlayerRolePacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context ctx = contextSupplier.get();
        ctx.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientPacketHandlers.handleRoleSync(msg))
        );
        ctx.setPacketHandled(true);
    }

    public PlayerRole getRole() {
        return role;
    }

    public float getOxygen() {
        return oxygen;
    }

    public boolean isTethered() {
        return tethered;
    }

    @Nullable
    public BlockPos getTetherPos() {
        return tetherPos;
    }

    public boolean isWinching() {
        return winching;
    }

    public boolean isSonarHudEnabled() {
        return sonarHudEnabled;
    }
}
