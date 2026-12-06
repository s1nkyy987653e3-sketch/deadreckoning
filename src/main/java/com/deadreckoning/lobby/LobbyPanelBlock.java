package com.deadreckoning.lobby;

import com.deadreckoning.client.ClientPacketHandlers;
import com.deadreckoning.network.LobbyActionPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.jetbrains.annotations.Nullable;

/**
 * Interactive dark-deepslate 3D lobby monument display block.
 * Works directly in Survival mode without commands or OP permissions!
 */
public class LobbyPanelBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public LobbyPanelBlock(Properties properties) {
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
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LobbyPanelBlockEntity(pos, state);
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
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof LobbyPanelBlockEntity panel)) {
            return InteractionResult.PASS;
        }
        LobbyPanelType type = panel.getPanelType();

        if (level.isClientSide) {
            if (type == LobbyPanelType.OPEN_MENU || type == LobbyPanelType.BANNER_SETTINGS || type == LobbyPanelType.BANNER_SPEED) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientPacketHandlers::openLobbyMenu);
            }
            return InteractionResult.SUCCESS;
        }

        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        switch (type) {
            case START -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.START_GAME, 0);
            case SPEED_SLOW -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.SET_WALL_SPEED, 0);
            case SPEED_NORMAL -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.SET_WALL_SPEED, 1);
            case SPEED_FAST -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.SET_WALL_SPEED, 2);
            case SPEED_INSANE -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.SET_WALL_SPEED, 3);
            case TOGGLE_PVP -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.TOGGLE_PVP, 0);
            case TOGGLE_SWITCHES -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.TOGGLE_SWITCHES, 0);
            case TOGGLE_TRAPS -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.TOGGLE_TRAPS, 0);
            case CYCLE_FUEL -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.CYCLE_FUEL, 0);
            case ROLE_DISPATCHER -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.PICK_DISPATCHER, 0);
            case ROLE_DIVER -> LobbyManager.handleAction(serverLevel, serverPlayer, LobbyActionPacket.Action.PICK_DIVER, 0);
            case OPEN_MENU, BANNER_SETTINGS, BANNER_SPEED -> LobbyManager.syncLobbyToAll(serverLevel.getServer());
            case RULES, INFO -> {
                // Informational glowing plaque — also syncs state
                LobbyManager.syncLobbyToPlayer(serverLevel.getServer(), serverPlayer);
            }
        }
        return InteractionResult.CONSUME;
    }
}
