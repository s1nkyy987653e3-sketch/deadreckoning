package com.deadreckoning.world;

import com.deadreckoning.registry.ModItems;
import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.sonar.SonarScanner;
import com.deadreckoning.tether.TetherManager;
import com.deadreckoning.wall.VoidWallSavedData;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public final class GameStartCommand {
    public static final double DEFAULT_QUICKSTART_WALL_SPEED = 0.25D;

    private GameStartCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // One-command instant game launcher:
        // /dr_start
        // /dr_start <dispatcher> <diver> [wall_speed]
        dispatcher.register(
                Commands.literal("dr_start")
                        .requires(source -> source.hasPermission(2))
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

        // Walker base utilities: /dr_base <spawn|move|fuel|autopilot|poi>
        dispatcher.register(
                Commands.literal("dr_base")
                        .requires(source -> source.hasPermission(2))
                        .then(Commands.literal("spawn")
                                .executes(ctx -> spawnBaseOnly(ctx.getSource()))
                        )
                        .then(Commands.literal("move")
                                .then(Commands.literal("east").executes(ctx -> moveBaseCmd(ctx.getSource(), Direction.EAST)))
                                .then(Commands.literal("north").executes(ctx -> moveBaseCmd(ctx.getSource(), Direction.NORTH)))
                                .then(Commands.literal("south").executes(ctx -> moveBaseCmd(ctx.getSource(), Direction.SOUTH)))
                                .then(Commands.literal("west").executes(ctx -> moveBaseCmd(ctx.getSource(), Direction.WEST)))
                        )
                        .then(Commands.literal("fuel")
                                .then(Commands.argument("amount", IntegerArgumentType.integer(1, 320))
                                        .executes(ctx -> addFuelCmd(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "amount"))))
                        )
                        .then(Commands.literal("autopilot")
                                .then(Commands.literal("on").executes(ctx -> toggleAutopilotCmd(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> toggleAutopilotCmd(ctx.getSource(), false)))
                        )
                        .then(Commands.literal("poi")
                                .executes(ctx -> spawnPoiAheadCmd(ctx.getSource()))
                        )
        );
    }

    private static int quickStartAuto(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            source.sendFailure(Component.literal("В этом измерении нет игроков."));
            return 0;
        }

        ServerPlayer dispatcher = source.getEntity() instanceof ServerPlayer sp ? sp : players.get(0);
        ServerPlayer diver = null;
        for (ServerPlayer candidate : players) {
            if (candidate != dispatcher) {
                diver = candidate;
                break;
            }
        }
        return startMatch(source, dispatcher, diver, DEFAULT_QUICKSTART_WALL_SPEED);
    }

    private static int startMatch(
            CommandSourceStack source,
            ServerPlayer dispatcher,
            @Nullable ServerPlayer diver,
            double wallSpeed
    ) {
        if (diver != null && diver == dispatcher) {
            source.sendFailure(Component.literal("Диспетчер и Ныряльщик должны быть разными игроками! Для соло-теста введите просто /dr_start."));
            return 0;
        }

        ServerLevel level = source.getLevel();
        int centerX = Mth.floor(dispatcher.getX());
        int centerZ = Mth.floor(dispatcher.getZ());

        // 1. Build the complete Mobile Walker Bunker right at the player's location
        BlockPos origin = WalkerBaseBuilder.buildNewWalker(level, centerX, centerZ);
        BlockPos sonarPos = origin.offset(WalkerBaseBuilder.getSonarOffset());
        BlockPos anchorPos = origin.offset(WalkerBaseBuilder.getTetherAnchorOffset());

        GameStateSavedData gameState = GameStateSavedData.get(level);
        gameState.initializeRun(origin, GameStateSavedData.DEFAULT_START_FUEL);

        // 2. Assign Dispatcher role, teleport inside bunker facing the glowing green Sonar Console
        setupDispatcher(level, dispatcher, origin, sonarPos);

        // 3. Assign Diver role (if second player is online), teleport outside, attach tether, equip kit
        if (diver != null) {
            setupDiver(level, diver, origin, anchorPos);
        }

        // 4. Generate initial expedition POIs ahead on +X in all currently loaded chunks
        int initialSectors = WorldCorridorGenerator.tickGenerateAhead(level, gameState, origin.getX(), 4);

        // 5. Start the Void Wall 100 blocks behind the bunker (West, -X)
        VoidWallSavedData wallData = VoidWallSavedData.get(level);
        wallData.setSpeedBlocksPerSecond(wallSpeed);
        wallData.startAt(origin.getX() + VoidWallSavedData.DEFAULT_START_OFFSET_X);

        // 6. Push immediate sonar sweep to Dispatcher so the HUD populates instantly!
        SonarScanner.sendScanToDispatcher(level, dispatcher, false);

        // 7. Broadcast concise launch summary
        Component divider = Component.literal("════════════════════════════════════════")
                .withStyle(ChatFormatting.GREEN);
        for (ServerPlayer p : level.players()) {
            p.sendSystemMessage(divider);
            p.sendSystemMessage(Component.literal("  DEAD RECKONING :: МИССИЯ ЗАПУЩЕНА!")
                    .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
            p.sendSystemMessage(Component.literal("  • Диспетчер (в рубке): ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(dispatcher.getScoreboardName()).withStyle(ChatFormatting.GREEN)));
            if (diver != null) {
                p.sendSystemMessage(Component.literal("  • Ныряльщик (на тросе): ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(diver.getScoreboardName()).withStyle(ChatFormatting.AQUA)));
            } else {
                p.sendSystemMessage(Component.literal("  • Ныряльщик: ожидается (/dr_role <ник> diver)")
                        .withStyle(ChatFormatting.YELLOW));
            }
            p.sendSystemMessage(Component.literal(String.format(
                    Locale.ROOT,
                    "  • Стена Пустоты: X=%.0f (%.2f бл/с) → бегите на ВОСТОК (+X)!",
                    wallData.getWallX(), wallData.getSpeedBlocksPerSecond()
            )).withStyle(ChatFormatting.LIGHT_PURPLE));
            p.sendSystemMessage(Component.literal(
                    "  • Пульт хода рядом с сонаром: ПКМ — шаг (+4м), Shift+ПКМ — автопилот, ПКМ углём — заправка!"
            ).withStyle(ChatFormatting.GOLD));
            p.sendSystemMessage(Component.literal(
                    "  • Шлюзовая бочка в правой стене: Ныряльщик кладёт лут снаружи, Диспетчер берёт изнутри."
            ).withStyle(ChatFormatting.GRAY));
            p.sendSystemMessage(divider);
            p.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.85F, 1.1F);
        }

        source.sendSuccess(
                () -> Component.literal("[Dead Reckoning] Шагоход построен (" + origin.toShortString()
                        + "), сгенерировано секторов маршрута: " + initialSectors
                        + " (новые появятся автоматически при движении на Восток!).")
                        .withStyle(ChatFormatting.GREEN),
                true
        );
        return 1;
    }

    private static void setupDispatcher(ServerLevel level, ServerPlayer dispatcher, BlockPos origin, BlockPos sonarPos) {
        IPlayerRoleData data = PlayerRoleCapability.get(dispatcher).orElse(null);
        if (data != null) {
            if (data.isTethered()) {
                TetherManager.detachAndUpdateAnchor(dispatcher, data);
            }
            data.setRole(PlayerRole.DISPATCHER);
            data.setOxygen(100.0F);
            data.setExposureTickCounter(0);
            data.setLinkedSonarPos(sonarPos);
            data.setSonarHudEnabled(true);
            PlayerRoleCapability.sync(dispatcher);
        }

        BlockPos spawnPos = origin.offset(WalkerBaseBuilder.getDispatcherSpawnOffset());
        // Yaw -90 faces directly East (+X) toward the Sonar Console and Base Drive Helm!
        dispatcher.teleportTo(level, spawnPos.getX() + 0.5D, spawnPos.getY() + 0.1D, spawnPos.getZ() + 0.5D, -90.0F, 8.0F);
        dispatcher.setRespawnPosition(level.dimension(), spawnPos, -90.0F, true, false);
        dispatcher.setGameMode(GameType.SURVIVAL);
        dispatcher.setHealth(dispatcher.getMaxHealth());
        dispatcher.getFoodData().setFoodLevel(20);
        dispatcher.resetFallDistance();

        giveIfMissing(dispatcher, new ItemStack(Items.COAL, 16));
        giveIfMissing(dispatcher, new ItemStack(Items.COOKED_BEEF, 8));
        giveIfMissing(dispatcher, new ItemStack(Items.IRON_PICKAXE, 1));
    }

    private static void setupDiver(ServerLevel level, ServerPlayer diver, BlockPos origin, BlockPos anchorPos) {
        IPlayerRoleData data = PlayerRoleCapability.get(diver).orElse(null);
        if (data != null) {
            data.setRole(PlayerRole.DIVER);
            data.setOxygen(100.0F);
            data.setOxygenTickCounter(0);
            data.setSuffocationTickCounter(0);
            data.setLinkedSonarPos(null);
        }

        int dx = origin.getX() + WalkerBaseBuilder.getDiverSpawnOffset().getX();
        int dz = origin.getZ() + WalkerBaseBuilder.getDiverSpawnOffset().getZ();
        int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, dx, dz);
        BlockPos diverPos = new BlockPos(dx, Math.max(level.getSeaLevel() + 1, groundY), dz);

        diver.teleportTo(level, diverPos.getX() + 0.5D, diverPos.getY() + 0.1D, diverPos.getZ() + 0.5D, -90.0F, 0.0F);
        diver.setRespawnPosition(level.dimension(), diverPos, -90.0F, true, false);
        diver.setGameMode(GameType.SURVIVAL);
        diver.setHealth(diver.getMaxHealth());
        diver.getFoodData().setFoodLevel(20);
        diver.resetFallDistance();

        // Starter explorer kit
        giveIfMissing(diver, new ItemStack(Items.IRON_PICKAXE, 1));
        giveIfMissing(diver, new ItemStack(Items.IRON_SWORD, 1));
        giveIfMissing(diver, new ItemStack(Items.IRON_AXE, 1));
        giveIfMissing(diver, new ItemStack(Items.SHIELD, 1));
        giveIfMissing(diver, new ItemStack(Items.COOKED_BEEF, 16));
        giveIfMissing(diver, new ItemStack(Items.TORCH, 32));
        giveIfMissing(diver, new ItemStack(Items.COBBLESTONE, 32));
        giveIfMissing(diver, new ItemStack(ModItems.SIGNAL_FLARE.get(), 12));

        // Automatically attach oxygen tether right to the walker's winch!
        if (data != null) {
            TetherManager.attachDiver(diver, data, level, anchorPos);
        }
    }

    private static void giveIfMissing(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().contains(stack)) {
            player.getInventory().add(stack);
        }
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
                        + "). Сгенерировано секторов маршрута: " + sectors + ".")
                        .withStyle(ChatFormatting.GREEN),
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
            source.sendSuccess(
                    () -> Component.literal("[Шагоход] Перемещён на " + BaseDriveBlock.MANUAL_STEP_BLOCKS + "м (" + direction.getName() + ").")
                            .withStyle(ChatFormatting.GREEN),
                    true
            );
            return 1;
        }
        source.sendFailure(Component.literal("[Шагоход] Не удалось переместить: " + res.status()));
        return 0;
    }

    private static int addFuelCmd(CommandSourceStack source, int amount) {
        GameStateSavedData state = GameStateSavedData.get(source.getLevel());
        int added = state.addFuel(amount);
        source.sendSuccess(
                () -> Component.literal("[Шагоход] Добавлено топлива: +" + added
                        + " (всего " + state.getWalkerFuel() + "/" + state.getWalkerMaxFuel() + ").")
                        .withStyle(ChatFormatting.GOLD),
                true
        );
        return 1;
    }

    private static int toggleAutopilotCmd(CommandSourceStack source, boolean on) {
        GameStateSavedData state = GameStateSavedData.get(source.getLevel());
        state.setAutoDriveEnabled(on);
        source.sendSuccess(
                () -> Component.literal("[Шагоход] Автопилот: " + (on ? "ВКЛ" : "ВЫКЛ") + ".")
                        .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                true
        );
        return 1;
    }

    private static int spawnPoiAheadCmd(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        int x = Mth.floor(source.getPosition().x) + 22;
        int z = Mth.floor(source.getPosition().z);
        String name = WorldCorridorGenerator.spawnRandomPoiAt(level, x, z);
        source.sendSuccess(
                () -> Component.literal("[Dead Reckoning] Создана точка интереса: «" + name
                        + "» на координатах X=" + x + ", Z=" + z + ".")
                        .withStyle(ChatFormatting.GOLD),
                true
        );
        return 1;
    }
}
