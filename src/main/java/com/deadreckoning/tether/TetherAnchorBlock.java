package com.deadreckoning.tether;

import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.world.WalkerBaseBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class TetherAnchorBlock extends Block {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public TetherAnchorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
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
        switch (role) {
            case DIVER -> {
                if (data.isTethered()
                        && serverLevel.dimension().equals(data.getTetherDimension())
                        && serverPlayer.isShiftKeyDown()) {
                    TetherManager.manualDetach(serverPlayer, data, serverLevel, pos);
                } else {
                    TetherManager.attachDiver(serverPlayer, data, serverLevel, pos);
                }
            }
            case DISPATCHER -> TetherManager.triggerEmergencyWinch(serverLevel, pos, serverPlayer);
            case NONE -> serverPlayer.displayClientMessage(Component.literal("Выберите роль в лобби [K]")
                    .withStyle(ChatFormatting.YELLOW), true);
        }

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
        if (!state.is(newState.getBlock())
                && !WalkerBaseBuilder.isMovingWalker()
                && !com.deadreckoning.train.TrainBuilder.isMovingTrain()
                && level instanceof ServerLevel serverLevel) {
            com.deadreckoning.world.GameStateSavedData gs = com.deadreckoning.world.GameStateSavedData.get(serverLevel);
            // Never snap the Diver's oxygen tether while DR-1047 is assembling into / moving as a contraption or VS2 ship!
            if (!gs.isTrainAssembled() && !gs.hasVsShip()) {
                TetherManager.onAnchorBroken(serverLevel, pos);
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
