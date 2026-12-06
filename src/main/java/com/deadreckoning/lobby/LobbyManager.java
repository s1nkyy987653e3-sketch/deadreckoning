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

        // Clear any old train remnants & build fresh DR-1047 at TRAIN_START_ORIGIN
        if (state.isTrainBuilt() && state.getTrainOrigin() != null) {
            TrainBuilder.clearOldTrain(arena, state.getTrainOrigin());
        }
        BlockPos origin = TRAIN_START_ORIGIN;
        TrainBuilder.buildNewTrain(arena, origin);

        state.initializeTrainRun(origin);
        applyWeather(arena, state.isRainEnabled());

        // Arm the Void Wall 95m behind the train, PAUSED until Dispatcher starts driving!
        VoidWallSavedData wall = VoidWallSavedData.get(arena);
        wall.setSpeedBlocksPerSecond(wallSpeedBps);
        wall.resetTo(origin.getX() - 95.0D);

        BlockPos sonarPos = origin.offset(TrainBuilder.OFFSET_SONAR);
        BlockPos anchorPos = origin.offset(TrainBuilder.OFFSET_TETHER);

        // Setup Dispatcher in cab entrance looking right down the glowing 3D dashboard & rainy track!
        setupDispatcherOnTrain(arena, dispatcher, origin, sonarPos);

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

        // Atmospheric expedition briefing
        Component bar = Component.literal("════════════════════════════════════════════")
                .withStyle(ChatFormatting.DARK_RED);
        for (ServerPlayer p : allPlayers) {
            p.sendSystemMessage(bar);
            p.sendSystemMessage(Component.literal("  🚂 DEAD RECKONING :: ПОЕЗД DR-1047 НА ВИАДУКЕ")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            p.sendSystemMessage(Component.literal("  • Диспетчер: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(dispatcher.getScoreboardName()).withStyle(ChatFormatting.GREEN))
                    .append(Component.literal(" (кабина впереди)").withStyle(ChatFormatting.DARK_GRAY)));
            if (!divers.isEmpty()) {
                StringBuilder names = new StringBuilder();
                for (int i = 0; i < divers.size(); i++) {
                    if (i > 0) names.append(", ");
                    names.append(divers.get(i).getScoreboardName());
                }
                p.sendSystemMessage(Component.literal("  • Ныряльщик: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(names.toString()).withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" (вагон-шлюз, трос закреплён)").withStyle(ChatFormatting.DARK_GRAY)));
            }
            p.sendSystemMessage(Component.literal(
                    "  ⚠ Стена Пустоты ПОКА СПИТ! Она пробудится и начнёт погоню,")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            p.sendSystemMessage(Component.literal(
                    "    как только Диспетчер зайдёт в кабину и двинет рычаг ТЯГИ вперёд!")
                    .withStyle(ChatFormatting.YELLOW));
            p.sendSystemMessage(Component.literal(
                    "  • Управление 3D-кабиной: ПКМ по креслу → наводитесь на рычаги ТЯГА/ТОРМОЗ и крутите колёсико (или ПКМ/ЛКМ)!")
                    .withStyle(ChatFormatting.GRAY));
            p.sendSystemMessage(Component.literal(
                    "  • Клавиша [K] — открыть меню лобби / рестарт.")
                    .withStyle(ChatFormatting.DARK_GRAY));
            p.sendSystemMessage(bar);
            p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 0.85F);
        }
    }

    public static void returnAllToLobby(MinecraftServer server) {
        ServerLevel arena = getArenaLevel(server);
        ensureLobbyBuilt(arena);
        GameStateSavedData state = GameStateSavedData.get(arena);
        VoidWallSavedData wall = VoidWallSavedData.get(arena);
        wall.stop();
        state.resetToLobby();

        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            sendPlayerToLobby(p);
            p.sendSystemMessage(Component.literal("◂ Все игроки возвращены в стартовое лобби.")
                    .withStyle(ChatFormatting.YELLOW));
            p.playNotifySound(SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.7F, 0.9F);
        }
        TrainPhysicsManager.syncTrainStateToAll(arena, state);
        syncLobbyToAll(server);
    }

    private static void setupDispatcherOnTrain(ServerLevel level, ServerPlayer player, BlockPos origin, BlockPos sonarPos) {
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
            data.setLinkedSonarPos(sonarPos);
            data.setSonarHudEnabled(false); // 3D CRT monitor is right in front of the driver; toggle full HUD via RADAR switch!
            PlayerRoleCapability.sync(player);
        }

        BlockPos spawn = origin.offset(TrainBuilder.OFFSET_DISPATCHER_SPAWN);
        player.teleportTo(level, spawn.getX() + 0.5D, spawn.getY() + 0.1D, spawn.getZ() + 0.5D, -90.0F, 8.0F);
        player.setRespawnPosition(level.dimension(), spawn, -90.0F, true, false);
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.resetFallDistance();

        giveIfMissing(player, new ItemStack(Items.COAL, 24));
        giveIfMissing(player, new ItemStack(Items.COOKED_BEEF, 12));
        giveIfMissing(player, new ItemStack(Items.IRON_PICKAXE, 1));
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
            data.setLinkedSonarPos(null);
            data.setSonarHudEnabled(false);
        }

        BlockPos spawn = origin.offset(TrainBuilder.OFFSET_DIVER_SPAWN.getX() - (index % 2), TrainBuilder.OFFSET_DIVER_SPAWN.getY(), 0);
        player.teleportTo(level, spawn.getX() + 0.5D, spawn.getY() + 0.1D, spawn.getZ() + 0.5D, -90.0F, 0.0F);
        player.setRespawnPosition(level.dimension(), spawn, -90.0F, true, false);
        player.setGameMode(GameType.SURVIVAL);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.resetFallDistance();

        giveIfMissing(player, new ItemStack(Items.IRON_SWORD, 1));
        giveIfMissing(player, new ItemStack(Items.IRON_PICKAXE, 1));
        giveIfMissing(player, new ItemStack(Items.SHIELD, 1));
        giveIfMissing(player, new ItemStack(Items.COOKED_BEEF, 16));
        giveIfMissing(player, new ItemStack(Items.TORCH, 32));
        giveIfMissing(player, new ItemStack(Items.COBBLED_DEEPSLATE, 48));
        giveIfMissing(player, new ItemStack(ModItems.SIGNAL_FLARE.get(), 12));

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
