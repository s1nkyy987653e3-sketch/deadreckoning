package com.deadreckoning.world;

import com.deadreckoning.role.PlayerRole;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent server-side state storing Lobby settings, player role picks,
 * Armored Expedition Train (DR-1047) physics/switches, Void Wall delayed awakening,
 * active canyon signal gates, and legacy Walker Base fields.
 */
public class GameStateSavedData extends SavedData {
    public static final String DATA_NAME = "deadreckoning_game_state";
    public static final int DEFAULT_MAX_FUEL = 500;
    public static final int DEFAULT_START_FUEL = 350;

    public static final double[] WALL_SPEED_PRESETS = {0.35D, 0.65D, 1.10D, 1.75D};
    public static final String[] WALL_SPEED_LABELS = {"SLOW", "NORMAL", "FAST", "INSANE"};
    public static final int[] FUEL_OPTIONS = {200, 350, 500};

    // Match & Lobby state
    private boolean gameStarted = false;
    private boolean lobbyBuilt = false;
    private boolean wallArmedPendingMove = false;
    private int wallSpeedPreset = 1; // NORMAL
    private boolean pvpEnabled = false;
    private boolean switchesEnabled = true;
    private boolean trapsEnabled = true;
    private boolean rainEnabled = true;
    private int startFuel = DEFAULT_START_FUEL;
    private final Map<UUID, PlayerRole> lobbyRoles = new HashMap<>();

    // Expedition Train (DR-1047) state
    private boolean trainBuilt = false;
    @Nullable
    private BlockPos trainOrigin = null;
    private int throttle = 0;         // -1 (REV), 0 (N), 1..4 (FWD)
    private int brake = 1;            // 0..4 (start with gentle parking brake engaged)
    private float velocityBps = 0.0F;
    private float tractionKn = 0.0F;
    private float brakeBar = 8.4F;
    private float moveAccumulator = 0.0F;
    private float fuelBurnAccumulator = 0.0F;
    private boolean headlightsOn = true;
    private boolean cabLightOn = true;
    private boolean wiperOn = true;
    private boolean doorsOpen = false;
    private int sanderTicks = 0;
    private int hornTicks = 0;
    private int radarPingTicks = 0;
    private final List<Integer> closedGateXs = new ArrayList<>();

    // Shared fuel / distance / legacy walker fields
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
    private int nextPoiSectorX = 56;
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
        GameStateSavedData d = new GameStateSavedData();
        d.gameStarted = tag.getBoolean("GameStarted");
        d.lobbyBuilt = tag.getBoolean("LobbyBuilt");
        d.wallArmedPendingMove = tag.getBoolean("WallArmed");
        d.wallSpeedPreset = tag.contains("WallSpeedPreset") ? Mth.clamp(tag.getInt("WallSpeedPreset"), 0, 3) : 1;
        d.pvpEnabled = tag.getBoolean("PvpEnabled");
        d.switchesEnabled = !tag.contains("SwitchesEnabled") || tag.getBoolean("SwitchesEnabled");
        d.trapsEnabled = !tag.contains("TrapsEnabled") || tag.getBoolean("TrapsEnabled");
        d.rainEnabled = !tag.contains("RainEnabled") || tag.getBoolean("RainEnabled");
        d.startFuel = tag.contains("StartFuel") ? Mth.clamp(tag.getInt("StartFuel"), 100, DEFAULT_MAX_FUEL) : DEFAULT_START_FUEL;

        ListTag roleList = tag.getList("LobbyRoles", Tag.TAG_COMPOUND);
        for (int i = 0; i < roleList.size(); i++) {
            CompoundTag rt = roleList.getCompound(i);
            if (rt.hasUUID("Uuid")) {
                d.lobbyRoles.put(rt.getUUID("Uuid"), PlayerRole.fromId(rt.getString("Role")));
            }
        }

        d.trainBuilt = tag.getBoolean("TrainBuilt");
        if (d.trainBuilt) {
            d.trainOrigin = new BlockPos(tag.getInt("TrainX"), tag.getInt("TrainY"), tag.getInt("TrainZ"));
        }
        d.throttle = Mth.clamp(tag.getInt("Throttle"), -1, 4);
        d.brake = tag.contains("Brake") ? Mth.clamp(tag.getInt("Brake"), 0, 4) : 1;
        d.velocityBps = tag.getFloat("VelocityBps");
        d.tractionKn = tag.getFloat("TractionKn");
        d.brakeBar = tag.contains("BrakeBar") ? tag.getFloat("BrakeBar") : 8.4F;
        d.moveAccumulator = tag.getFloat("MoveAccum");
        d.fuelBurnAccumulator = tag.getFloat("FuelBurnAccum");
        d.headlightsOn = !tag.contains("HeadlightsOn") || tag.getBoolean("HeadlightsOn");
        d.cabLightOn = !tag.contains("CabLightOn") || tag.getBoolean("CabLightOn");
        d.wiperOn = !tag.contains("WiperOn") || tag.getBoolean("WiperOn");
        d.doorsOpen = tag.getBoolean("DoorsOpen");
        d.sanderTicks = tag.getInt("SanderTicks");
        d.hornTicks = tag.getInt("HornTicks");
        d.radarPingTicks = tag.getInt("RadarPingTicks");

        int[] gates = tag.getIntArray("ClosedGates");
        for (int gx : gates) {
            d.closedGateXs.add(gx);
        }

        d.walkerBuilt = tag.getBoolean("WalkerBuilt");
        if (d.walkerBuilt) {
            d.walkerOrigin = new BlockPos(tag.getInt("WalkerX"), tag.getInt("WalkerY"), tag.getInt("WalkerZ"));
        }
        d.walkerMaxFuel = tag.contains("WalkerMaxFuel") ? Math.max(200, tag.getInt("WalkerMaxFuel")) : DEFAULT_MAX_FUEL;
        d.walkerFuel = tag.contains("WalkerFuel") ? Mth.clamp(tag.getInt("WalkerFuel"), 0, d.walkerMaxFuel) : DEFAULT_START_FUEL;
        d.autoDriveEnabled = tag.getBoolean("AutoDrive");
        d.lastMoveGameTime = tag.getLong("LastMoveTick");
        d.startX = tag.getInt("StartX");
        d.corridorZ = tag.getInt("CorridorZ");
        d.distanceTraveled = Math.max(0, tag.getInt("DistanceTraveled"));
        d.nextPoiSectorX = tag.contains("NextPoiSectorX") ? tag.getInt("NextPoiSectorX") : 56;
        d.poiSectorIndex = Math.max(0, tag.getInt("PoiSectorIndex"));
        d.poiGenerationEnabled = tag.getBoolean("PoiGenEnabled");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("GameStarted", gameStarted);
        tag.putBoolean("LobbyBuilt", lobbyBuilt);
        tag.putBoolean("WallArmed", wallArmedPendingMove);
        tag.putInt("WallSpeedPreset", wallSpeedPreset);
        tag.putBoolean("PvpEnabled", pvpEnabled);
        tag.putBoolean("SwitchesEnabled", switchesEnabled);
        tag.putBoolean("TrapsEnabled", trapsEnabled);
        tag.putBoolean("RainEnabled", rainEnabled);
        tag.putInt("StartFuel", startFuel);

        ListTag roleList = new ListTag();
        for (Map.Entry<UUID, PlayerRole> e : lobbyRoles.entrySet()) {
            CompoundTag rt = new CompoundTag();
            rt.putUUID("Uuid", e.getKey());
            rt.putString("Role", e.getValue().getId());
            roleList.add(rt);
        }
        tag.put("LobbyRoles", roleList);

        tag.putBoolean("TrainBuilt", trainBuilt && trainOrigin != null);
        if (trainBuilt && trainOrigin != null) {
            tag.putInt("TrainX", trainOrigin.getX());
            tag.putInt("TrainY", trainOrigin.getY());
            tag.putInt("TrainZ", trainOrigin.getZ());
        }
        tag.putInt("Throttle", throttle);
        tag.putInt("Brake", brake);
        tag.putFloat("VelocityBps", velocityBps);
        tag.putFloat("TractionKn", tractionKn);
        tag.putFloat("BrakeBar", brakeBar);
        tag.putFloat("MoveAccum", moveAccumulator);
        tag.putFloat("FuelBurnAccum", fuelBurnAccumulator);
        tag.putBoolean("HeadlightsOn", headlightsOn);
        tag.putBoolean("CabLightOn", cabLightOn);
        tag.putBoolean("WiperOn", wiperOn);
        tag.putBoolean("DoorsOpen", doorsOpen);
        tag.putInt("SanderTicks", sanderTicks);
        tag.putInt("HornTicks", hornTicks);
        tag.putInt("RadarPingTicks", radarPingTicks);

        int[] gates = new int[closedGateXs.size()];
        for (int i = 0; i < closedGateXs.size(); i++) {
            gates[i] = closedGateXs.get(i);
        }
        tag.putIntArray("ClosedGates", gates);

        tag.putBoolean("WalkerBuilt", walkerBuilt && walkerOrigin != null);
        if (walkerBuilt && walkerOrigin != null) {
            tag.putInt("WalkerX", walkerOrigin.getX());
            tag.putInt("WalkerY", walkerOrigin.getY());
            tag.putInt("WalkerZ", walkerOrigin.getZ());
        }
        tag.putInt("WalkerFuel", walkerFuel);
        tag.putInt("WalkerMaxFuel", walkerMaxFuel);
        tag.putBoolean("AutoDrive", autoDriveEnabled);
        tag.putLong("LastMoveTick", lastMoveGameTime);
        tag.putInt("StartX", startX);
        tag.putInt("CorridorZ", corridorZ);
        tag.putInt("DistanceTraveled", distanceTraveled);
        tag.putInt("NextPoiSectorX", nextPoiSectorX);
        tag.putInt("PoiSectorIndex", poiSectorIndex);
        tag.putBoolean("PoiGenEnabled", poiGenerationEnabled);
        return tag;
    }

    // ── Lobby & Match Controls ──────────────────────────────────────────────────
    public boolean isGameStarted() { return gameStarted; }
    public void setGameStarted(boolean started) { this.gameStarted = started; setDirty(); }

    public boolean isLobbyBuilt() { return lobbyBuilt; }
    public void setLobbyBuilt(boolean built) { this.lobbyBuilt = built; setDirty(); }

    public boolean isWallArmedPendingMove() { return wallArmedPendingMove; }
    public void setWallArmedPendingMove(boolean armed) { this.wallArmedPendingMove = armed; setDirty(); }

    public int getWallSpeedPreset() { return wallSpeedPreset; }
    public void setWallSpeedPreset(int preset) {
        this.wallSpeedPreset = Mth.clamp(preset, 0, WALL_SPEED_PRESETS.length - 1);
        setDirty();
    }
    public double getWallSpeedBpsFromPreset() {
        return WALL_SPEED_PRESETS[Mth.clamp(wallSpeedPreset, 0, WALL_SPEED_PRESETS.length - 1)];
    }

    public boolean isPvpEnabled() { return pvpEnabled; }
    public void setPvpEnabled(boolean enabled) { this.pvpEnabled = enabled; setDirty(); }

    public boolean isSwitchesEnabled() { return switchesEnabled; }
    public void setSwitchesEnabled(boolean enabled) { this.switchesEnabled = enabled; setDirty(); }

    public boolean isTrapsEnabled() { return trapsEnabled; }
    public void setTrapsEnabled(boolean enabled) { this.trapsEnabled = enabled; setDirty(); }

    public boolean isRainEnabled() { return rainEnabled; }
    public void setRainEnabled(boolean enabled) { this.rainEnabled = enabled; setDirty(); }

    public int getStartFuel() { return startFuel; }
    public void cycleStartFuel() {
        for (int i = 0; i < FUEL_OPTIONS.length; i++) {
            if (FUEL_OPTIONS[i] == startFuel) {
                startFuel = FUEL_OPTIONS[(i + 1) % FUEL_OPTIONS.length];
                setDirty();
                return;
            }
        }
        startFuel = FUEL_OPTIONS[1];
        setDirty();
    }

    public PlayerRole getLobbyRole(UUID uuid) {
        return lobbyRoles.getOrDefault(uuid, PlayerRole.NONE);
    }

    public void setLobbyRole(UUID uuid, PlayerRole role) {
        if (role == PlayerRole.NONE) {
            lobbyRoles.remove(uuid);
        } else {
            lobbyRoles.put(uuid, role);
        }
        setDirty();
    }

    // ── Train State ─────────────────────────────────────────────────────────────
    public void initializeTrainRun(BlockPos origin) {
        this.gameStarted = true;
        this.trainBuilt = true;
        this.trainOrigin = origin.immutable();
        this.walkerBuilt = false;
        this.walkerOrigin = null;
        this.wallArmedPendingMove = true; // Awakens ONLY when Dispatcher starts moving the train!
        this.throttle = 0;
        this.brake = 0;
        this.velocityBps = 0.0F;
        this.tractionKn = 0.0F;
        this.brakeBar = 8.6F;
        this.moveAccumulator = 0.0F;
        this.fuelBurnAccumulator = 0.0F;
        this.headlightsOn = true;
        this.cabLightOn = true;
        this.wiperOn = this.rainEnabled;
        this.doorsOpen = false;
        this.sanderTicks = 0;
        this.hornTicks = 0;
        this.radarPingTicks = 0;
        this.closedGateXs.clear();

        this.walkerMaxFuel = DEFAULT_MAX_FUEL;
        this.walkerFuel = Mth.clamp(this.startFuel, 50, DEFAULT_MAX_FUEL);
        this.autoDriveEnabled = false;
        this.startX = origin.getX();
        this.corridorZ = origin.getZ();
        this.distanceTraveled = 0;
        this.nextPoiSectorX = origin.getX() + 56;
        this.poiSectorIndex = 0;
        this.poiGenerationEnabled = true;
        setDirty();
    }

    public void resetToLobby() {
        this.gameStarted = false;
        this.wallArmedPendingMove = false;
        this.throttle = 0;
        this.brake = 1;
        this.velocityBps = 0.0F;
        this.tractionKn = 0.0F;
        this.moveAccumulator = 0.0F;
        this.autoDriveEnabled = false;
        setDirty();
    }

    public boolean isTrainBuilt() { return trainBuilt && trainOrigin != null; }
    @Nullable
    public BlockPos getTrainOrigin() { return trainOrigin; }
    public void setTrainOrigin(BlockPos origin) {
        this.trainOrigin = origin.immutable();
        this.trainBuilt = true;
        setDirty();
    }

    public int getThrottle() { return throttle; }
    public void setThrottle(int throttle) { this.throttle = Mth.clamp(throttle, -1, 4); setDirty(); }

    public int getBrake() { return brake; }
    public void setBrake(int brake) { this.brake = Mth.clamp(brake, 0, 4); setDirty(); }

    public float getVelocityBps() { return velocityBps; }
    public void setVelocityBps(float v) { this.velocityBps = v; }

    public float getTractionKn() { return tractionKn; }
    public void setTractionKn(float t) { this.tractionKn = t; }

    public float getBrakeBar() { return brakeBar; }
    public void setBrakeBar(float b) { this.brakeBar = b; }

    public float getMoveAccumulator() { return moveAccumulator; }
    public void setMoveAccumulator(float a) { this.moveAccumulator = a; }

    public float getFuelBurnAccumulator() { return fuelBurnAccumulator; }
    public void setFuelBurnAccumulator(float a) { this.fuelBurnAccumulator = a; }

    public boolean isHeadlightsOn() { return headlightsOn; }
    public void setHeadlightsOn(boolean on) { this.headlightsOn = on; setDirty(); }

    public boolean isCabLightOn() { return cabLightOn; }
    public void setCabLightOn(boolean on) { this.cabLightOn = on; setDirty(); }

    public boolean isWiperOn() { return wiperOn; }
    public void setWiperOn(boolean on) { this.wiperOn = on; setDirty(); }

    public boolean isDoorsOpen() { return doorsOpen; }
    public void setDoorsOpen(boolean open) { this.doorsOpen = open; setDirty(); }

    public int getSanderTicks() { return sanderTicks; }
    public void setSanderTicks(int ticks) { this.sanderTicks = Math.max(0, ticks); }

    public int getHornTicks() { return hornTicks; }
    public void setHornTicks(int ticks) { this.hornTicks = Math.max(0, ticks); }

    public int getRadarPingTicks() { return radarPingTicks; }
    public void setRadarPingTicks(int ticks) { this.radarPingTicks = Math.max(0, ticks); }

    public void registerClosedGate(int gateX) {
        if (!closedGateXs.contains(gateX)) {
            closedGateXs.add(gateX);
            setDirty();
        }
    }

    public void clearGateAt(int gateX) {
        if (closedGateXs.removeIf(x -> Math.abs(x - gateX) <= 6)) {
            setDirty();
        }
    }

    public int findNearestClosedGateAhead(int noseX) {
        int best = Integer.MAX_VALUE;
        for (int gx : closedGateXs) {
            if (gx >= noseX - 1 && gx < best) {
                best = gx;
            }
        }
        return best == Integer.MAX_VALUE ? -1 : best;
    }

    // ── Shared / Legacy Walker Methods ──────────────────────────────────────────
    public boolean isWalkerBuilt() { return walkerBuilt && walkerOrigin != null; }
    @Nullable
    public BlockPos getWalkerOrigin() { return walkerOrigin; }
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

    public int getWalkerFuel() { return walkerFuel; }
    public int getWalkerMaxFuel() { return walkerMaxFuel; }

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

    public boolean isAutoDriveEnabled() { return autoDriveEnabled; }
    public void setAutoDriveEnabled(boolean enabled) { this.autoDriveEnabled = enabled; setDirty(); }

    public long getLastMoveGameTime() { return lastMoveGameTime; }
    public void setLastMoveGameTime(long gameTime) { this.lastMoveGameTime = gameTime; setDirty(); }

    public int getStartX() { return startX; }
    public int getCorridorZ() { return corridorZ; }
    public void setCorridorZ(int z) { this.corridorZ = z; setDirty(); }

    public int getDistanceTraveled() { return distanceTraveled; }
    public void updateDistanceFromOriginX(int currentX) {
        int netEast = currentX - this.startX;
        if (netEast > this.distanceTraveled) {
            this.distanceTraveled = netEast;
            setDirty();
        }
    }

    public boolean isPoiGenerationEnabled() { return poiGenerationEnabled; }
    public void enablePoiGenerationFrom(int originX, int originZ) {
        this.poiGenerationEnabled = true;
        this.nextPoiSectorX = originX + 36;
        this.corridorZ = originZ;
        this.poiSectorIndex = 0;
        setDirty();
    }

    public int getNextPoiSectorX() { return nextPoiSectorX; }
    public int getPoiSectorIndex() { return poiSectorIndex; }
    public void advancePoiSector(int stepX) {
        this.nextPoiSectorX += stepX;
        this.poiSectorIndex++;
        setDirty();
    }
}
