package com.deadreckoning.wall;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

public class VoidWallSavedData extends SavedData {
    public static final String DATA_NAME = "deadreckoning_void_wall";
    public static final double DEFAULT_SPEED_BPS = 0.5D;
    public static final double DEFAULT_START_OFFSET_X = -100.0D;

    private static final String TAG_ACTIVE = "Active";
    private static final String TAG_INITIALIZED = "Initialized";
    private static final String TAG_WALL_X = "WallX";
    private static final String TAG_SPEED_BPS = "SpeedBlocksPerSecond";

    private boolean active = false;
    private boolean initialized = false;
    private double wallX = DEFAULT_START_OFFSET_X;
    private double speedBlocksPerSecond = DEFAULT_SPEED_BPS;

    public VoidWallSavedData() {
    }

    public static VoidWallSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                VoidWallSavedData::load,
                VoidWallSavedData::new,
                DATA_NAME
        );
    }

    public static VoidWallSavedData load(CompoundTag tag) {
        VoidWallSavedData data = new VoidWallSavedData();
        data.active = tag.getBoolean(TAG_ACTIVE);
        data.initialized = tag.getBoolean(TAG_INITIALIZED);
        data.wallX = tag.contains(TAG_WALL_X) ? tag.getDouble(TAG_WALL_X) : DEFAULT_START_OFFSET_X;
        data.speedBlocksPerSecond = tag.contains(TAG_SPEED_BPS)
                ? Math.max(0.0D, tag.getDouble(TAG_SPEED_BPS))
                : DEFAULT_SPEED_BPS;
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean(TAG_ACTIVE, active);
        tag.putBoolean(TAG_INITIALIZED, initialized);
        tag.putDouble(TAG_WALL_X, wallX);
        tag.putDouble(TAG_SPEED_BPS, speedBlocksPerSecond);
        return tag;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isInitialized() {
        return initialized;
    }

    public double getWallX() {
        return wallX;
    }

    public double getSpeedBlocksPerSecond() {
        return speedBlocksPerSecond;
    }

    public double getSpeedBlocksPerTick() {
        return speedBlocksPerSecond / 20.0D;
    }

    public void startAt(double startX) {
        this.wallX = startX;
        this.initialized = true;
        this.active = true;
        setDirty();
    }

    public void resume() {
        this.initialized = true;
        this.active = true;
        setDirty();
    }

    public void stop() {
        this.active = false;
        setDirty();
    }

    public void resetTo(double startX) {
        this.wallX = startX;
        this.initialized = true;
        this.active = false;
        setDirty();
    }

    public void setSpeedBlocksPerSecond(double blocksPerSecond) {
        this.speedBlocksPerSecond = Math.max(0.0D, Math.min(50.0D, blocksPerSecond));
        setDirty();
    }

    public void advance(double deltaX, boolean markDirtyNow) {
        this.wallX += deltaX;
        if (markDirtyNow) {
            setDirty();
        }
    }
}
