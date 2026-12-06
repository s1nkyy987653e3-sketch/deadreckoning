package com.deadreckoning.train;

import com.deadreckoning.world.CanyonPoiGenerator;
import com.deadreckoning.world.GameStateSavedData;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Interactive trackside railway switch box. Flipping it clears the nearby viaduct signal gate
 * barricade and switches its semaphore lamps from RED to GREEN so the expedition train can pass.
 */
public class TrackSwitchBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape SHAPE = Block.box(3.0D, 0.0D, 3.0D, 13.0D, 15.0D, 13.0D);

    public TrackSwitchBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.WEST)
                .setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection().getOpposite())
                .setValue(OPEN, false);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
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
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }
        if (state.getValue(OPEN)) {
            player.displayClientMessage(Component.literal("✓ Стрелка уже переведена — путь открыт!")
                    .withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }

        serverLevel.setBlock(pos, state.setValue(OPEN, true), Block.UPDATE_ALL);
        serverLevel.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0F, 0.7F);
        serverLevel.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.9F, 0.85F);

        int gateX = CanyonPoiGenerator.openGateNear(serverLevel, pos.getX());
        GameStateSavedData gameState = GameStateSavedData.get(serverLevel);
        gameState.clearGateAt(gateX);
        gameState.clearGateAt(pos.getX());
        // Auto-release emergency/safety brake engaged when the locomotive halted at this closed gate!
        boolean releasedBrake = false;
        if (gameState.getBrake() >= 2 && Math.abs(gameState.getVelocityBps()) < 0.15F) {
            gameState.setBrake(0);
            releasedBrake = true;
        }
        TrainPhysicsManager.syncTrainStateToAll(serverLevel, gameState);

        String extra = releasedBrake ? " Тормоз отпущен — можно ехать!" : " Можно ехать!";
        Component alert = Component.literal("✓ [СЕМАФОР] " + player.getScoreboardName()
                + " перевёл стрелку (X=" + gateX + ")! Барьер открыт, сигнал ЗЕЛЁНЫЙ!" + extra)
                .withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD);
        for (ServerPlayer sp : serverLevel.players()) {
            sp.sendSystemMessage(alert);
            sp.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.9F, 1.25F);
        }
        return InteractionResult.CONSUME;
    }
}
