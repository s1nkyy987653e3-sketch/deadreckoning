package com.deadreckoning.world;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.lobby.LobbyBuilder;
import com.deadreckoning.lobby.LobbyManager;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.train.TrainPhysicsManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = DeadReckoningMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class WorldCorridorEventHandler {
    private static final long AUTOPILOT_INTERVAL_TICKS = 80L;
    private static final int AUTOPILOT_STEP_X = 2;

    private WorldCorridorEventHandler() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel arena = LobbyManager.getArenaLevel(player.server);
        LobbyManager.ensureLobbyBuilt(arena);
        GameStateSavedData state = GameStateSavedData.get(arena);

        if (!state.isGameStarted() && !state.isWalkerBuilt()) {
            // Automatically drop joining players directly into the atmospheric Dark Deepslate Lobby!
            LobbyManager.sendPlayerToLobby(player);
            player.sendSystemMessage(Component.literal("═══ DEAD RECKONING :: ABYSSAL RAIL ═══")
                    .withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
            player.sendSystemMessage(Component.literal(
                    "Добро пожаловать в лобби! Команды не нужны:")
                    .withStyle(ChatFormatting.GRAY));
            player.sendSystemMessage(Component.literal(
                    "  • Нажимайте ПКМ по светящимся панелям на стене (START, WALL SPEED, SETTINGS, РОЛИ)")
                    .withStyle(ChatFormatting.RED));
            player.sendSystemMessage(Component.literal(
                    "  • Или используйте Планшет Лобби (ПКМ) / клавишу [K] для открытия меню настроек!")
                    .withStyle(ChatFormatting.GREEN));
        } else {
            LobbyManager.syncLobbyToPlayer(player.server, player);
            if (state.isTrainBuilt()) {
                TrainPhysicsManager.syncTrainStateToAll(arena, state);
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            LobbyManager.syncLobbyToAll(sp.server);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (!(event.level instanceof ServerLevel serverLevel)) {
            return;
        }

        List<ServerPlayer> players = serverLevel.players();
        if (players.isEmpty()) {
            return;
        }

        GameStateSavedData state = GameStateSavedData.get(serverLevel);
        long gameTime = serverLevel.getGameTime();
        boolean isCanyon = serverLevel.getChunkSource().getGenerator() instanceof AbyssCanyonChunkGenerator;

        // Keep lobby players fed & comfortable while configuring settings
        if (!state.isGameStarted() && gameTime % 40L == 0L) {
            for (ServerPlayer p : players) {
                if (LobbyBuilder.isInsideLobby(p.blockPosition())) {
                    p.getFoodData().setFoodLevel(20);
                    if (p.getHealth() < p.getMaxHealth()) {
                        p.setHealth(p.getMaxHealth());
                    }
                }
            }
            if (gameTime % 80L == 0L) {
                LobbyManager.syncLobbyToAll(serverLevel.getServer());
            }
        }

        // Maintain chosen atmospheric rain state in the Abyssal Canyon
        if (isCanyon && gameTime % 200L == 0L) {
            if (state.isRainEnabled() != serverLevel.isRaining()) {
                LobbyManager.applyWeather(serverLevel, state.isRainEnabled());
            }
        }

        // 1. Armored Expedition Train DR-1047 smooth physics & delayed Void Wall awakening
        if (state.isTrainBuilt()) {
            TrainPhysicsManager.tick(serverLevel, state);
        }

        // 2. Dynamic +X POI generation (Canyon side bridges/stations/gates OR legacy wasteland corridor)
        if (state.isPoiGenerationEnabled() && gameTime % 30L == 0L) {
            int maxAnchorX = Integer.MIN_VALUE;
            BlockPos activeOrigin = state.isTrainBuilt() ? state.getTrainOrigin() : state.getWalkerOrigin();
            if (activeOrigin != null) {
                maxAnchorX = activeOrigin.getX();
            }
            for (ServerPlayer player : players) {
                int px = player.blockPosition().getX();
                if (px > maxAnchorX) {
                    maxAnchorX = px;
                }
            }
            if (maxAnchorX != Integer.MIN_VALUE) {
                if (isCanyon || state.isTrainBuilt()) {
                    CanyonPoiGenerator.tickGenerateAhead(serverLevel, state, maxAnchorX, 1);
                } else {
                    WorldCorridorGenerator.tickGenerateAhead(serverLevel, state, maxAnchorX, 1);
                }
            }
        }

        // 3. Legacy Walker Base autopilot stepping (kept compatible for /dr_base)
        if (state.isWalkerBuilt() && state.isAutoDriveEnabled() && gameTime % AUTOPILOT_INTERVAL_TICKS == 0L) {
            WalkerBaseBuilder.MoveResult res = WalkerBaseBuilder.moveWalker(
                    serverLevel, state, AUTOPILOT_STEP_X, 0, true, true
            );

            if (res.status() == WalkerBaseBuilder.MoveStatus.NO_FUEL) {
                state.setAutoDriveEnabled(false);
                broadcastAlert(serverLevel,
                        "⚠ [Шагоход] ТОПЛИВО ЗАКОНЧИЛОСЬ! Автопилот остановлен.",
                        ChatFormatting.RED);
            } else if (res.status() == WalkerBaseBuilder.MoveStatus.CLIFF_BLOCKED) {
                state.setAutoDriveEnabled(false);
                broadcastAlert(serverLevel,
                        "⚠ [Автопилот] ЭКСТРЕННЫЙ ТОРМОЗ! Впереди обрыв -" + res.dropDepth() + "м.",
                        ChatFormatting.GOLD);
            } else if (res.status() == WalkerBaseBuilder.MoveStatus.MOVED && state.getWalkerFuel() <= 16) {
                for (ServerPlayer p : players) {
                    if (PlayerRoleCapability.getRole(p) == PlayerRole.DISPATCHER) {
                        p.displayClientMessage(Component.literal(
                                "⚠ Мало топлива: " + state.getWalkerFuel() + "/" + state.getWalkerMaxFuel() + "!"
                        ).withStyle(ChatFormatting.YELLOW), true);
                    }
                }
            }
        }
    }

    private static void broadcastAlert(ServerLevel level, String text, ChatFormatting color) {
        Component msg = Component.literal(text).withStyle(color, ChatFormatting.BOLD);
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(msg);
            player.playNotifySound(SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.55F, 0.6F);
        }
    }
}
