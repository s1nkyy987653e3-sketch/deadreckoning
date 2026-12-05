package com.deadreckoning.world;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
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
    private static final long AUTOPILOT_INTERVAL_TICKS = 80L; // +2 blocks every 4s = 0.5 blocks/sec
    private static final int AUTOPILOT_STEP_X = 2;

    private WorldCorridorEventHandler() {
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ServerLevel level = player.serverLevel();
        GameStateSavedData state = GameStateSavedData.get(level);
        if (state.isGameStarted() || state.isWalkerBuilt()) {
            return;
        }

        MutableComponent quickBtn = Component.literal("[ ▶ АВТОСТАРТ (/dr_start) ]")
                .withStyle(style -> style
                        .withColor(ChatFormatting.GREEN)
                        .withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/dr_start"))
                        .withHoverEvent(new HoverEvent(
                                HoverEvent.Action.SHOW_TEXT,
                                Component.literal("Построит шагоход, выдаст роли и лут, создаст руины и запустит Стену Пустоты!")
                        )));

        MutableComponent chooseBtn = Component.literal("[ 👥 ВЫБРАТЬ РОЛИ ]")
                .withStyle(style -> style
                        .withColor(ChatFormatting.AQUA)
                        .withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/dr_start "))
                        .withHoverEvent(new HoverEvent(
                                HoverEvent.Action.SHOW_TEXT,
                                Component.literal("Подставит /dr_start <диспетчер> <ныряльщик> [скорость_стены]")
                        )));

        player.sendSystemMessage(Component.literal("═══ DEAD RECKONING :: ГОТОВО К ЗАПУСКУ ═══")
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        player.sendSystemMessage(Component.literal(
                "Ничего строить вручную не нужно! Нажмите кнопку ниже (когда друг зайдёт в мир):")
                .withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(Component.literal("  ").append(quickBtn).append(Component.literal("   ")).append(chooseBtn));
        player.sendSystemMessage(Component.literal(
                "Или введите: /dr_start <ник_диспетчера> <ник_ныряльщика> [скорость]")
                .withStyle(ChatFormatting.DARK_GRAY));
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

        // 1. Dynamically generate upcoming POIs along +X corridor inside loaded chunks
        if (state.isPoiGenerationEnabled() && gameTime % 40L == 0L) {
            int maxAnchorX = Integer.MIN_VALUE;
            BlockPos walkerOrigin = state.getWalkerOrigin();
            if (walkerOrigin != null) {
                maxAnchorX = walkerOrigin.getX();
            }
            for (ServerPlayer player : players) {
                int px = player.blockPosition().getX();
                if (px > maxAnchorX) {
                    maxAnchorX = px;
                }
            }
            if (maxAnchorX != Integer.MIN_VALUE) {
                WorldCorridorGenerator.tickGenerateAhead(serverLevel, state, maxAnchorX, 1);
            }
        }

        // 2. Walker Autopilot stepping (+2 blocks East every 4 seconds)
        if (state.isWalkerBuilt() && state.isAutoDriveEnabled() && gameTime % AUTOPILOT_INTERVAL_TICKS == 0L) {
            WalkerBaseBuilder.MoveResult res = WalkerBaseBuilder.moveWalker(
                    serverLevel, state, AUTOPILOT_STEP_X, 0, true, true
            );

            if (res.status() == WalkerBaseBuilder.MoveStatus.NO_FUEL) {
                state.setAutoDriveEnabled(false);
                broadcastAlert(serverLevel,
                        "⚠ [Шагоход] ТОПЛИВО ЗАКОНЧИЛОСЬ! Автопилот остановлен. Заправьте пульт углём/деревом!",
                        ChatFormatting.RED);
            } else if (res.status() == WalkerBaseBuilder.MoveStatus.CLIFF_BLOCKED) {
                state.setAutoDriveEnabled(false);
                broadcastAlert(serverLevel,
                        "⚠ [Автопилот] ЭКСТРЕННЫЙ ТОРМОЗ! Впереди обрыв -" + res.dropDepth()
                                + "м. Диспетчер, отверните на Север или Юг!",
                        ChatFormatting.GOLD);
            } else if (res.status() == WalkerBaseBuilder.MoveStatus.MOVED && state.getWalkerFuel() <= 16) {
                for (ServerPlayer p : players) {
                    if (PlayerRoleCapability.getRole(p) == PlayerRole.DISPATCHER) {
                        p.displayClientMessage(Component.literal(
                                "⚠ Мало топлива шагохода: " + state.getWalkerFuel() + "/" + state.getWalkerMaxFuel() + "!"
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
