package com.deadreckoning.world;

import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class BaseDriveBlock extends HorizontalDirectionalBlock {
    public static final int MANUAL_STEP_BLOCKS = 4;
    public static final int FUEL_PER_BLOCK = 1;
    public static final long MOVE_COOLDOWN_TICKS = 15L;

    public BaseDriveBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.WEST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit
    ) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        PlayerRole role = PlayerRoleCapability.getRole(serverPlayer);
        if (role == PlayerRole.DIVER && !serverPlayer.isCreative()) {
            serverPlayer.sendSystemMessage(Component.literal(
                    "[Шагоход] Пульт хода доступен только Диспетчеру внутри рубки."
            ).withStyle(ChatFormatting.RED));
            return InteractionResult.CONSUME;
        }

        GameStateSavedData gameState = GameStateSavedData.get(serverLevel);
        // Support refueling the Armored Expedition Train boiler firebox directly!
        if (gameState.isTrainBuilt()) {
            ItemStack held = serverPlayer.getItemInHand(hand);
            int fuelValue = getFuelValue(held);
            if (fuelValue > 0) {
                InteractionResult r = handleRefuel(serverLevel, serverPlayer, gameState, held, fuelValue, pos);
                com.deadreckoning.train.TrainPhysicsManager.syncTrainStateToAll(serverLevel, gameState);
                return r;
            }
            serverPlayer.displayClientMessage(Component.literal(
                    "🔥 Топка DR-1047: " + gameState.getWalkerFuel() + "/" + gameState.getWalkerMaxFuel()
                            + " (ПКМ брикетом или энергоячейкой)"
            ).withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.CONSUME;
        }

        if (!gameState.isWalkerBuilt()) {
            serverPlayer.sendSystemMessage(Component.literal(
                    "[Шагоход] База не зарегистрирована! Нажмите [K] или введите /dr_start."
            ).withStyle(ChatFormatting.YELLOW));
            return InteractionResult.CONSUME;
        }

        // 1. Check if player is holding a fuel item to refuel the engine
        ItemStack held = serverPlayer.getItemInHand(hand);
        int fuelValue = getFuelValue(held);
        if (fuelValue > 0) {
            return handleRefuel(serverLevel, serverPlayer, gameState, held, fuelValue, pos);
        }

        // 2. Shift + Right-Click with empty/non-fuel hand toggles Autopilot (+2 blocks East every 4 sec)
        if (serverPlayer.isShiftKeyDown()) {
            boolean newAuto = !gameState.isAutoDriveEnabled();
            if (newAuto && gameState.getWalkerFuel() < 2 && !serverPlayer.isCreative()) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "[Шагоход] Недостаточно топлива для автопилота! Заправьте пультом (ПКМ углём/деревом/лавой)."
                ).withStyle(ChatFormatting.RED));
                return InteractionResult.CONSUME;
            }
            gameState.setAutoDriveEnabled(newAuto);
            serverPlayer.playNotifySound(
                    newAuto ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.BLOCKS,
                    0.7F,
                    newAuto ? 1.2F : 0.85F
            );
            serverPlayer.sendSystemMessage(Component.literal(
                    newAuto
                            ? "⚙ [Шагоход] АВТОПИЛОТ ВКЛЮЧЁН (шаг +2м на Восток каждые 4с, авто-тормоз перед обрывом)."
                            : "⚙ [Шагоход] Автопилот выключен."
            ).withStyle(newAuto ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
            return InteractionResult.CONSUME;
        }

        // 3. Regular Right-Click drives the walker 4 blocks in the player's horizontal facing direction
        long now = serverLevel.getGameTime();
        if (now - gameState.getLastMoveGameTime() < MOVE_COOLDOWN_TICKS) {
            return InteractionResult.CONSUME;
        }

        Direction look = serverPlayer.getDirection();
        if (look == Direction.WEST) {
            serverPlayer.sendSystemMessage(Component.literal(
                    "[Шагоход] На Западе (-X) Стена Пустоты! Повернитесь на Восток (вперёд), Север или Юг (объезд)."
            ).withStyle(ChatFormatting.YELLOW));
            serverPlayer.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.5F, 0.7F);
            return InteractionResult.CONSUME;
        }

        int dx = look.getStepX() * MANUAL_STEP_BLOCKS;
        int dz = look.getStepZ() * MANUAL_STEP_BLOCKS;
        boolean freeMove = serverPlayer.isCreative();

        WalkerBaseBuilder.MoveResult result = WalkerBaseBuilder.moveWalker(
                serverLevel, gameState, dx, dz, !freeMove, false
        );

        switch (result.status()) {
            case MOVED -> serverPlayer.displayClientMessage(Component.literal(
                    "⚙ Шагоход: шаг " + directionNameRu(look) + " (+" + MANUAL_STEP_BLOCKS + "м) | Топливо: "
                            + gameState.getWalkerFuel() + "/" + gameState.getWalkerMaxFuel()
            ).withStyle(ChatFormatting.GREEN), true);
            case NO_FUEL -> {
                serverPlayer.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.7F, 0.6F);
                serverPlayer.sendSystemMessage(Component.literal(
                        "⚠ [Шагоход] Нет топлива (" + gameState.getWalkerFuel() + "/" + MANUAL_STEP_BLOCKS
                                + ")! Нажмите ПКМ по пульту с углём, брёвнами, досками или ведром лавы."
                ).withStyle(ChatFormatting.RED));
            }
            case CLIFF_BLOCKED -> {
                serverPlayer.playNotifySound(SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 0.55F);
                serverPlayer.sendSystemMessage(Component.literal(
                        "⚠ [Шагоход] ОБРЫВ -" + result.dropDepth()
                                + "м по курсу! Повернитесь на Север или Юг и нажмите ПКМ для объезда."
                ).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
            case UNLOADED -> serverPlayer.sendSystemMessage(Component.literal(
                    "[Шагоход] Чанки впереди ещё загружаются, попробуйте через секунду."
            ).withStyle(ChatFormatting.YELLOW));
            case NOT_BUILT -> serverPlayer.sendSystemMessage(Component.literal(
                    "[Шагоход] База не найдена. Используйте /dr_start."
            ).withStyle(ChatFormatting.RED));
        }

        return InteractionResult.CONSUME;
    }

    private static InteractionResult handleRefuel(
            ServerLevel level,
            ServerPlayer player,
            GameStateSavedData gameState,
            ItemStack held,
            int fuelPerItem,
            BlockPos pos
    ) {
        int space = gameState.getWalkerMaxFuel() - gameState.getWalkerFuel();
        if (space <= 0) {
            player.displayClientMessage(Component.literal(
                    "[Шагоход] Бак полон (" + gameState.getWalkerFuel() + "/" + gameState.getWalkerMaxFuel() + ")."
            ).withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }

        boolean isLavaBucket = held.is(Items.LAVA_BUCKET);
        int itemsToConsume = 1;
        if (player.isShiftKeyDown() && !isLavaBucket) {
            int maxNeeded = (int) Math.ceil((double) space / (double) fuelPerItem);
            itemsToConsume = Math.max(1, Math.min(held.getCount(), maxNeeded));
        }

        int added = gameState.addFuel(itemsToConsume * fuelPerItem);
        if (!player.getAbilities().instabuild) {
            if (isLavaBucket) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            } else {
                held.shrink(itemsToConsume);
            }
        }

        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5F, 1.2F);
        player.displayClientMessage(Component.literal(
                "⛽ Заправлено +" + added + " ед. | Топливо: "
                        + gameState.getWalkerFuel() + "/" + gameState.getWalkerMaxFuel()
        ).withStyle(ChatFormatting.GOLD), true);
        return InteractionResult.CONSUME;
    }

    public static int getFuelValue(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (stack.is(com.deadreckoning.registry.ModItems.COAL_BRIQUETTE.get())) {
            return 22;
        }
        if (stack.is(com.deadreckoning.registry.ModItems.REFINED_FUEL_CELL.get())) {
            return 90;
        }
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL)) {
            return 8;
        }
        if (stack.is(Items.COAL_BLOCK)) {
            return 72;
        }
        if (stack.is(Items.BLAZE_ROD)) {
            return 16;
        }
        if (stack.is(Items.DRIED_KELP_BLOCK)) {
            return 24;
        }
        if (stack.is(Items.LAVA_BUCKET)) {
            return 64;
        }
        if (stack.is(ItemTags.LOGS)) {
            return 4;
        }
        if (stack.is(ItemTags.PLANKS)) {
            return 1;
        }
        return 0;
    }

    private static String directionNameRu(Direction dir) {
        return switch (dir) {
            case EAST -> "на Восток (+X)";
            case NORTH -> "на Север (-Z)";
            case SOUTH -> "на Юг (+Z)";
            case WEST -> "на Запад (-X)";
            default -> dir.getName();
        };
    }
}
