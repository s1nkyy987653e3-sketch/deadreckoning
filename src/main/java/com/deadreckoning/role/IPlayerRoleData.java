package com.deadreckoning.role;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public interface IPlayerRoleData {
    PlayerRole getRole();

    void setRole(PlayerRole role);

    float getOxygen();

    void setOxygen(float oxygen);

    void addOxygen(float delta);

    boolean isTethered();

    @Nullable
    BlockPos getTetherPos();

    @Nullable
    ResourceKey<Level> getTetherDimension();

    void attachTether(BlockPos pos, ResourceKey<Level> dimension);

    void detachTether();

    boolean isWinching();

    void setWinching(boolean winching);

    int getWinchTicksRemaining();

    void setWinchTicksRemaining(int ticks);

    boolean isSonarHudEnabled();

    void setSonarHudEnabled(boolean enabled);

    @Nullable
    BlockPos getLinkedSonarPos();

    void setLinkedSonarPos(@Nullable BlockPos pos);

    int getExposureTickCounter();

    void setExposureTickCounter(int ticks);

    int getOxygenTickCounter();

    void setOxygenTickCounter(int ticks);

    int getSuffocationTickCounter();

    void setSuffocationTickCounter(int ticks);

    int getSkyShieldTicks();

    void setSkyShieldTicks(int ticks);

    boolean isDowned();

    void setDowned(boolean downed);

    void copyFrom(IPlayerRoleData other, boolean wasDeath);

    CompoundTag serializeNBT();

    void deserializeNBT(CompoundTag tag);
}
