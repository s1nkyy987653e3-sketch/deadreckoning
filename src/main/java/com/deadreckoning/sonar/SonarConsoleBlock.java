package com.deadreckoning.sonar;

import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.network.OpenSonarScreenPacket;
import com.deadreckoning.role.IPlayerRoleData;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Interactive CRT Sonar Console block.
 * Right-click opens the dedicated {@link com.deadreckoning.client.SonarConsoleScreen} terminal GUI
 * and performs a live scan — keeping the player's HUD completely clear outside the terminal.
 */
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
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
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
        if (role == PlayerRole.DIVER && !serverPlayer.isCreative()) {
            serverPlayer.displayClientMessage(Component.literal("Консоль сонара доступна только Диспетчеру")
                    .withStyle(ChatFormatting.RED), true);
            serverPlayer.playNotifySound(SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 0.5F, 0.7F);
            return InteractionResult.CONSUME;
        }
        if (role == PlayerRole.NONE && !serverPlayer.isCreative()) {
            serverPlayer.displayClientMessage(Component.literal("Выберите роль в лобби [K]")
                    .withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }

        data.setLinkedSonarPos(pos);
        data.setSonarHudEnabled(false);
        PlayerRoleCapability.sync(serverPlayer);

        // Send fresh radar snapshot & open the clean CRT terminal GUI (no chat spam!)
        SonarScanner.sendScanToDispatcher(serverLevel, serverPlayer, false);
        ModNetwork.sendToPlayer(serverPlayer, new OpenSonarScreenPacket());
        serverPlayer.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.55F, 1.35F);
        return InteractionResult.CONSUME;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())
                && !com.deadreckoning.world.WalkerBaseBuilder.isMovingWalker()
                && !com.deadreckoning.train.TrainBuilder.isMovingTrain()
                && level instanceof ServerLevel serverLevel) {
            for (ServerPlayer sp : serverLevel.players()) {
                PlayerRoleCapability.get(sp).ifPresent(d -> {
                    if (pos.equals(d.getLinkedSonarPos())) {
                        d.setLinkedSonarPos(null);
                    }
                });
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
