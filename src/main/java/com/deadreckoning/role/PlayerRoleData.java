package com.deadreckoning.role;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class PlayerRoleData implements IPlayerRoleData {
    private static final String TAG_ROLE = "Role";
    private static final String TAG_OXYGEN = "Oxygen";
    private static final String TAG_TETHERED = "Tethered";
    private static final String TAG_TETHER_X = "TetherX";
    private static final String TAG_TETHER_Y = "TetherY";
    private static final String TAG_TETHER_Z = "TetherZ";
    private static final String TAG_TETHER_DIM = "TetherDim";
    private static final String TAG_WINCHING = "Winching";
    private static final String TAG_WINCH_TICKS = "WinchTicks";
    private static final String TAG_SONAR_HUD = "SonarHudEnabled";
    private static final String TAG_HAS_SONAR_POS = "HasLinkedSonarPos";
    private static final String TAG_SONAR_X = "SonarX";
    private static final String TAG_SONAR_Y = "SonarY";
    private static final String TAG_SONAR_Z = "SonarZ";
    private static final String TAG_SKY_SHIELD = "SkyShieldTicks";
    private static final String TAG_DOWNED = "Downed";

    private PlayerRole role = PlayerRole.NONE;
    private float oxygen = 100.0F;
    private boolean tethered = false;
    @Nullable
    private BlockPos tetherPos = null;
    @Nullable
    private ResourceKey<Level> tetherDimension = null;
    private boolean winching = false;
    private int winchTicksRemaining = 0;
    private boolean sonarHudEnabled = false;
    @Nullable
    private BlockPos linkedSonarPos = null;
    private int skyShieldTicks = 0;
    private boolean downed = false;

    // Transient server-side counters (do not need disk persistence)
    private int exposureTickCounter = 0;
    private int oxygenTickCounter = 0;
    private int suffocationTickCounter = 0;

    @Override
    public PlayerRole getRole() {
        return role;
    }

    @Override
    public void setRole(PlayerRole role) {
        this.role = role == null ? PlayerRole.NONE : role;
    }

    @Override
    public float getOxygen() {
        return oxygen;
    }

    @Override
    public void setOxygen(float oxygen) {
        this.oxygen = Mth.clamp(oxygen, 0.0F, 100.0F);
    }

    @Override
    public void addOxygen(float delta) {
        setOxygen(this.oxygen + delta);
    }

    @Override
    public boolean isTethered() {
        return tethered && tetherPos != null && tetherDimension != null;
    }

    @Override
    @Nullable
    public BlockPos getTetherPos() {
        return tetherPos;
    }

    @Override
    @Nullable
    public ResourceKey<Level> getTetherDimension() {
        return tetherDimension;
    }

    @Override
    public void attachTether(BlockPos pos, ResourceKey<Level> dimension) {
        this.tetherPos = pos.immutable();
        this.tetherDimension = dimension;
        this.tethered = true;
        this.winching = false;
        this.winchTicksRemaining = 0;
    }

    @Override
    public void detachTether() {
        this.tethered = false;
        this.tetherPos = null;
        this.tetherDimension = null;
        this.winching = false;
        this.winchTicksRemaining = 0;
    }

    @Override
    public boolean isWinching() {
        return winching && isTethered() && winchTicksRemaining > 0;
    }

    @Override
    public void setWinching(boolean winching) {
        this.winching = winching;
        if (!winching) {
            this.winchTicksRemaining = 0;
        }
    }

    @Override
    public int getWinchTicksRemaining() {
        return winchTicksRemaining;
    }

    @Override
    public void setWinchTicksRemaining(int ticks) {
        this.winchTicksRemaining = Math.max(0, ticks);
        if (this.winchTicksRemaining == 0) {
            this.winching = false;
        }
    }

    @Override
    public boolean isSonarHudEnabled() {
        return sonarHudEnabled;
    }

    @Override
    public void setSonarHudEnabled(boolean enabled) {
        this.sonarHudEnabled = enabled;
    }

    @Override
    @Nullable
    public BlockPos getLinkedSonarPos() {
        return linkedSonarPos;
    }

    @Override
    public void setLinkedSonarPos(@Nullable BlockPos pos) {
        this.linkedSonarPos = pos == null ? null : pos.immutable();
    }

    @Override
    public int getExposureTickCounter() {
        return exposureTickCounter;
    }

    @Override
    public void setExposureTickCounter(int ticks) {
        this.exposureTickCounter = Math.max(0, ticks);
    }

    @Override
    public int getOxygenTickCounter() {
        return oxygenTickCounter;
    }

    @Override
    public void setOxygenTickCounter(int ticks) {
        this.oxygenTickCounter = Math.max(0, ticks);
    }

    @Override
    public int getSuffocationTickCounter() {
        return suffocationTickCounter;
    }

    @Override
    public void setSuffocationTickCounter(int ticks) {
        this.suffocationTickCounter = Math.max(0, ticks);
    }

    @Override
    public int getSkyShieldTicks() {
        return skyShieldTicks;
    }

    @Override
    public void setSkyShieldTicks(int ticks) {
        this.skyShieldTicks = Math.max(0, ticks);
    }

    @Override
    public boolean isDowned() {
        return downed;
    }

    @Override
    public void setDowned(boolean downed) {
        this.downed = downed;
    }

    @Override
    public void copyFrom(IPlayerRoleData other, boolean wasDeath) {
        this.role = other.getRole();
        this.sonarHudEnabled = false;
        this.linkedSonarPos = other.getLinkedSonarPos();
        if (wasDeath) {
            this.oxygen = 100.0F;
            this.detachTether();
            this.exposureTickCounter = 0;
            this.oxygenTickCounter = 0;
            this.suffocationTickCounter = 0;
            this.skyShieldTicks = 0;
            this.downed = false;
        } else {
            this.oxygen = other.getOxygen();
            if (other.isTethered() && other.getTetherPos() != null && other.getTetherDimension() != null) {
                this.attachTether(other.getTetherPos(), other.getTetherDimension());
                this.winching = other.isWinching();
                this.winchTicksRemaining = other.getWinchTicksRemaining();
            } else {
                this.detachTether();
            }
            this.exposureTickCounter = other.getExposureTickCounter();
            this.oxygenTickCounter = other.getOxygenTickCounter();
            this.suffocationTickCounter = other.getSuffocationTickCounter();
            this.skyShieldTicks = other.getSkyShieldTicks();
            this.downed = other.isDowned();
        }
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG_ROLE, role.getId());
        tag.putFloat(TAG_OXYGEN, oxygen);
        tag.putBoolean(TAG_TETHERED, isTethered());
        if (isTethered() && tetherPos != null && tetherDimension != null) {
            tag.putInt(TAG_TETHER_X, tetherPos.getX());
            tag.putInt(TAG_TETHER_Y, tetherPos.getY());
            tag.putInt(TAG_TETHER_Z, tetherPos.getZ());
            tag.putString(TAG_TETHER_DIM, tetherDimension.location().toString());
        }
        tag.putBoolean(TAG_WINCHING, isWinching());
        tag.putInt(TAG_WINCH_TICKS, winchTicksRemaining);
        tag.putBoolean(TAG_SONAR_HUD, sonarHudEnabled);
        tag.putBoolean(TAG_HAS_SONAR_POS, linkedSonarPos != null);
        if (linkedSonarPos != null) {
            tag.putInt(TAG_SONAR_X, linkedSonarPos.getX());
            tag.putInt(TAG_SONAR_Y, linkedSonarPos.getY());
            tag.putInt(TAG_SONAR_Z, linkedSonarPos.getZ());
        }
        tag.putInt(TAG_SKY_SHIELD, skyShieldTicks);
        tag.putBoolean(TAG_DOWNED, downed);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        this.role = PlayerRole.fromId(tag.getString(TAG_ROLE));
        this.oxygen = tag.contains(TAG_OXYGEN) ? Mth.clamp(tag.getFloat(TAG_OXYGEN), 0.0F, 100.0F) : 100.0F;

        if (tag.getBoolean(TAG_TETHERED) && tag.contains(TAG_TETHER_DIM)) {
            ResourceLocation dimLoc = ResourceLocation.tryParse(tag.getString(TAG_TETHER_DIM));
            if (dimLoc != null) {
                this.tetherPos = new BlockPos(
                        tag.getInt(TAG_TETHER_X),
                        tag.getInt(TAG_TETHER_Y),
                        tag.getInt(TAG_TETHER_Z)
                );
                this.tetherDimension = ResourceKey.create(Registries.DIMENSION, dimLoc);
                this.tethered = true;
            } else {
                this.detachTether();
            }
        } else {
            this.detachTether();
        }

        this.winching = this.tethered && tag.getBoolean(TAG_WINCHING);
        this.winchTicksRemaining = this.winching ? Math.max(0, tag.getInt(TAG_WINCH_TICKS)) : 0;
        this.sonarHudEnabled = false;
        this.skyShieldTicks = Math.max(0, tag.getInt(TAG_SKY_SHIELD));
        this.downed = tag.getBoolean(TAG_DOWNED);

        if (tag.getBoolean(TAG_HAS_SONAR_POS)) {
            this.linkedSonarPos = new BlockPos(
                    tag.getInt(TAG_SONAR_X),
                    tag.getInt(TAG_SONAR_Y),
                    tag.getInt(TAG_SONAR_Z)
            );
        } else {
            this.linkedSonarPos = null;
        }
    }
}
