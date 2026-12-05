package com.deadreckoning.sonar;

import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.world.WalkerBaseBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class SonarConsoleBlock extends HorizontalDirectionalBlock {
    public SonarConsoleBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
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

        IPlayerRoleData data = PlayerRoleCapability.get(serverPlayer).orElse(null);
        if (data == null) {
            return InteractionResult.PASS;
        }

        PlayerRole role = data.getRole();
        if (role == PlayerRole.DIVER) {
            serverPlayer.sendSystemMessage(Component.literal(
                    "[Сонар] Консоль откалибрована только для Диспетчера."
            ).withStyle(ChatFormatting.RED));
            return InteractionResult.CONSUME;
        }
        if (role == PlayerRole.NONE) {
            serverPlayer.sendSystemMessage(Component.literal(
                    "[Сонар] Сначала назначьте роль командой /dr_role <игрок> <dispatcher|diver>."
            ).withStyle(ChatFormatting.YELLOW));
            return InteractionResult.CONSUME;
        }

        data.setLinkedSonarPos(pos);

        if (serverPlayer.isShiftKeyDown()) {
            boolean newState = !data.isSonarHudEnabled();
            data.setSonarHudEnabled(newState);
            PlayerRoleCapability.sync(serverPlayer);
            serverPlayer.playNotifySound(
                    newState ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.BLOCKS,
                    0.5F,
                    1.5F
            );
            serverPlayer.sendSystemMessage(Component.literal(
                    "[Сонар] HUD-радар на экране: " + (newState ? "ВКЛЮЧЁН" : "ВЫКЛЮЧЕН") + "."
            ).withStyle(newState ? ChatFormatting.GREEN : ChatFormatting.YELLOW));
            if (newState) {
                SonarScanner.sendScanToDispatcher(serverLevel, serverPlayer, false);
            }
            return InteractionResult.CONSUME;
        }

        data.setSonarHudEnabled(true);
        PlayerRoleCapability.sync(serverPlayer);

        serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.85F, 1.55F);
        serverPlayer.playNotifySound(SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.65F, 1.7F);

        SonarScanner.sendScanToDispatcher(serverLevel, serverPlayer, true);
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(
            BlockState state,
            Level level,
            BlockPos pos,
            BlockState newState,
            boolean isMoving
    ) {
        if (!state.is(newState.getBlock()) && !WalkerBaseBuilder.isMovingWalker() && level instanceof ServerLevel serverLevel) {
            for (ServerPlayer player : serverLevel.players()) {
                PlayerRoleCapability.get(player).ifPresent(data -> {
                    if (pos.equals(data.getLinkedSonarPos())) {
                        data.setLinkedSonarPos(null);
                    }
                });
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
