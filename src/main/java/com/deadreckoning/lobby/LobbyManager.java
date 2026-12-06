package com.deadreckoning.lobby;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.network.LobbyActionPacket;
import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.SyncLobbyStatePacket;
import com.deadreckoning.registry.ModItems;
import com.deadreckoning.registry.ModWorldGen;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.sonar.SonarScanner;
import com.deadreckoning.tether.TetherManager;
import com.deadreckoning.train.TrainBuilder;
import com.deadreckoning.train.TrainPhysicsManager;
import com.deadreckoning.wall.VoidWallSavedData;
import com.deadreckoning.world.AbyssCanyonChunkGenerator;
import com.deadreckoning.world.CanyonPoiGenerator;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Coordinates the Dark Deepslate Lobby, Survival-accessible GUI & 3D panel actions,
 * role selection, match startup onto the armored expedition train DR-1047, PvP toggling,
 * and lobby chamber protection.
 */
@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LobbyManager {
    public static final BlockPos TRAIN_START_ORIGIN = new BlockPos(0, AbyssCanyonChunkGenerator.TRAIN_FLOOR_Y, 0);

    private LobbyManager() {
    }

    /**
     * Resolves the active Dead Reckoning arena dimension: uses the Overworld if the player created
     * the world with the custom "Abyssal Canyon" world preset, otherwise uses the dedicated
     * {@code deadreckoning:abyss_canyon} dimension seamlessly!
     */
    public static ServerLevel getArenaLevel(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        if (overworld.getChunkSource().getGenerator() instanceof AbyssCanyonChunkGenerator) {
            return overworld;
        }
        ServerLevel custom = server.getLevel(ModWorldGen.ABYSS_CANYON_LEVEL);
        return custom != null ? custom : overworld;
    }

    public static void ensureLobbyBuilt(ServerLevel arenaLevel) {
        GameStateSavedData state = GameStateSavedData.get(arenaLevel);
        if (!state.isLobbyBuilt()) {
            LobbyBuilder.buildLobby(arenaLevel);
            state.setLobbyBuilt(true);
        }
    }

    public static void sendPlayerToLobby(ServerPlayer player) {
        MinecraftServer server = player.server;
        ServerLevel arena = getArenaLevel(server);
        ensureLobbyBuilt(arena);

        // Detach tether and reset active role effects while waiting in lobby
        PlayerRoleCapability.get(player).ifPresent(data -> {
            if (data.isTethered()) {
                TetherManager.detachAndUpdateAnchor(player, data);
            }
            data.setRole(PlayerRole.NONE);
            data.setOxygen(100.0F);
            data.setExposureTickCounter(0);
            data.setSonarHudEnabled(false);
            data.setLinkedSonarPos(null);
            PlayerRoleCapability.sync(player);
        });

        player.stopRiding();
        player.teleportTo(
                arena,
                LobbyBuilder.SPAWN_POS.getX() + 0.5D,
                LobbyBuilder.SPAWN_POS.getY() + 0.1D,
                LobbyBuilder.SPAWN_POS.getZ() + 0.5D,
                LobbyBuilder.SPAWN_YAW,
                4.0F
        );
        player.setRespawnPosition(arena.dimension(), LobbyBuilder.SPAWN_POS, LobbyBuilder.SPAWN_YAW, true, false);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.resetFallDistance();

        giveLobbyRemoteIfMissing(player);
        syncLobbyToAll(server);
    }

    /**
     * Completely clears a player's inventory (main, hotbar, armor, offhand) and places
     * ONLY a single Lobby Remote tablet in slot 0.
     */
    public static void wipeInventoryToLobbyRemoteOnly(ServerPlayer player) {
        player.getInventory().clearContent();
        player.getInventory().setItem(0, new ItemStack(ModItems.LOBBY_REMOTE.get()));
        player.containerMenu.broadcastChanges();
    }

    public static void giveLobbyRemoteIfMissing(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModItems.LOBBY_REMOTE.get())) {
                return;
            }
        }
        ItemStack remote = new ItemStack(ModItems.LOBBY_REMOTE.get());
        if (player.getInventory().getItem(0).isEmpty()) {
            player.getInventory().setItem(0, remote);
        } else {
            player.getInventory().add(remote);
        }
    }

    private static void removeLobbyRemote(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModItems.LOBBY_REMOTE.get())) {
                player.getInventory().setItem(i, ItemStack.EMPTY);
            }
        }
    }

    public static void handleAction(ServerLevel callerLevel, ServerPlayer sender, LobbyActionPacket.Action action, int value) {
        MinecraftServer server = callerLevel.getServer();
        ServerLevel arena = getArenaLevel(server);
        GameStateSavedData state = GameStateSavedData.get(arena);

        switch (action) {
            case REQUEST_SYNC -> {
                syncLobbyToPlayer(server, sender);
                return;
            }
            case SET_WALL_SPEED -> {
                state.setWallSpeedPreset(value);
                playClick(arena, sender, 0.9F + value * 0.12F);
                broadcast(server, Component.literal(String.format(
                        Locale.ROOT,
                        "[Лобби] Скорость Стены Пустоты: %s (%.2f бл/с)",
                        GameStateSavedData.WALL_SPEED_LABELS[state.getWallSpeedPreset()],
                        state.getWallSpeedBpsFromPreset()
                )).withStyle(ChatFormatting.RED));
            }
            case TOGGLE_PVP -> {
                state.setPvpEnabled(!state.isPvpEnabled());
                playClick(arena, sender, state.isPvpEnabled() ? 1.15F : 0.75F);
                broadcast(server, Component.literal("[Лобби] PVP: " + (state.isPvpEnabled() ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(state.isPvpEnabled() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
            case TOGGLE_SWITCHES -> {
                state.setSwitchesEnabled(!state.isSwitchesEnabled());
                playClick(arena, sender, state.isSwitchesEnabled() ? 1.15F : 0.75F);
                broadcast(server, Component.literal("[Лобби] Стрелки/семафорные ворота: " + (state.isSwitchesEnabled() ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(state.isSwitchesEnabled() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
            case TOGGLE_TRAPS -> {
                state.setTrapsEnabled(!state.isTrapsEnabled());
                playClick(arena, sender, state.isTrapsEnabled() ? 1.15F : 0.75F);
                broadcast(server, Component.literal("[Лобби] Ловушки и спавнеры: " + (state.isTrapsEnabled() ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(state.isTrapsEnabled() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
            case TOGGLE_RAIN -> {
                state.setRainEnabled(!state.isRainEnabled());
                playClick(arena, sender, state.isRainEnabled() ? 1.1F : 0.8F);
                applyWeather(arena, state.isRainEnabled());
                broadcast(server, Component.literal("[Лобби] Атмосферный дождь: " + (state.isRainEnabled() ? "ВКЛ" : "ВЫКЛ"))
                        .withStyle(ChatFormatting.AQUA));
            }
            case CYCLE_FUEL -> {
                state.cycleStartFuel();
                playClick(arena, sender, 1.05F);
                broadcast(server, Component.literal("[Лобби] Стартовое топливо: " + state.getStartFuel() + " ед.")
                        .withStyle(ChatFormatting.GOLD));
            }
            case PICK_DISPATCHER -> {
                // Only one Dispatcher at a time — reassign previous Dispatcher back to NONE cleanly
                for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                    if (p != sender && state.getLobbyRole(p.getUUID()) == PlayerRole.DISPATCHER) {
                        state.setLobbyRole(p.getUUID(), PlayerRole.NONE);
                    }
                }
                state.setLobbyRole(sender.getUUID(), PlayerRole.DISPATCHER);
                sender.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.1F);
                broadcast(server, Component.literal("[Лобби] " + sender.getScoreboardName() + " выбрал роль: ДИСПЕТЧЕР (кабина поезда)")
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            }
            case PICK_DIVER -> {
                state.setLobbyRole(sender.getUUID(), PlayerRole.DIVER);
                sender.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.35F);
                broadcast(server, Component.literal("[Лобби] " + sender.getScoreboardName() + " выбрал роль: НЫРЯЛЬЩИК (вылазки и трос)")
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            }
            case CLEAR_ROLE -> {
                state.setLobbyRole(sender.getUUID(), PlayerRole.NONE);
                playClick(arena, sender, 0.7F);
            }
            case START_GAME -> {
                startExpedition(server, sender, null, null, state.getWallSpeedBpsFromPreset());
                return;
            }
            case RETURN_TO_LOBBY -> {
                returnAllToLobby(server);
                return;
            }
        }

        syncLobbyToAll(server);
    }

    /**
     * Launches an Abyssal Rail expedition:
     * 1. Builds the 3-car Armored Train (DR-1047) on the elevated viaduct at X=0, Y=66, Z=0.
     * 2. Teleports Dispatcher & Diver aboard the windowed train (with doors & exit steps).
     * 3. ARMS (does NOT start yet!) the Void Wall — it awakens only when the Dispatcher enters the cab
     *    and moves the throttle lever forward!
     */
    public static void startExpedition(
            MinecraftServer server,
            ServerPlayer initiator,
            ServerPlayer explicitDispatcher,
            ServerPlayer explicitDiver,
            double wallSpeedBps
    ) {
        ServerLevel arena = getArenaLevel(server);
        ensureLobbyBuilt(arena);
        GameStateSavedData state = GameStateSavedData.get(arena);

        List<ServerPlayer> allPlayers = new ArrayList<>(server.getPlayerList().getPlayers());
        if (allPlayers.isEmpty()) {
            return;
        }

        // Resolve Dispatcher
        ServerPlayer dispatcher = explicitDispatcher;
        if (dispatcher == null) {
            for (ServerPlayer p : allPlayers) {
                if (state.getLobbyRole(p.getUUID()) == PlayerRole.DISPATCHER) {
                    dispatcher = p;
                    break;
                }
            }
        }
        if (dispatcher == null) {
            dispatcher = initiator != null ? initiator : allPlayers.get(0);
        }

        // Resolve Diver(s) — every other player defaults to Diver in 2+ player sessions
        List<ServerPlayer> divers = new ArrayList<>();
        if (explicitDiver != null && explicitDiver != dispatcher) {
            divers.add(explicitDiver);
        }
        for (ServerPlayer p : allPlayers) {
            if (p != dispatcher && !divers.contains(p)) {
                divers.add(p);
            }
        }

        // Clear any old train remnants (including any active VS2 ship!) & build fresh DR-1047
        if (state.hasVsShip()) {
            com.deadreckoning.compat.ValkyrienCompat.deleteTrainShip(arena, state);
        }
        if (state.isTrainAssembled()) {
            com.deadreckoning.train.TrainContraptionManager.disassemble(arena, state);
        }
        if (state.isTrainBuilt() && state.getTrainOrigin() != null) {
            TrainBuilder.clearOldTrain(arena, state.getTrainOrigin());
        }
        BlockPos origin = TRAIN_START_ORIGIN;
        TrainBuilder.buildNewTrain(arena, origin);

        state.initializeTrainRun(origin);
        applyWeather(arena, state.isRainEnabled());

        // If Valkyrien Skies 2 is installed, assemble DR-1047 once into a persistent rail-locked ServerShip!
        boolean vsActive = com.deadreckoning.compat.ValkyrienCompat.assembleTrainShip(arena, origin, state);

        // Arm the Void Wall 95m behind the train, PAUSED until Dispatcher starts driving!
        VoidWallSavedData wall = VoidWallSavedData.get(arena);
        wall.setSpeedBlocksPerSecond(wallSpeedBps);
        wall.resetTo(origin.getX() - 95.0D);

        BlockPos blockOrigin = state.getTrainBlockOrigin() != null ? state.getTrainBlockOrigin() : origin;
        BlockPos sonarPos = blockOrigin.offset(TrainBuilder.OFFSET_SONAR);
        BlockPos anchorPos = origin.offset(TrainBuilder.OFFSET_TETHER);

        // Setup Dispatcher in cab entrance looking right down the glowing 3D dashboard & rainy track!
        setupDispatcherOnTrain(arena, dispatcher, origin, sonarPos, state.isSoloMode());

        // Setup Diver(s) inside the windowed workshop/airlock carriage, tethered & ready to exit!
        for (int i = 0; i < divers.size(); i++) {
            setupDiverOnTrain(arena, divers.get(i), origin, anchorPos, i);
        }

        // Pre-generate initial canyon side bridges, fuel depots, watchtowers & switch gates ahead on +X
        CanyonPoiGenerator.tickGenerateAhead(arena, state, origin.getX(), 3);

        // Push instant sonar, train & lobby sync packets
        SonarScanner.sendScanToDispatcher(arena, dispatcher, false);
        TrainPhysicsManager.syncTrainStateToAll(arena, state);
        syncLobbyToAll(server);

        // Concise single-line start notification + launch voiced Russian intro cutscene!
        StringBuilder diverNames = new StringBuilder();
        for (int i = 0; i < divers.size(); i++) {
            if (i > 0) diverNames.append(", ");
            diverNames.append(divers.get(i).getScoreboardName());
        }
        String physicsBadge = vsActive ? " · VS2 ✓" : "";
        String rosterMsg = "🚂 DR-1047 на путях [" + state.getDifficulty().getTitleRu() + physicsBadge + "] · Диспетчер: "
                + dispatcher.getScoreboardName()
                + (diverNames.length() > 0 ? (" · Ныряльщик: " + diverNames) : "");
        Component line = Component.literal(rosterMsg).withStyle(ChatFormatting.GOLD);
        for (ServerPlayer p : allPlayers) {
            p.sendSystemMessage(line);
            if (playIntroCutsceneFlag) {
                // Keep crew completely safe inside the cab while watching the voiced 82s intro cutscene
                p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 1800, 4, true, false, false));
                ModNetwork.sendToPlayer(p, new com.deadreckoning.network.StartCutscenePacket());
            }
        }
    }

    public static void returnAllToLobby(MinecraftServer server) {
        returnAllToLobby(server, true);
    }

    private static volatile boolean playIntroCutsceneFlag = true;

    /**
     * Direct launch entry point from the custom main menu: skips the lobby room completely,
     * configures difficulty/anomalies/role/mode, spawns the host right inside DR-1047, and plays the intro cutscene.
     */
    public static void startExpeditionFromMenu(
            MinecraftServer server,
            ServerPlayer host,
            com.deadreckoning.world.PendingExpeditionConfig.LaunchSpec spec
    ) {
        ServerLevel arena = getArenaLevel(server);
        GameStateSavedData state = GameStateSavedData.get(arena);
        state.setDifficulty(spec.difficulty());
        state.setAnomalyPreset(spec.anomalyPreset());
        state.setSoloMode(!spec.coopLan());
        state.setSwitchesEnabled(spec.switchesEnabled());
        state.setRainEnabled(spec.rainEnabled());
        state.setTrapsEnabled(true);
        server.setDifficulty(spec.difficulty().getVanillaDifficulty(), true);

        PlayerRole pick = spec.preferredRole() == PlayerRole.DIVER && spec.coopLan()
                ? PlayerRole.DIVER
                : PlayerRole.DISPATCHER;
        state.setLobbyRole(host.getUUID(), pick);

        playIntroCutsceneFlag = spec.playCutscene();
        try {
            startExpedition(server, host, host, null, spec.difficulty().getWallSpeedBps());
        } finally {
            playIntroCutsceneFlag = true;
        }
    }

    /**
     * Teleports a late-joining co-op teammate directly aboard the active DR-1047 train as a Diver.
     */
    public static void joinActiveTrainAsDiver(MinecraftServer server, ServerPlayer latePlayer) {
        ServerLevel arena = getArenaLevel(server);
        GameStateSavedData state = GameStateSavedData.get(arena);
        if (!state.isTrainBuilt() || state.getTrainOrigin() == null) return;
        BlockPos origin = state.getTrainOrigin();
        BlockPos anchor = origin.offset(TrainBuilder.OFFSET_TETHER);
        setupDiverOnTrain(arena, latePlayer, origin, anchor, 1);
        TrainPhysicsManager.syncTrainStateToAll(arena, state);
        if (state.isTrainAssembled()) {
            com.deadreckoning.train.TrainContraptionManager.sendSnapshotToPlayer(arena, latePlayer, state);
        }
        latePlayer.displayClientMessage(Component.literal("🚂 Вы подключились к экипажу DR-1047 (Ныряльщик)")
                .withStyle(ChatFormatting.AQUA), true);
    }

    public static void returnAllToLobby(MinecraftServer server, boolean broadcast) {
        ServerLevel arena = getArenaLevel(server);
        ensureLobbyBuilt(arena);
        GameStateSavedData state = GameStateSavedData.get(arena);
        VoidWallSavedData wall = VoidWallSavedData.get(arena);
        wall.stop();
        if (state.hasVsShip()) {
            com.deadreckoning.compat.ValkyrienCompat.deleteTrainShip(arena, state);
        }
        if (state.isTrainAssembled()) {
            com.deadreckoning.train.TrainContraptionManager.disassemble(arena, state);
        }
        state.resetToLobby();

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRoleCapability.get(p).ifPresent(d -> {
                d.setDowned(false);
                d.setSkyShieldTicks(0);
            });
            sendPlayerToLobby(p);
            if (broadcast) {
                p.displayClientMessage(Component.literal("◂ Возврат в лобби").withStyle(ChatFormatting.YELLOW), true);
            }
            p.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7F, 0.9F);
        }
        TrainPhysicsManager.syncTrainStateToAll(arena, state);
        syncLobbyToAll(server);
    }

    private static void setupDispatcherOnTrain(ServerLevel level, ServerPlayer player, BlockPos origin, BlockPos sonarPos, boolean solo) {
        removeLobbyRemote(player);
        player.stopRiding();
        IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
        if (data != null) {
            if (data.isTethered()) {
                TetherManager.detachAndUpdateAnchor(player, data);
            }
            data.setRole(PlayerRole.DISPATCHER);
            data.setOxygen(100.0F);
            data.setExposureTickCounter(0);
            data.setSkyShieldTicks(0);
            data.setDowned(false);
            data.setLinkedSonarPos(sonarPos);
            data.setSonarHudEnabled(false);
            PlayerRoleCapability.sync(player);
        }

        BlockPos spawn = origin.offset(TrainBuilder.OFFSET_DISPATCHER_SPAWN);
        player.teleportTo(level, spawn.getX() + 0.5D, spawn.getY() + 0.25D, spawn.getZ() + 0.5D, -90.0F, 8.0F);
        player.setRespawnPosition(level.dimension(), spawn, -90.0F, true, false);
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.resetFallDistance();

        // Lean survival starter kit (v2.3 rebalance — earn scrap, cores & upgrades in the canyon!)
        com.deadreckoning.world.ExpeditionDifficulty diff = GameStateSavedData.get(level).getDifficulty();
        giveIfMissing(player, new ItemStack(ModItems.WRENCH_BLADE.get(), 1));
        giveIfMissing(player, new ItemStack(ModItems.RIVET_PICK.get(), 1));
        giveIfMissing(player, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
        giveIfMissing(player, new ItemStack(ModItems.COAL_BRIQUETTE.get(), diff == com.deadreckoning.world.ExpeditionDifficulty.EASY ? 6 : 4));
        giveIfMissing(player, new ItemStack(ModItems.RATION_PACK.get(), diff == com.deadreckoning.world.ExpeditionDifficulty.HARD ? 2 : 4));
        giveIfMissing(player, new ItemStack(ModItems.MED_INJECTOR.get(), diff == com.deadreckoning.world.ExpeditionDifficulty.EASY ? 2 : 1));
        if (solo) {
            giveIfMissing(player, new ItemStack(ModItems.SIGNAL_FLARE.get(), 4));
            giveIfMissing(player, new ItemStack(ModItems.VIADUCT_MASONRY_ITEM.get(), 12));
        }
    }

    private static void setupDiverOnTrain(ServerLevel level, ServerPlayer player, BlockPos origin, BlockPos anchorPos, int index) {
        removeLobbyRemote(player);
        player.stopRiding();
        IPlayerRoleData data = PlayerRoleCapability.get(player).orElse(null);
        if (data != null) {
            data.setRole(PlayerRole.DIVER);
            data.setOxygen(100.0F);
            data.setOxygenTickCounter(0);
            data.setSuffocationTickCounter(0);
            data.setSkyShieldTicks(0);
            data.setDowned(false);
            data.setLinkedSonarPos(null);
            data.setSonarHudEnabled(false);
        }

        BlockPos spawn = origin.offset(TrainBuilder.OFFSET_DIVER_SPAWN.getX() - (index % 2), TrainBuilder.OFFSET_DIVER_SPAWN.getY(), 0);
        player.teleportTo(level, spawn.getX() + 0.5D, spawn.getY() + 0.25D, spawn.getZ() + 0.5D, -90.0F, 0.0F);
        player.setRespawnPosition(level.dimension(), spawn, -90.0F, true, false);
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.resetFallDistance();

        // Lean Diver starter kit (v2.3 rebalance)
        com.deadreckoning.world.ExpeditionDifficulty diff = GameStateSavedData.get(level).getDifficulty();
        giveIfMissing(player, new ItemStack(ModItems.WRENCH_BLADE.get(), 1));
        giveIfMissing(player, new ItemStack(ModItems.RIVET_PICK.get(), 1));
        giveIfMissing(player, new ItemStack(ModItems.MED_INJECTOR.get(), diff == com.deadreckoning.world.ExpeditionDifficulty.EASY ? 2 : 1));
        giveIfMissing(player, new ItemStack(ModItems.OXYGEN_CANISTER.get(), diff == com.deadreckoning.world.ExpeditionDifficulty.HARD ? 1 : 2));
        giveIfMissing(player, new ItemStack(ModItems.RATION_PACK.get(), diff == com.deadreckoning.world.ExpeditionDifficulty.HARD ? 2 : 4));
        giveIfMissing(player, new ItemStack(ModItems.VIADUCT_MASONRY_ITEM.get(), 12));
        giveIfMissing(player, new ItemStack(ModItems.SIGNAL_FLARE.get(), 4));

        if (data != null) {
            TetherManager.attachDiver(player, data, level, anchorPos);
        }
    }

    public static void applyWeather(ServerLevel level, boolean rain) {
        if (rain) {
            level.setWeatherParameters(0, 24000, true, false);
        } else {
            level.setWeatherParameters(24000, 0, false, false);
        }
    }

    public static void syncLobbyToAll(MinecraftServer server) {
        ServerLevel arena = getArenaLevel(server);
        SyncLobbyStatePacket pkt = buildLobbyPacket(server, arena);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ModNetwork.sendToPlayer(p, pkt);
        }
    }

    public static void syncLobbyToPlayer(MinecraftServer server, ServerPlayer player) {
        ServerLevel arena = getArenaLevel(server);
        ModNetwork.sendToPlayer(player, buildLobbyPacket(server, arena));
    }

    private static SyncLobbyStatePacket buildLobbyPacket(MinecraftServer server, ServerLevel arena) {
        GameStateSavedData state = GameStateSavedData.get(arena);
        List<SyncLobbyStatePacket.PlayerEntry> entries = new ArrayList<>();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            PlayerRole role = state.isGameStarted()
                    ? PlayerRoleCapability.getRole(p)
                    : state.getLobbyRole(p.getUUID());
            entries.add(new SyncLobbyStatePacket.PlayerEntry(p.getScoreboardName(), role));
        }
        return new SyncLobbyStatePacket(
                state.getWallSpeedPreset(),
                state.isPvpEnabled(),
                state.isSwitchesEnabled(),
                state.isTrapsEnabled(),
                state.isRainEnabled(),
                state.getStartFuel(),
                state.isGameStarted(),
                state.isWallArmedPendingMove(),
                true,
                entries
        );
    }

    private static void giveIfMissing(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().contains(stack)) {
            player.getInventory().add(stack);
        }
    }

    private static void playClick(ServerLevel level, ServerPlayer player, float pitch) {
        level.playSound(null, player.blockPosition(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.85F, pitch);
    }

    private static void broadcast(MinecraftServer server, Component msg) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(msg);
        }
    }

    // ── Event Guards: PvP Rule & Survival Lobby Chamber Protection ──────────────
    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim)) {
            return;
        }
        ServerLevel arena = getArenaLevel(victim.server);
        GameStateSavedData state = GameStateSavedData.get(arena);
        if (!state.isGameStarted() && LobbyBuilder.isInsideLobby(victim.blockPosition())) {
            event.setCanceled(true);
            return;
        }
        if (event.getSource().getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            if (!state.isPvpEnabled()) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp) || sp.isCreative()) {
            return;
        }
        if (LobbyBuilder.isInsideLobby(event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || sp.isCreative()) {
            return;
        }
        if (LobbyBuilder.isInsideLobby(event.getPos())) {
            event.setCanceled(true);
        }
    }
}
