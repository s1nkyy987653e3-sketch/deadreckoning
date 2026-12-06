package com.deadreckoning.wall;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Locale;

public final class VoidWallCommand {
    private VoidWallCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("dr_wall")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("start")
                                .executes(ctx -> startWall(ctx.getSource(), null))
                                .then(Commands.argument("blocks_per_second", DoubleArgumentType.doubleArg(0.0D, 50.0D))
                                        .executes(ctx -> startWall(
                                                ctx.getSource(),
                                                DoubleArgumentType.getDouble(ctx, "blocks_per_second")
                                        )))
                        )
                        .then(Commands.literal("stop")
                                .executes(ctx -> stopWall(ctx.getSource()))
                        )
                        .then(Commands.literal("set_speed")
                                .then(Commands.argument("blocks_per_second", DoubleArgumentType.doubleArg(0.0D, 50.0D))
                                        .executes(ctx -> setSpeed(
                                                ctx.getSource(),
                                                DoubleArgumentType.getDouble(ctx, "blocks_per_second")
                                        )))
                        )
                        .then(Commands.literal("reset")
                                .executes(ctx -> resetWall(ctx.getSource()))
                        )
                        .then(Commands.literal("status")
                                .executes(ctx -> showStatus(ctx.getSource()))
                        )
        );
    }

    private static int startWall(CommandSourceStack source, Double optionalSpeed) {
        ServerLevel level = source.getLevel();
        VoidWallSavedData data = VoidWallSavedData.get(level);

        if (optionalSpeed != null) {
            data.setSpeedBlocksPerSecond(optionalSpeed);
        }

        if (!data.isInitialized()) {
            double startX = computeDefaultStartX(level, source);
            data.startAt(startX);
            broadcast(level, Component.literal(String.format(
                    Locale.ROOT,
                    "⚠ СТЕНА ПУСТОТЫ АКТИВИРОВАНА на X=%.1f (скорость: %.2f бл/с). Двигайтесь на ВОСТОК (+X)!",
                    data.getWallX(),
                    data.getSpeedBlocksPerSecond()
            )).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        } else {
            data.resume();
            broadcast(level, Component.literal(String.format(
                    Locale.ROOT,
                    "⚠ Стена Пустоты возобновила движение с X=%.1f (скорость: %.2f бл/с)!",
                    data.getWallX(),
                    data.getSpeedBlocksPerSecond()
            )).withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.BOLD));
        }

        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Dead Reckoning] Стена запущена: X=%.1f, скорость=%.2f бл/с.",
                        data.getWallX(),
                        data.getSpeedBlocksPerSecond()
                )).withStyle(ChatFormatting.LIGHT_PURPLE),
                true
        );
        return 1;
    }

    private static int stopWall(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        VoidWallSavedData data = VoidWallSavedData.get(level);
        data.stop();

        broadcast(level, Component.literal(String.format(
                Locale.ROOT,
                "[Dead Reckoning] Стена Пустоты остановлена на X=%.1f.",
                data.getWallX()
        )).withStyle(ChatFormatting.YELLOW));

        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Dead Reckoning] Стена остановлена (X=%.1f).",
                        data.getWallX()
                )).withStyle(ChatFormatting.YELLOW),
                true
        );
        return 1;
    }

    private static int setSpeed(CommandSourceStack source, double blocksPerSecond) {
        ServerLevel level = source.getLevel();
        VoidWallSavedData data = VoidWallSavedData.get(level);
        data.setSpeedBlocksPerSecond(blocksPerSecond);

        broadcast(level, Component.literal(String.format(
                Locale.ROOT,
                "[Dead Reckoning] Скорость Стены Пустоты изменена: %.2f блоков/сек.",
                data.getSpeedBlocksPerSecond()
        )).withStyle(ChatFormatting.LIGHT_PURPLE));

        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Dead Reckoning] Установлена скорость стены: %.2f бл/с.",
                        data.getSpeedBlocksPerSecond()
                )).withStyle(ChatFormatting.GREEN),
                true
        );
        return 1;
    }

    private static int resetWall(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        VoidWallSavedData data = VoidWallSavedData.get(level);
        double startX = computeDefaultStartX(level, source);
        data.resetTo(startX);

        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Dead Reckoning] Стена Пустоты сброшена на X=%.1f и остановлена. Используйте /dr_wall start для запуска.",
                        startX
                )).withStyle(ChatFormatting.AQUA),
                true
        );
        return 1;
    }

    private static int showStatus(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        VoidWallSavedData data = VoidWallSavedData.get(level);
        String state = data.isActive() ? "АКТИВНА" : (data.isInitialized() ? "ОСТАНОВЛЕНА" : "НЕ ЗАПУЩЕНА");
        source.sendSuccess(
                () -> Component.literal(String.format(
                        Locale.ROOT,
                        "[Dead Reckoning] Стена Пустоты: %s | X=%.1f | Скорость=%.2f бл/с",
                        state,
                        data.getWallX(),
                        data.getSpeedBlocksPerSecond()
                )).withStyle(ChatFormatting.LIGHT_PURPLE),
                false
        );
        return 1;
    }

    private static double computeDefaultStartX(ServerLevel level, CommandSourceStack source) {
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return source.getPosition().x + VoidWallSavedData.DEFAULT_START_OFFSET_X;
        }
        double minX = Double.POSITIVE_INFINITY;
        for (ServerPlayer player : players) {
            if (player.getX() < minX) {
                minX = player.getX();
            }
        }
        return Math.floor(minX) + VoidWallSavedData.DEFAULT_START_OFFSET_X;
    }

    private static void broadcast(ServerLevel level, Component message) {
        for (ServerPlayer player : level.players()) {
            player.sendSystemMessage(message);
        }
    }
}
