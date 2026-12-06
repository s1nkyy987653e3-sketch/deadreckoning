package com.deadreckoning.world;

import com.deadreckoning.lobby.LobbyManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

public final class GameStartCommand {
    public static final double DEFAULT_QUICKSTART_WALL_SPEED = 0.85D;

    private GameStartCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // /dr_ending [all] — replays the full voiced Russian Ending Lore Cutscene mini-film!
        dispatcher.register(
                Commands.literal("dr_ending")
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            ServerLevel arena = LobbyManager.getArenaLevel(src.getServer());
                            GameStateSavedData gs = GameStateSavedData.get(arena);
                            int dist = Math.max(gs.getDistanceTraveled(), gs.getTargetDistanceMeters());
                            com.deadreckoning.network.PlayEndingCutscenePacket pkt =
                                    new com.deadreckoning.network.PlayEndingCutscenePacket(
                                            dist, gs.getTargetDistanceMeters(),
                                            gs.getDifficulty().getTitleRu(),
                                            Math.max(1, src.getServer().getPlayerCount()));
                            if (src.getEntity() instanceof ServerPlayer sp) {
                                com.deadreckoning.network.ModNetwork.sendToPlayer(sp, pkt);
                                return 1;
                            }
                            for (ServerPlayer sp : src.getServer().getPlayerList().getPlayers()) {
                                com.deadreckoning.network.ModNetwork.sendToPlayer(sp, pkt);
                            }
                            return 1;
                        })
                        .then(Commands.literal("all")
                                .executes(ctx -> {
                                    CommandSourceStack src = ctx.getSource();
                                    ServerLevel arena = LobbyManager.getArenaLevel(src.getServer());
                                    GameStateSavedData gs = GameStateSavedData.get(arena);
                                    int dist = Math.max(gs.getDistanceTraveled(), gs.getTargetDistanceMeters());
                                    com.deadreckoning.network.PlayEndingCutscenePacket pkt =
                                            new com.deadreckoning.network.PlayEndingCutscenePacket(
                                                    dist, gs.getTargetDistanceMeters(),
                                                    gs.getDifficulty().getTitleRu(),
                                                    Math.max(1, src.getServer().getPlayerCount()));
                                    for (ServerPlayer sp : src.getServer().getPlayerList().getPlayers()) {
                                        com.deadreckoning.network.ModNetwork.sendToPlayer(sp, pkt);
                                    }
                                    return 1;
                                }))
        );

        // /dr_lobby — works for any player (permission 0) to teleport back to the start lobby!
        dispatcher.register(
                Commands.literal("dr_lobby")
                        .executes(ctx -> {
                            CommandSourceStack src = ctx.getSource();
                            if (src.getEntity() instanceof ServerPlayer sp) {
                                LobbyManager.sendPlayerToLobby(sp);
                                src.sendSuccess(() -> Component.literal("[Лобби] Телепортация в стартовое лобби.")
                                        .withStyle(ChatFormatting.GREEN), false);
                                return 1;
                            }
                            LobbyManager.returnAllToLobby(src.getServer());
                            return 1;
                        })
                        .then(Commands.literal("all")
                                .executes(ctx -> {
                                    LobbyManager.returnAllToLobby(ctx.getSource().getServer());
                                    return 1;
                                }))
        );

        // /dr_start [<dispatcher> <diver> [wall_speed]] — launches the Abyssal Rail Train expedition
        dispatcher.register(
                Commands.literal("dr_start")
                        .executes(ctx -> quickStartAuto(ctx.getSource()))
                        .then(Commands.argument("dispatcher", EntityArgument.player())
                                .then(Commands.argument("diver", EntityArgument.player())
                                        .executes(ctx -> startMatch(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "dispatcher"),
                                                EntityArgument.getPlayer(ctx, "diver"),
                                                DEFAULT_QUICKSTART_WALL_SPEED
                                        ))
                                        .then(Commands.argument("wall_speed", DoubleArgumentType.doubleArg(0.0D, 10.0D))
                                                .executes(ctx -> startMatch(
                                                        ctx.getSource(),
                                                        EntityArgument.getPlayer(ctx, "dispatcher"),
                                                        EntityArgument.getPlayer(ctx, "diver"),
                                                        DoubleArgumentType.getDouble(ctx, "wall_speed")
                                                )))
                                )
                        )
        );

        // Legacy/utility /dr_base <spawn|move|fuel|autopilot|poi>
        dispatcher.register(
                Commands.literal("dr_base")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("spawn").executes(ctx -> spawnBaseOnly(ctx.getSource())))
                        .then(Commands.literal("move")
                                .then(Commands.literal("east").executes(ctx -> moveBaseCmd(ctx.getSource(), Direction.EAST)))
                                .then(Commands.literal("north").executes(ctx -> moveBaseCmd(ctx.getSource(), Direction.NORTH)))
                                .then(Commands.literal("south").executes(ctx -> moveBaseCmd(ctx.getSource(), Direction.SOUTH)))
                                .then(Commands.literal("west").executes(ctx -> moveBaseCmd(ctx.getSource(), Direction.WEST)))
                        )
                        .then(Commands.literal("fuel")
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 500))
                                        .executes(ctx -> addFuelCmd(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "amount"))))
                        )
                        .then(Commands.literal("autopilot")
                                .then(Commands.literal("on").executes(ctx -> toggleAutopilotCmd(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> toggleAutopilotCmd(ctx.getSource(), false)))
                        )
                        .then(Commands.literal("poi").executes(ctx -> spawnPoiAheadCmd(ctx.getSource())))
        );
    }

    private static int quickStartAuto(CommandSourceStack source) {
        ServerLevel arena = LobbyManager.getArenaLevel(source.getServer());
        GameStateSavedData state = GameStateSavedData.get(arena);
        ServerPlayer initiator = source.getEntity() instanceof ServerPlayer sp ? sp : null;
        LobbyManager.startExpedition(source.getServer(), initiator, null, null, state.getWallSpeedBpsFromPreset());
        return 1;
    }

    private static int startMatch(CommandSourceStack source, ServerPlayer dispatcher,
                                  @Nullable ServerPlayer diver, double wallSpeed) {
        if (diver != null && diver == dispatcher) {
            source.sendFailure(Component.literal("Диспетчер и Ныряльщик должны быть разными игроками! Для соло введите /dr_start."));
            return 0;
        }
        LobbyManager.startExpedition(source.getServer(), dispatcher, dispatcher, diver, wallSpeed);
        return 1;
    }

    private static int spawnBaseOnly(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        int cx = Mth.floor(source.getPosition().x);
        int cz = Mth.floor(source.getPosition().z);
        BlockPos origin = WalkerBaseBuilder.buildNewWalker(level, cx, cz);

        GameStateSavedData state = GameStateSavedData.get(level);
        state.setWalkerOrigin(origin);
        if (!state.isPoiGenerationEnabled()) {
            state.enablePoiGenerationFrom(origin.getX(), origin.getZ());
        }
        int sectors = WorldCorridorGenerator.tickGenerateAhead(level, state, origin.getX(), 3);
        source.sendSuccess(
                () -> Component.literal("[Шагоход] База построена в (" + origin.toShortString()
                        + "), секторов: " + sectors + ".").withStyle(ChatFormatting.GREEN),
                true
        );
        return 1;
    }

    private static int moveBaseCmd(CommandSourceStack source, Direction direction) {
        ServerLevel level = source.getLevel();
        GameStateSavedData state = GameStateSavedData.get(level);
        int dx = direction.getStepX() * BaseDriveBlock.MANUAL_STEP_BLOCKS;
        int dz = direction.getStepZ() * BaseDriveBlock.MANUAL_STEP_BLOCKS;
        WalkerBaseBuilder.MoveResult res = WalkerBaseBuilder.moveWalker(level, state, dx, dz, false, false);
        if (res.status() == WalkerBaseBuilder.MoveStatus.MOVED) {
            source.sendSuccess(() -> Component.literal("[Шагоход] Перемещён (" + direction.getName() + ").")
                    .withStyle(ChatFormatting.GREEN), true);
            return 1;
        }
        source.sendFailure(Component.literal("[Шагоход] Не удалось переместить: " + res.status()));
        return 0;
    }

    private static int addFuelCmd(CommandSourceStack source, int amount) {
        ServerLevel level = source.getLevel();
        GameStateSavedData state = GameStateSavedData.get(level);
        int added = state.addFuel(amount);
        source.sendSuccess(() -> Component.literal("[Топливо] +" + added
                + " (всего " + state.getWalkerFuel() + "/" + state.getWalkerMaxFuel() + ").")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int toggleAutopilotCmd(CommandSourceStack source, boolean on) {
        GameStateSavedData state = GameStateSavedData.get(source.getLevel());
        state.setAutoDriveEnabled(on);
        source.sendSuccess(() -> Component.literal("[Автопилот] " + (on ? "ВКЛ" : "ВЫКЛ") + ".")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int spawnPoiAheadCmd(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        int x = Mth.floor(source.getPosition().x) + 22;
        int z = Mth.floor(source.getPosition().z);
        String name = WorldCorridorGenerator.spawnRandomPoiAt(level, x, z);
        source.sendSuccess(() -> Component.literal("[Dead Reckoning] Создана точка интереса: «" + name
                + "» (X=" + x + ", Z=" + z + ").").withStyle(ChatFormatting.GOLD), true);
        return 1;
    }
}
