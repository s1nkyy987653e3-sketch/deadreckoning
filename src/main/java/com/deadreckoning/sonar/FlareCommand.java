package com.deadreckoning.sonar;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

import java.util.List;

public final class FlareCommand {
    private FlareCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("dr_flare")
                        .then(Commands.literal("list")
                                .executes(ctx -> listFlares(ctx.getSource()))
                        )
                        .then(Commands.literal("clear")
                                .requires(source -> source.hasPermission(2))
                                .executes(ctx -> clearFlares(ctx.getSource()))
                        )
        );
    }

    private static int listFlares(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        SignalFlareSavedData data = SignalFlareSavedData.get(level);
        long now = level.getGameTime();
        data.pruneExpired(now);

        List<SignalFlareSavedData.FlareEntry> flares = data.getFlares();
        if (flares.isEmpty()) {
            source.sendSuccess(
                    () -> Component.literal("[Радиомаяки] Активных меток нет.").withStyle(ChatFormatting.GRAY),
                    false
            );
            return 0;
        }

        source.sendSuccess(
                () -> Component.literal("[Радиомаяки] Активных меток: " + flares.size())
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                false
        );
        for (int i = 0; i < flares.size(); i++) {
            SignalFlareSavedData.FlareEntry entry = flares.get(i);
            BlockPos pos = entry.pos();
            int index = i + 1;
            int sec = entry.remainingSeconds(now);
            source.sendSuccess(
                    () -> Component.literal("  " + index + ". " + entry.label()
                            + " [" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]"
                            + " — от " + entry.placerName() + " (осталось " + sec + "с)")
                            .withStyle(ChatFormatting.YELLOW),
                    false
            );
        }
        return flares.size();
    }

    private static int clearFlares(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        int removed = SignalFlareSavedData.get(level).clearAll();
        source.sendSuccess(
                () -> Component.literal("[Радиомаяки] Удалено меток: " + removed + ".")
                        .withStyle(ChatFormatting.GREEN),
                true
        );
        return removed;
    }
}
