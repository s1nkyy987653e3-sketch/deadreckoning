package com.deadreckoning.role;

import com.deadreckoning.tether.TetherManager;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class RoleCommand {
    private RoleCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                Commands.literal("dr_role")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(ctx -> queryRole(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))
                                .then(Commands.literal("dispatcher")
                                        .executes(ctx -> assignRole(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                PlayerRole.DISPATCHER
                                        )))
                                .then(Commands.literal("diver")
                                        .executes(ctx -> assignRole(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                PlayerRole.DIVER
                                        )))
                                .then(Commands.literal("none")
                                        .executes(ctx -> assignRole(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                PlayerRole.NONE
                                        )))
                        )
        );
    }

    private static int queryRole(CommandSourceStack source, ServerPlayer target) {
        PlayerRole role = PlayerRoleCapability.getRole(target);
        source.sendSuccess(
                () -> Component.literal("[Dead Reckoning] Роль игрока ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(target.getScoreboardName()).withStyle(ChatFormatting.WHITE))
                        .append(Component.literal(": " + role.getDisplayName() + " (" + role.getId() + ")")
                                .withStyle(colorForRole(role))),
                false
        );
        return 1;
    }

    private static int assignRole(CommandSourceStack source, ServerPlayer target, PlayerRole newRole) {
        IPlayerRoleData data = PlayerRoleCapability.get(target).orElse(null);
        if (data == null) {
            source.sendFailure(Component.literal("Не удалось получить данные роли игрока."));
            return 0;
        }

        if (data.isTethered() && newRole != PlayerRole.DIVER) {
            TetherManager.detachAndUpdateAnchor(target, data);
        }

        data.setRole(newRole);
        data.setExposureTickCounter(0);
        data.setOxygenTickCounter(0);
        data.setSuffocationTickCounter(0);
        data.setOxygen(100.0F);

        if (newRole == PlayerRole.DISPATCHER) {
            data.setSonarHudEnabled(true);
        }

        PlayerRoleCapability.sync(target);

        source.sendSuccess(
                () -> Component.literal("[Dead Reckoning] Игроку ")
                        .withStyle(ChatFormatting.GOLD)
                        .append(Component.literal(target.getScoreboardName()).withStyle(ChatFormatting.WHITE))
                        .append(Component.literal(" назначена роль: ").withStyle(ChatFormatting.GOLD))
                        .append(Component.literal(newRole.getDisplayName()).withStyle(colorForRole(newRole))),
                true
        );

        sendRoleBriefing(target, newRole);
        return 1;
    }

    private static void sendRoleBriefing(ServerPlayer player, PlayerRole role) {
        switch (role) {
            case DISPATCHER -> {
                player.sendSystemMessage(Component.literal("═══ ВАША РОЛЬ: ДИСПЕТЧЕР ═══")
                        .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
                player.sendSystemMessage(Component.literal(
                        "• Оставайтесь внутри закрытой рубки! Открытое небо вызывает слепоту, тошноту и урон.")
                        .withStyle(ChatFormatting.GRAY));
                player.sendSystemMessage(Component.literal(
                        "• В помещении вы получаете Спешку II для крафта и работы с механизмами.")
                        .withStyle(ChatFormatting.GRAY));
                player.sendSystemMessage(Component.literal(
                        "• ПКМ по Консоли Сонара: сканирование (Shift+ПКМ — вкл/выкл HUD). ПКМ по Якорю-лебёдке: экстренно вытянуть Ныряльщика!")
                        .withStyle(ChatFormatting.GRAY));
            }
            case DIVER -> {
                player.sendSystemMessage(Component.literal("═══ ВАША РОЛЬ: НЫРЯЛЬЩИК ═══")
                        .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                player.sendSystemMessage(Component.literal(
                        "• Вы получили постоянные Скорость и Прыгучесть, но не можете использовать верстак и печи.")
                        .withStyle(ChatFormatting.GRAY));
                player.sendSystemMessage(Component.literal(
                        "• ПКМ по Якорю-лебёдке: пристегнуть кислородный трос (макс. 60м, обрыв > 70м).")
                        .withStyle(ChatFormatting.GRAY));
                player.sendSystemMessage(Component.literal(
                        "• Используйте Радиомаяк (ПКМ по блоку/сундуку), чтобы подсветить цель Диспетчеру.")
                        .withStyle(ChatFormatting.GRAY));
            }
            case NONE -> player.sendSystemMessage(Component.literal(
                    "[Dead Reckoning] Ваша роль сброшена. Ограничения сняты.")
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    private static ChatFormatting colorForRole(PlayerRole role) {
        return switch (role) {
            case DISPATCHER -> ChatFormatting.GREEN;
            case DIVER -> ChatFormatting.AQUA;
            case NONE -> ChatFormatting.YELLOW;
        };
    }
}
