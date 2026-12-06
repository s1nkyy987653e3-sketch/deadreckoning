package com.deadreckoning.world;

import com.deadreckoning.item.LoreCassetteItem;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.train.RepairNodeType;
import com.deadreckoning.train.TrainUpgradeType;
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
 * Armored Expedition Train (DR-1047) continuous contraption snapshot & physics,
 * subsystem repair health, 5 persistent upgrades, canyon anomalies, lore cassette playback,
 * Void Wall delayed awakening, active signal gates, and legacy Walker Base fields.
 */
public class GameStateSavedData extends SavedData {
    public static final String DATA_NAME = "deadreckoning_game_state";
    public static final int DEFAULT_MAX_FUEL = 500;
    public static final int DEFAULT_START_FUEL = 350;

    public static final double[] WALL_SPEED_PRESETS = {0.40D, 0.65D, 0.90D, 1.30D, 1.80D};
    public static final String[] WALL_SPEED_LABELS = {"ОЧ.МЕДЛ", "МЕДЛ", "НОРМА", "БЫСТРО", "АД"};
    public static final int[] FUEL_OPTIONS = {100, 150, 200, 250, 300, 350, 400, 450, 500};
    public static final float[] MOB_STAT_PRESETS = {0.60F, 0.80F, 1.00F, 1.35F, 1.75F};
    public static final String[] MOB_STAT_LABELS = {"60%", "80%", "100%", "135%", "175%"};
    public static final float[] LOOT_MULT_PRESETS = {0.65F, 0.90F, 1.20F, 1.60F, 2.20F};
    public static final String[] LOOT_MULT_LABELS = {"0.65×", "0.9×", "1.2×", "1.6×", "2.2×"};
    public static final int MIN_TARGET_DISTANCE = 1000;
    public static final int MAX_TARGET_DISTANCE = 10000;
    public static final int TARGET_DISTANCE_STEP = 500;

    // Match & Lobby state
    private boolean gameStarted = false;
    private boolean lobbyBuilt = false;
    private boolean wallArmedPendingMove = false;
    private int wallSpeedPreset = 2; // 0.90 m/s tense survival default
    private ExpeditionDifficulty difficulty = ExpeditionDifficulty.NORMAL;
    private PendingExpeditionConfig.AnomalyPreset anomalyPreset = PendingExpeditionConfig.AnomalyPreset.STANDARD;
    private boolean soloMode = false;
    private boolean pvpEnabled = false;
    private boolean switchesEnabled = true;
    private boolean trapsEnabled = true;
    private boolean rainEnabled = true;
    private boolean dungeonsEnabled = true;
    private boolean dispatcherRadiationEnabled = true;
    private boolean infiniteMode = true;
    private int targetDistanceMeters = 3000;
    private int mobStatPreset = 2; // 100% (of rebalanced lower base stats)
    private int lootMultPreset = 1; // 1.0×
    private StarterKitPreset dispatcherKit = StarterKitPreset.STANDARD;
    private StarterKitPreset diverKit = StarterKitPreset.STANDARD;
    private int runSeedOffset = 0;
    private int nextDungeonId = 1;
    private int lastMaxDistanceX = 0;
    private boolean victoryReached = false;
    private boolean finishTerminalBuilt = false;
    private int startFuel = ExpeditionDifficulty.NORMAL.getStartFuel();
    private final Map<UUID, PlayerRole> lobbyRoles = new HashMap<>();

    // Optional Valkyrien Skies 2 persistent ship tracking
    private long vsShipId = -1L;
    @Nullable
    private BlockPos vsShipOrigin = null;
    private double vsComOffX = 0.0D;
    private double vsComOffY = 0.0D;
    private double vsComOffZ = 0.0D;

    // Expedition Train (DR-1047) state
    private boolean trainBuilt = false;
    @Nullable
    private BlockPos trainOrigin = null;
    private boolean trainAssembled = false;
    @Nullable
    private UUID trainEntityUuid = null;
    private double exactTrainX = 0.0D;
    private ListTag savedTrainBlocks = new ListTag();

    private int throttle = 0;         // -1 (REV), 0 (N), 1..4 (FWD)
    private int brake = 1;            // 0..4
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
    private int stopHoldTicks = 0;
    private final List<Integer> closedGateXs = new ArrayList<>();

    // v2.2 Subsystem Repair Integrity (0..100%)
    private int boilerHp = 100;
    private int brakesHp = 100;
    private int sonarHp = 100;
    private float boilerWearAcc = 0.0F;
    private float brakesWearAcc = 0.0F;
    private float sonarWearAcc = 0.0F;
    private int latchedTickCount = 0;

    // v2.2 Persistent Train Upgrades (Lv 0..3)
    private final int[] upgradeLevels = new int[5];

    // v2.2 Weather / Anomaly Events
    private CanyonAnomalyType anomalyType = CanyonAnomalyType.NONE;
    private int anomalyTicksRemaining = 0;
    private int anomalyCooldownTicks = 110 * 20;

    // v2.2 3D Cassette Deck Playback State
    private int loadedCassetteId = 0; // 0 = empty, 1..4 = tape
    private boolean cassettePlaying = false;
    private int cassettePlayTick = 0;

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
        d.wallSpeedPreset = tag.contains("WallSpeedPreset")
                ? Mth.clamp(tag.getInt("WallSpeedPreset"), 0, WALL_SPEED_PRESETS.length - 1) : 1;
        d.difficulty = tag.contains("ExpDifficulty")
                ? ExpeditionDifficulty.byIndex(tag.getInt("ExpDifficulty"))
                : ExpeditionDifficulty.NORMAL;
        d.anomalyPreset = tag.contains("AnomalyPreset")
                ? PendingExpeditionConfig.AnomalyPreset.byIndex(tag.getInt("AnomalyPreset"))
                : PendingExpeditionConfig.AnomalyPreset.STANDARD;
        d.soloMode = tag.getBoolean("SoloMode");
        d.pvpEnabled = tag.getBoolean("PvpEnabled");
        d.switchesEnabled = !tag.contains("SwitchesEnabled") || tag.getBoolean("SwitchesEnabled");
        d.trapsEnabled = !tag.contains("TrapsEnabled") || tag.getBoolean("TrapsEnabled");
        d.rainEnabled = !tag.contains("RainEnabled") || tag.getBoolean("RainEnabled");
        d.dungeonsEnabled = !tag.contains("DungeonsEnabled") || tag.getBoolean("DungeonsEnabled");
        d.dispatcherRadiationEnabled = !tag.contains("DispRadEnabled") || tag.getBoolean("DispRadEnabled");
        d.infiniteMode = !tag.contains("InfiniteMode") || tag.getBoolean("InfiniteMode");
        d.targetDistanceMeters = tag.contains("TargetDistMeters")
                ? Mth.clamp((tag.getInt("TargetDistMeters") / TARGET_DISTANCE_STEP) * TARGET_DISTANCE_STEP, MIN_TARGET_DISTANCE, MAX_TARGET_DISTANCE)
                : 3000;
        d.mobStatPreset = tag.contains("MobStatPreset")
                ? Mth.clamp(tag.getInt("MobStatPreset"), 0, MOB_STAT_PRESETS.length - 1) : 2;
        d.lootMultPreset = tag.contains("LootMultPreset")
                ? Mth.clamp(tag.getInt("LootMultPreset"), 0, LOOT_MULT_PRESETS.length - 1) : 1;
        d.dispatcherKit = tag.contains("DispatcherKit")
                ? StarterKitPreset.byIndex(tag.getInt("DispatcherKit")) : StarterKitPreset.STANDARD;
        d.diverKit = tag.contains("DiverKit")
                ? StarterKitPreset.byIndex(tag.getInt("DiverKit")) : StarterKitPreset.STANDARD;
        d.runSeedOffset = tag.getInt("RunSeedOffset");
        d.nextDungeonId = tag.contains("NextDungeonId") ? Math.max(1, tag.getInt("NextDungeonId")) : 1;
        d.lastMaxDistanceX = Math.max(0, tag.getInt("LastMaxDistX"));
        d.victoryReached = tag.getBoolean("VictoryReached");
        d.finishTerminalBuilt = tag.getBoolean("FinishBuilt");
        d.startFuel = tag.contains("StartFuel") ? Mth.clamp(tag.getInt("StartFuel"), 80, DEFAULT_MAX_FUEL) : d.difficulty.getStartFuel();

        if (tag.contains("VsShipId")) {
            d.vsShipId = tag.getLong("VsShipId");
            if (d.vsShipId >= 0L && tag.contains("VsOriginX")) {
                d.vsShipOrigin = new BlockPos(tag.getInt("VsOriginX"), tag.getInt("VsOriginY"), tag.getInt("VsOriginZ"));
                d.vsComOffX = tag.getDouble("VsComOffX");
                d.vsComOffY = tag.getDouble("VsComOffY");
                d.vsComOffZ = tag.getDouble("VsComOffZ");
            }
        }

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
        d.trainAssembled = tag.getBoolean("TrainAssembled");
        if (tag.hasUUID("TrainEntityUuid")) {
            d.trainEntityUuid = tag.getUUID("TrainEntityUuid");
        }
        d.exactTrainX = tag.contains("ExactTrainX")
                ? tag.getDouble("ExactTrainX")
                : (d.trainOrigin != null ? d.trainOrigin.getX() : 0.0D);
        if (tag.contains("SavedTrainBlocks", Tag.TAG_LIST)) {
            d.savedTrainBlocks = tag.getList("SavedTrainBlocks", Tag.TAG_COMPOUND).copy();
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

        d.boilerHp = tag.contains("BoilerHp") ? Mth.clamp(tag.getInt("BoilerHp"), 0, 100) : 100;
        d.brakesHp = tag.contains("BrakesHp") ? Mth.clamp(tag.getInt("BrakesHp"), 0, 100) : 100;
        d.sonarHp = tag.contains("SonarHp") ? Mth.clamp(tag.getInt("SonarHp"), 0, 100) : 100;

        int[] upg = tag.getIntArray("UpgradeLevels");
        for (int i = 0; i < Math.min(5, upg.length); i++) {
            d.upgradeLevels[i] = Mth.clamp(upg[i], 0, TrainUpgradeType.MAX_LEVEL);
        }

        d.anomalyType = CanyonAnomalyType.byId(tag.getInt("AnomalyType"));
        d.anomalyTicksRemaining = Math.max(0, tag.getInt("AnomalyTicks"));
        d.anomalyCooldownTicks = tag.contains("AnomalyCooldown") ? Math.max(0, tag.getInt("AnomalyCooldown")) : 110 * 20;

        d.loadedCassetteId = Mth.clamp(tag.getInt("LoadedCassette"), 0, 4);
        d.cassettePlaying = false; // Don't auto-play audio across world reload
        d.cassettePlayTick = 0;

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
        tag.putInt("ExpDifficulty", difficulty.getIndex());
        tag.putInt("AnomalyPreset", anomalyPreset.getIndex());
        tag.putBoolean("SoloMode", soloMode);
        tag.putBoolean("PvpEnabled", pvpEnabled);
        tag.putBoolean("SwitchesEnabled", switchesEnabled);
        tag.putBoolean("TrapsEnabled", trapsEnabled);
        tag.putBoolean("RainEnabled", rainEnabled);
        tag.putBoolean("DungeonsEnabled", dungeonsEnabled);
        tag.putBoolean("DispRadEnabled", dispatcherRadiationEnabled);
        tag.putBoolean("InfiniteMode", infiniteMode);
        tag.putInt("TargetDistMeters", targetDistanceMeters);
        tag.putInt("MobStatPreset", mobStatPreset);
        tag.putInt("LootMultPreset", lootMultPreset);
        tag.putInt("DispatcherKit", dispatcherKit.getIndex());
        tag.putInt("DiverKit", diverKit.getIndex());
        tag.putInt("RunSeedOffset", runSeedOffset);
        tag.putInt("NextDungeonId", nextDungeonId);
        tag.putInt("LastMaxDistX", lastMaxDistanceX);
        tag.putBoolean("VictoryReached", victoryReached);
        tag.putBoolean("FinishBuilt", finishTerminalBuilt);
        tag.putInt("StartFuel", startFuel);

        if (vsShipId >= 0L && vsShipOrigin != null) {
            tag.putLong("VsShipId", vsShipId);
            tag.putInt("VsOriginX", vsShipOrigin.getX());
            tag.putInt("VsOriginY", vsShipOrigin.getY());
            tag.putInt("VsOriginZ", vsShipOrigin.getZ());
            tag.putDouble("VsComOffX", vsComOffX);
            tag.putDouble("VsComOffY", vsComOffY);
            tag.putDouble("VsComOffZ", vsComOffZ);
        }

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
        tag.putBoolean("TrainAssembled", trainAssembled);
        if (trainEntityUuid != null) {
            tag.putUUID("TrainEntityUuid", trainEntityUuid);
        }
        tag.putDouble("ExactTrainX", exactTrainX);
        if (trainAssembled && !savedTrainBlocks.isEmpty()) {
            tag.put("SavedTrainBlocks", savedTrainBlocks.copy());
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

        tag.putInt("BoilerHp", boilerHp);
        tag.putInt("BrakesHp", brakesHp);
        tag.putInt("SonarHp", sonarHp);
        tag.putIntArray("UpgradeLevels", upgradeLevels.clone());
        tag.putInt("AnomalyType", anomalyType.getId());
        tag.putInt("AnomalyTicks", anomalyTicksRemaining);
        tag.putInt("AnomalyCooldown", anomalyCooldownTicks);
        tag.putInt("LoadedCassette", loadedCassetteId);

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

    public ExpeditionDifficulty getDifficulty() { return difficulty; }
    public void setDifficulty(ExpeditionDifficulty diff) {
        this.difficulty = diff != null ? diff : ExpeditionDifficulty.NORMAL;
        this.wallSpeedPreset = this.difficulty.toWallSpeedPreset();
        this.startFuel = this.difficulty.getStartFuel();
        setDirty();
    }

    public PendingExpeditionConfig.AnomalyPreset getAnomalyPreset() { return anomalyPreset; }
    public void setAnomalyPreset(PendingExpeditionConfig.AnomalyPreset preset) {
        this.anomalyPreset = preset != null ? preset : PendingExpeditionConfig.AnomalyPreset.STANDARD;
        setDirty();
    }

    public boolean isSoloMode() { return soloMode; }
    public void setSoloMode(boolean solo) { this.soloMode = solo; setDirty(); }

    public boolean hasVsShip() { return vsShipId >= 0L && vsShipOrigin != null; }
    public long getVsShipId() { return vsShipId; }
    @Nullable public BlockPos getVsShipOrigin() { return vsShipOrigin; }
    public double getVsComOffX() { return vsComOffX; }
    public double getVsComOffY() { return vsComOffY; }
    public double getVsComOffZ() { return vsComOffZ; }

    public void setVsShip(long shipId, BlockPos shipOrigin, double offX, double offY, double offZ) {
        this.vsShipId = shipId;
        this.vsShipOrigin = shipOrigin.immutable();
        this.vsComOffX = offX;
        this.vsComOffY = offY;
        this.vsComOffZ = offZ;
        setDirty();
    }

    public void clearVsShip() {
        this.vsShipId = -1L;
        this.vsShipOrigin = null;
        this.vsComOffX = 0.0D;
        this.vsComOffY = 0.0D;
        this.vsComOffZ = 0.0D;
        setDirty();
    }

    /**
     * Returns the {@link BlockPos} origin where the train's actual blocks live:
     * inside the Valkyrien Skies 2 shipyard when VS2 is active, or world {@code trainOrigin} otherwise.
     */
    @Nullable
    public BlockPos getTrainBlockOrigin() {
        return hasVsShip() ? vsShipOrigin : trainOrigin;
    }

    public boolean isSwitchesEnabled() { return switchesEnabled; }
    public void setSwitchesEnabled(boolean enabled) { this.switchesEnabled = enabled; setDirty(); }

    public boolean isTrapsEnabled() { return trapsEnabled; }
    public void setTrapsEnabled(boolean enabled) { this.trapsEnabled = enabled; setDirty(); }

    public boolean isRainEnabled() { return rainEnabled; }
    public void setRainEnabled(boolean enabled) { this.rainEnabled = enabled; setDirty(); }

    public boolean isDungeonsEnabled() { return dungeonsEnabled; }
    public void setDungeonsEnabled(boolean enabled) { this.dungeonsEnabled = enabled; setDirty(); }

    public boolean isDispatcherRadiationEnabled() { return dispatcherRadiationEnabled; }
    public void setDispatcherRadiationEnabled(boolean enabled) { this.dispatcherRadiationEnabled = enabled; setDirty(); }

    public boolean isInfiniteMode() { return infiniteMode; }
    public void setInfiniteMode(boolean inf) { this.infiniteMode = inf; setDirty(); }

    public int getTargetDistanceMeters() { return targetDistanceMeters; }
    public void setTargetDistanceMeters(int meters) {
        int snapped = Math.round(meters / (float) TARGET_DISTANCE_STEP) * TARGET_DISTANCE_STEP;
        this.targetDistanceMeters = Mth.clamp(snapped, MIN_TARGET_DISTANCE, MAX_TARGET_DISTANCE);
        setDirty();
    }
    public void stepTargetDistance(int deltaSteps) {
        int next = this.targetDistanceMeters + deltaSteps * TARGET_DISTANCE_STEP;
        if (next > MAX_TARGET_DISTANCE) next = MIN_TARGET_DISTANCE;
        if (next < MIN_TARGET_DISTANCE) next = MAX_TARGET_DISTANCE;
        this.targetDistanceMeters = next;
        setDirty();
    }

    public int getMobStatPreset() { return mobStatPreset; }
    public void setMobStatPreset(int preset) {
        this.mobStatPreset = Math.floorMod(preset, MOB_STAT_PRESETS.length);
        setDirty();
    }
    public float getCustomMobStatMult() {
        return MOB_STAT_PRESETS[Mth.clamp(mobStatPreset, 0, MOB_STAT_PRESETS.length - 1)];
    }

    public int getLootMultPreset() { return lootMultPreset; }
    public void setLootMultPreset(int preset) {
        this.lootMultPreset = Math.floorMod(preset, LOOT_MULT_PRESETS.length);
        setDirty();
    }
    public float getEffectiveLootMult() {
        return difficulty.getPoiLootMult() * LOOT_MULT_PRESETS[Mth.clamp(lootMultPreset, 0, LOOT_MULT_PRESETS.length - 1)];
    }

    public StarterKitPreset getDispatcherKit() { return dispatcherKit; }
    public void setDispatcherKit(StarterKitPreset kit) {
        this.dispatcherKit = kit != null ? kit : StarterKitPreset.STANDARD;
        setDirty();
    }

    public StarterKitPreset getDiverKit() { return diverKit; }
    public void setDiverKit(StarterKitPreset kit) {
        this.diverKit = kit != null ? kit : StarterKitPreset.STANDARD;
        setDirty();
    }

    public int getRunSeedOffset() { return runSeedOffset; }
    public void bumpRunSeedOffset() { this.runSeedOffset++; setDirty(); }

    public int allocateDungeonId() {
        int id = this.nextDungeonId++;
        setDirty();
        return id;
    }

    public int getLastMaxDistanceX() { return Math.max(this.lastMaxDistanceX, this.distanceTraveled); }
    public void recordMaxExploredX(int x) {
        if (x > this.lastMaxDistanceX) {
            this.lastMaxDistanceX = x;
            setDirty();
        }
    }

    public boolean isVictoryReached() { return victoryReached; }
    public void setVictoryReached(boolean v) { this.victoryReached = v; setDirty(); }

    public boolean isFinishTerminalBuilt() { return finishTerminalBuilt; }
    public void setFinishTerminalBuilt(boolean v) { this.finishTerminalBuilt = v; setDirty(); }

    public int getStartFuel() { return startFuel; }
    public void setStartFuel(int fuel) {
        this.startFuel = Mth.clamp(fuel, 100, DEFAULT_MAX_FUEL);
        setDirty();
    }
    public void stepStartFuel(int delta) {
        int next = this.startFuel + delta;
        if (next > DEFAULT_MAX_FUEL) next = 100;
        if (next < 100) next = DEFAULT_MAX_FUEL;
        this.startFuel = next;
        setDirty();
    }
    public void cycleStartFuel() {
        stepStartFuel(50);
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

    // ── Train & Smooth Contraption State ────────────────────────────────────────
    public void initializeTrainRun(BlockPos origin) {
        this.gameStarted = true;
        this.trainBuilt = true;
        this.trainOrigin = origin.immutable();
        this.trainAssembled = false;
        this.trainEntityUuid = null;
        clearVsShip();
        this.exactTrainX = origin.getX();
        this.savedTrainBlocks = new ListTag();
        this.walkerBuilt = false;
        this.walkerOrigin = null;
        this.wallArmedPendingMove = true;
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
        this.stopHoldTicks = 0;
        this.closedGateXs.clear();
        this.victoryReached = false;
        this.finishTerminalBuilt = false;

        this.boilerHp = 100;
        this.brakesHp = 100;
        this.sonarHp = 100;
        this.boilerWearAcc = 0.0F;
        this.brakesWearAcc = 0.0F;
        this.sonarWearAcc = 0.0F;
        this.latchedTickCount = 0;
        for (int i = 0; i < 5; i++) this.upgradeLevels[i] = 0;
        this.anomalyType = CanyonAnomalyType.NONE;
        this.anomalyTicksRemaining = 0;
        this.anomalyCooldownTicks = 105 * 20;
        this.loadedCassetteId = 0;
        this.cassettePlaying = false;
        this.cassettePlayTick = 0;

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
        clearVsShip();
        this.throttle = 0;
        this.brake = 1;
        this.velocityBps = 0.0F;
        this.tractionKn = 0.0F;
        this.moveAccumulator = 0.0F;
        this.autoDriveEnabled = false;
        this.anomalyType = CanyonAnomalyType.NONE;
        this.anomalyTicksRemaining = 0;
        this.cassettePlaying = false;
        setDirty();
    }

    public boolean isTrainBuilt() { return trainBuilt && trainOrigin != null; }
    @Nullable
    public BlockPos getTrainOrigin() { return trainOrigin; }
    public void setTrainOrigin(BlockPos origin) {
        this.trainOrigin = origin.immutable();
        this.trainBuilt = true;
        if (!this.trainAssembled && !hasVsShip()) {
            this.exactTrainX = origin.getX();
        }
        setDirty();
    }

    public boolean isTrainAssembled() { return trainAssembled; }
    @Nullable
    public UUID getTrainEntityUuid() { return trainEntityUuid; }
    public void setTrainEntityUuid(@Nullable UUID id) { this.trainEntityUuid = id; setDirty(); }
    public double getExactTrainX() {
        if (trainAssembled || hasVsShip()) return exactTrainX;
        return trainOrigin != null ? trainOrigin.getX() : exactTrainX;
    }
    public void setExactTrainX(double x) { this.exactTrainX = x; }
    public ListTag getSavedTrainBlocks() { return savedTrainBlocks; }

    public void setTrainAssembled(boolean assembled, @Nullable UUID entityUuid, double exactX, ListTag blocks) {
        this.trainAssembled = assembled;
        this.trainEntityUuid = entityUuid;
        this.exactTrainX = exactX;
        this.savedTrainBlocks = blocks != null ? blocks : new ListTag();
        setDirty();
    }

    public void clearTrainAssembled() {
        this.trainAssembled = false;
        this.trainEntityUuid = null;
        this.savedTrainBlocks = new ListTag();
        setDirty();
    }

    /**
     * Returns true when world position {@code (x, y, z)} lies inside the covered roofed cars
     * (Locomotive Cab + Coupler 1 + Car 2 Workshop, {@code dx = -9..+9, dy = 0..4, dz = -2..+2}).
     */
    public boolean isInsideTrainShelter(double x, double y, double z) {
        if (!isTrainBuilt() || trainOrigin == null) return false;
        double relX = x - getExactTrainX();
        double relY = y - trainOrigin.getY();
        double relZ = z - trainOrigin.getZ();
        // Covers armored roofed Locomotive Cab + Coupler 1 + Car 2 Workshop (leaves open rear flatcar dx=-15..-11 exposed!)
        return relX >= -10.4D && relX <= 9.8D
                && relY >= 0.0D && relY <= 4.7D
                && relZ >= -2.4D && relZ <= 3.4D;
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

    public int getStopHoldTicks() { return stopHoldTicks; }
    public void setStopHoldTicks(int t) { this.stopHoldTicks = Math.max(0, t); }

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

    // ── v2.2 Subsystem Repair Integrity ─────────────────────────────────────────
    public int getBoilerHp() { return boilerHp; }
    public int getBrakesHp() { return brakesHp; }
    public int getSonarHp() { return sonarHp; }

    public int getSystemHealth(RepairNodeType type) {
        return switch (type) {
            case BOILER -> boilerHp;
            case BRAKES -> brakesHp;
            case SONAR -> sonarHp;
        };
    }

    public void setSystemHealth(RepairNodeType type, int hp) {
        int c = Mth.clamp(hp, 0, 100);
        switch (type) {
            case BOILER -> boilerHp = c;
            case BRAKES -> brakesHp = c;
            case SONAR -> sonarHp = c;
        }
        setDirty();
    }

    /**
     * Applies fractional wear (scaled by Hull upgrade). Returns true when integer HP drops across 30% or 0%.
     */
    public boolean addSystemWear(RepairNodeType type, float rawWear) {
        float w = rawWear * getWearMultiplier();
        if (w <= 0.0F) return false;
        int prev = getSystemHealth(type);
        if (prev <= 0) return false;
        switch (type) {
            case BOILER -> {
                boilerWearAcc += w;
                if (boilerWearAcc >= 1.0F) {
                    int drop = (int) boilerWearAcc;
                    boilerWearAcc -= drop;
                    boilerHp = Math.max(0, boilerHp - drop);
                    setDirty();
                }
            }
            case BRAKES -> {
                brakesWearAcc += w;
                if (brakesWearAcc >= 1.0F) {
                    int drop = (int) brakesWearAcc;
                    brakesWearAcc -= drop;
                    brakesHp = Math.max(0, brakesHp - drop);
                    setDirty();
                }
            }
            case SONAR -> {
                sonarWearAcc += w;
                if (sonarWearAcc >= 1.0F) {
                    int drop = (int) sonarWearAcc;
                    sonarWearAcc -= drop;
                    sonarHp = Math.max(0, sonarHp - drop);
                    setDirty();
                }
            }
        }
        int now = getSystemHealth(type);
        return (prev > 30 && now <= 30) || (prev > 0 && now == 0);
    }

    public int getLatchedTickCount() { return latchedTickCount; }
    public void setLatchedTickCount(int count) { this.latchedTickCount = Math.max(0, count); }

    // ── v2.2 Upgrades ───────────────────────────────────────────────────────────
    public int getUpgradeLevel(TrainUpgradeType type) {
        return upgradeLevels[type.getIndex()];
    }

    public void setUpgradeLevel(TrainUpgradeType type, int lvl) {
        upgradeLevels[type.getIndex()] = Mth.clamp(lvl, 0, TrainUpgradeType.MAX_LEVEL);
        setDirty();
    }

    public int[] getUpgradeLevelsCopy() { return upgradeLevels.clone(); }

    public double getMaxTetherLength() {
        return switch (upgradeLevels[TrainUpgradeType.TETHER.getIndex()]) {
            case 1 -> 75.0D;
            case 2 -> 90.0D;
            case 3 -> 110.0D;
            default -> 60.0D;
        };
    }

    public double getSnapTetherLength() { return getMaxTetherLength() + 12.0D; }

    public double getWinchSpeedMultiplier() {
        return 1.0D + upgradeLevels[TrainUpgradeType.TETHER.getIndex()] * 0.22D;
    }

    public float getBoilerSpeedMultiplier() {
        return 1.0F + upgradeLevels[TrainUpgradeType.BOILER.getIndex()] * 0.10F;
    }

    public float getBoilerFuelBurnMultiplier() {
        return switch (upgradeLevels[TrainUpgradeType.BOILER.getIndex()]) {
            case 1 -> 0.88F;
            case 2 -> 0.76F;
            case 3 -> 0.64F;
            default -> 1.0F;
        };
    }

    public int getSonarRadius() {
        return switch (upgradeLevels[TrainUpgradeType.HEADLIGHT.getIndex()]) {
            case 1 -> 125;
            case 2 -> 150;
            case 3 -> 180;
            default -> 100;
        };
    }

    public float getWearMultiplier() {
        float hull = switch (upgradeLevels[TrainUpgradeType.HULL.getIndex()]) {
            case 1 -> 0.75F;
            case 2 -> 0.55F;
            case 3 -> 0.35F;
            default -> 1.0F;
        };
        return hull * difficulty.getWearMult();
    }

    public float getOxygenDrainMultiplier() {
        return switch (upgradeLevels[TrainUpgradeType.OXYGEN.getIndex()]) {
            case 1 -> 0.80F;
            case 2 -> 0.65F;
            case 3 -> 0.50F;
            default -> 1.0F;
        };
    }

    // ── v2.2 Anomalies ──────────────────────────────────────────────────────────
    public CanyonAnomalyType getAnomalyType() { return anomalyType; }
    public int getAnomalyTicksRemaining() { return anomalyTicksRemaining; }
    public void setAnomalyTicksRemaining(int ticks) { this.anomalyTicksRemaining = Math.max(0, ticks); }
    public int getAnomalyCooldownTicks() { return anomalyCooldownTicks; }
    public void setAnomalyCooldownTicks(int ticks) { this.anomalyCooldownTicks = Math.max(0, ticks); }
    public void setAnomaly(CanyonAnomalyType type, int durationTicks) {
        this.anomalyType = type;
        this.anomalyTicksRemaining = Math.max(0, durationTicks);
        setDirty();
    }

    // ── v2.2 Cassette Deck Playback ─────────────────────────────────────────────
    public int getLoadedCassetteId() { return loadedCassetteId; }
    public boolean isCassettePlaying() { return cassettePlaying; }
    public int getCassettePlayTick() { return cassettePlayTick; }

    public void insertCassette(int id) {
        this.loadedCassetteId = Mth.clamp(id, 1, 4);
        this.cassettePlaying = true;
        this.cassettePlayTick = 0;
        setDirty();
    }

    public void ejectCassette() {
        this.loadedCassetteId = 0;
        this.cassettePlaying = false;
        this.cassettePlayTick = 0;
        setDirty();
    }

    public void setCassettePlaying(boolean playing) {
        this.cassettePlaying = playing && this.loadedCassetteId > 0;
    }

    public void setCassettePlayTick(int tick) {
        this.cassettePlayTick = Math.max(0, tick);
    }

    public void tickCassette() {
        if (!cassettePlaying || loadedCassetteId <= 0) return;
        cassettePlayTick++;
        int maxTicks = LoreCassetteItem.getMeta(loadedCassetteId).durationTicks() + 18;
        if (cassettePlayTick >= maxTicks) {
            cassettePlaying = false;
            cassettePlayTick = 0;
        }
    }

    // ── Closed Signal Gates ─────────────────────────────────────────────────────
    public void registerClosedGate(int gateX) {
        if (!closedGateXs.contains(gateX)) {
            closedGateXs.add(gateX);
            setDirty();
        }
    }

    public void clearGateAt(int gateX) {
        if (closedGateXs.removeIf(x -> Math.abs(x - gateX) <= 10)) {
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
    public void setWalkerMaxFuel(int max) {
        this.walkerMaxFuel = Math.max(DEFAULT_MAX_FUEL, max);
        setDirty();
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
            if (currentX > this.lastMaxDistanceX) this.lastMaxDistanceX = currentX;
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
