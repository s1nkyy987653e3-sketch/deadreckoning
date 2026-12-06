package com.deadreckoning.train;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Ergonomic right-side angled 3D cab switchboard panel mounted directly beside the driver's seat
 * (offset {@code (4, 1, 1)}, facing {@link Direction#NORTH} inward toward the seat!).
 * Holds all 8 large backlit tactile switches: HEADLIGHTS, CAB LIGHT, WIPER, HORN,
 * SAND, DOORS, WINCH, and RADAR — easy to click while seated!
 */
public class CabSwitchPanelBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final VoxelShape SHAPE_NORTH = Block.box(0.5D, 0.0D, 6.0D, 15.5D, 15.0D, 16.0D);
    private static final VoxelShape SHAPE_SOUTH = Block.box(0.5D, 0.0D, 0.0D, 15.5D, 15.0D, 10.0D);
    private static final VoxelShape SHAPE_WEST  = Block.box(6.0D, 0.0D, 0.5D, 16.0D, 15.0D, 15.5D);
    private static final VoxelShape SHAPE_EAST  = Block.box(0.0D, 0.0D, 0.5D, 10.0D, 15.0D, 15.5D);

    public CabSwitchPanelBlock(Properties properties) {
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
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> SHAPE_NORTH;
        };
    }

    @Override
    @SuppressWarnings("deprecation")
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CabSwitchPanelBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        // Precise per-button interaction handled by CabControlClientHandler + CabControlPacket
        return InteractionResult.SUCCESS;
    }
}
