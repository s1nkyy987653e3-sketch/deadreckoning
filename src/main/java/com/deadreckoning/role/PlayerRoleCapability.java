package com.deadreckoning.role;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncPlayerRolePacket;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public final class PlayerRoleCapability {
    public static final Capability<IPlayerRoleData> INSTANCE =
            CapabilityManager.get(new CapabilityToken<>() {});

    public static final ResourceLocation ID = DeadReckoningMod.id("player_role");

    private PlayerRoleCapability() {
    }

    public static Optional<IPlayerRoleData> get(Player player) {
        if (player == null) {
            return Optional.empty();
        }
        return player.getCapability(INSTANCE).resolve();
    }

    public static PlayerRole getRole(Player player) {
        return get(player).map(IPlayerRoleData::getRole).orElse(PlayerRole.NONE);
    }

    public static void sync(ServerPlayer player) {
        String downedMate = "";
        if (player.getServer() != null) {
            for (ServerPlayer other : player.getServer().getPlayerList().getPlayers()) {
                if (other != player && get(other).map(IPlayerRoleData::isDowned).orElse(false)) {
                    downedMate = other.getScoreboardName();
                    break;
                }
            }
        }
        final String mateFinal = downedMate;
        get(player).ifPresent(data -> ModNetwork.sendToPlayer(player, new SyncPlayerRolePacket(
                data.getRole(),
                data.getOxygen(),
                data.isTethered(),
                data.getTetherPos(),
                data.isWinching(),
                data.isSonarHudEnabled(),
                data.getSkyShieldTicks(),
                data.isDowned(),
                mateFinal
        )));
    }

    public static class Provider implements ICapabilitySerializable<CompoundTag> {
        private final PlayerRoleData backend = new PlayerRoleData();
        private final LazyOptional<IPlayerRoleData> optional = LazyOptional.of(() -> backend);

        @Override
        public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            return INSTANCE.orEmpty(cap, optional);
        }

        @Override
        public CompoundTag serializeNBT() {
            return backend.serializeNBT();
        }

        @Override
        public void deserializeNBT(CompoundTag nbt) {
            backend.deserializeNBT(nbt);
        }

        public void invalidate() {
            optional.invalidate();
        }
    }
}
