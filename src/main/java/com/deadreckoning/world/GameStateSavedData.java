package com.deadreckoning.world;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

public class GameStateSavedData extends SavedData {
    public static final String DATA_NAME = "deadreckoning_game_state";
    public static final int DEFAULT_MAX_FUEL = 320;
    public static final int DEFAULT_START_FUEL = 120;

    private static final String TAG_GAME_STARTED = "GameStarted";
    private static final String TAG_WALKER_BUILT = "WalkerBuilt";
    private static final String TAG_WALKER_X = "WalkerX";
    private static final String TAG_WALKER_Y = "WalkerY";
    private static final String TAG_WALKER_Z = "WalkerZ";
    private static final String TAG_WALKER_FUEL = "WalkerFuel";
    private static final String TAG_WALKER_MAX_FUEL = "WalkerMaxFuel";
    private static final String TAG_AUTO_DRIVE = "AutoDrive";
    private static final String TAG_LAST_MOVE_TICK = "LastMoveTick";
    private static final String TAG_START_X = "StartX";
    private static final String TAG_CORRIDOR_Z = "CorridorZ";
    private static final String TAG_DISTANCE_TRAVELED = "DistanceTraveled";
    private static final String TAG_NEXT_POI_X = "NextPoiSectorX";
    private static final String TAG_POI_INDEX = "PoiSectorIndex";
    private static final String TAG_POI_ENABLED = "PoiGenEnabled";

    private boolean gameStarted = false;
    private boolean walkerBuilt = false;
    @Nullable
    private BlockPos walkerOrigin = null;
    private int walkerFuel = DEFAULT_START_FUEL;
    private int walkerMaxFuel = DEFAULT_MAX_FUEL;
    private boolean autoDriveEnabled = false;
    private long lastMoveGameTime = 0L;
    private int startX = 0;
    private int corridorZ = 0;
    private int distanceTraveled = 0;
    private int nextPoiSectorX = 40;
    private int poiSectorIndex = 0;
    private boolean poiGenerationEnabled = false;

    public GameStateSavedData() {
    }

    public static GameStateSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                GameStateSavedData::load,
                GameStateSavedData::new,
                DATA_NAME
        );
    }

    public static GameStateSavedData load(CompoundTag tag) {
        GameStateSavedData data = new GameStateSavedData();
        data.gameStarted = tag.getBoolean(TAG_GAME_STARTED);
        data.walkerBuilt = tag.getBoolean(TAG_WALKER_BUILT);
        if (data.walkerBuilt) {
            data.walkerOrigin = new BlockPos(
                    tag.getInt(TAG_WALKER_X),
                    tag.getInt(TAG_WALKER_Y),
                    tag.getInt(TAG_WALKER_Z)
            );
        }
        data.walkerMaxFuel = tag.contains(TAG_WALKER_MAX_FUEL)
                ? Math.max(64, tag.getInt(TAG_WALKER_MAX_FUEL))
                : DEFAULT_MAX_FUEL;
        data.walkerFuel = tag.contains(TAG_WALKER_FUEL)
                ? Mth.clamp(tag.getInt(TAG_WALKER_FUEL), 0, data.walkerMaxFuel)
                : DEFAULT_START_FUEL;
        data.autoDriveEnabled = tag.getBoolean(TAG_AUTO_DRIVE);
        data.lastMoveGameTime = tag.getLong(TAG_LAST_MOVE_TICK);
        data.startX = tag.getInt(TAG_START_X);
        data.corridorZ = tag.getInt(TAG_CORRIDOR_Z);
        data.distanceTraveled = Math.max(0, tag.getInt(TAG_DISTANCE_TRAVELED));
        data.nextPoiSectorX = tag.contains(TAG_NEXT_POI_X) ? tag.getInt(TAG_NEXT_POI_X) : 40;
        data.poiSectorIndex = Math.max(0, tag.getInt(TAG_POI_INDEX));
        data.poiGenerationEnabled = tag.getBoolean(TAG_POI_ENABLED);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean(TAG_GAME_STARTED, gameStarted);
        tag.putBoolean(TAG_WALKER_BUILT, walkerBuilt && walkerOrigin != null);
        if (walkerBuilt && walkerOrigin != null) {
            tag.putInt(TAG_WALKER_X, walkerOrigin.getX());
            tag.putInt(TAG_WALKER_Y, walkerOrigin.getY());
            tag.putInt(TAG_WALKER_Z, walkerOrigin.getZ());
        }
        tag.putInt(TAG_WALKER_FUEL, walkerFuel);
        tag.putInt(TAG_WALKER_MAX_FUEL, walkerMaxFuel);
        tag.putBoolean(TAG_AUTO_DRIVE, autoDriveEnabled);
        tag.putLong(TAG_LAST_MOVE_TICK, lastMoveGameTime);
        tag.putInt(TAG_START_X, startX);
        tag.putInt(TAG_CORRIDOR_Z, corridorZ);
        tag.putInt(TAG_DISTANCE_TRAVELED, distanceTraveled);
        tag.putInt(TAG_NEXT_POI_X, nextPoiSectorX);
        tag.putInt(TAG_POI_INDEX, poiSectorIndex);
        tag.putBoolean(TAG_POI_ENABLED, poiGenerationEnabled);
        return tag;
    }

    public boolean isGameStarted() {
        return gameStarted;
    }

    public void setGameStarted(boolean started) {
        this.gameStarted = started;
        setDirty();
    }

    public boolean isWalkerBuilt() {
        return walkerBuilt && walkerOrigin != null;
    }

    @Nullable
    public BlockPos getWalkerOrigin() {
        return walkerOrigin;
    }

    public void setWalkerOrigin(BlockPos origin) {
        this.walkerOrigin = origin.immutable();
        this.walkerBuilt = true;
        setDirty();
    }

    public void initializeRun(BlockPos origin, int initialFuel) {
        this.gameStarted = true;
        this.walkerBuilt = true;
        this.walkerOrigin = origin.immutable();
        this.walkerFuel = Mth.clamp(initialFuel, 0, this.walkerMaxFuel);
        this.autoDriveEnabled = false;
        this.startX = origin.getX();
        this.corridorZ = origin.getZ();
        this.distanceTraveled = 0;
        this.nextPoiSectorX = origin.getX() + 36;
        this.poiSectorIndex = 0;
        this.poiGenerationEnabled = true;
        setDirty();
    }

    public int getWalkerFuel() {
        return walkerFuel;
    }

    public int getWalkerMaxFuel() {
        return walkerMaxFuel;
    }

    public int addFuel(int amount) {
        int before = this.walkerFuel;
        this.walkerFuel = Mth.clamp(this.walkerFuel + amount, 0, this.walkerMaxFuel);
        if (this.walkerFuel != before) {
            setDirty();
        }
        return this.walkerFuel - before;
    }

    public boolean consumeFuel(int amount) {
        if (amount <= 0) {
            return true;
        }
        if (this.walkerFuel < amount) {
            return false;
        }
        this.walkerFuel -= amount;
        setDirty();
        return true;
    }

    public boolean isAutoDriveEnabled() {
        return autoDriveEnabled;
    }

    public void setAutoDriveEnabled(boolean enabled) {
        this.autoDriveEnabled = enabled;
        setDirty();
    }

    public long getLastMoveGameTime() {
        return lastMoveGameTime;
    }

    public void setLastMoveGameTime(long gameTime) {
        this.lastMoveGameTime = gameTime;
        setDirty();
    }

    public int getStartX() {
        return startX;
    }

    public int getCorridorZ() {
        return corridorZ;
    }

    public void setCorridorZ(int z) {
        this.corridorZ = z;
        setDirty();
    }

    public int getDistanceTraveled() {
        return distanceTraveled;
    }

    public void updateDistanceFromOriginX(int currentX) {
        int netEast = currentX - this.startX;
        if (netEast > this.distanceTraveled) {
            this.distanceTraveled = netEast;
            setDirty();
        }
    }

    public boolean isPoiGenerationEnabled() {
        return poiGenerationEnabled;
    }

    public void enablePoiGenerationFrom(int originX, int originZ) {
        this.poiGenerationEnabled = true;
        this.nextPoiSectorX = originX + 36;
        this.corridorZ = originZ;
        this.poiSectorIndex = 0;
        setDirty();
    }

    public int getNextPoiSectorX() {
        return nextPoiSectorX;
    }

    public int getPoiSectorIndex() {
        return poiSectorIndex;
    }

    public void advancePoiSector(int stepX) {
        this.nextPoiSectorX += stepX;
        this.poiSectorIndex++;
        setDirty();
    }
}
