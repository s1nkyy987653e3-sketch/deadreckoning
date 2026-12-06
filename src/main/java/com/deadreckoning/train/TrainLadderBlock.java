package com.deadreckoning.train;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Self-supporting industrial boarding ladder («Бортовая лестница DR») with dark riveted steel rails
 * and bright amber anti-slip rungs. Unlike vanilla wooden ladders, it does NOT break when hanging down
 * beside an elevated train carriage so crew members can effortlessly climb back aboard from the viaduct!
 */
public class TrainLadderBlock extends HorizontalDirectionalBlock {
    // FACING points OUTWARD from the carriage wall toward the climbing player.
    private static final VoxelShape NORTH_SHAPE = Block.box(1.0D, 0.0D, 12.0D, 15.0D, 16.0D, 16.0D);
    private static final VoxelShape SOUTH_SHAPE = Block.box(1.0D, 0.0D, 0.0D, 15.0D, 16.0D, 4.0D);
    private static final VoxelShape WEST_SHAPE  = Block.box(12.0D, 0.0D, 1.0D, 16.0D, 16.0D, 15.0D);
    private static final VoxelShape EAST_SHAPE  = Block.box(0.0D, 0.0D, 1.0D, 4.0D, 16.0D, 15.0D);

    public TrainLadderBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        if (face.getAxis().isHorizontal()) {
            return this.defaultBlockState().setValue(FACING, face);
        }
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH_SHAPE;
            case WEST -> WEST_SHAPE;
            case EAST -> EAST_SHAPE;
            default -> NORTH_SHAPE;
        };
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        // Non-solid collision prevents hanging train boarding ladders from snagging viaduct sleepers/signs in VS2!
        // Players still climb smoothly via isLadder() and click/highlight the full 3D getShape().
        return net.minecraft.world.phys.shapes.Shapes.empty();
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        // Freestanding steel side-ladder: safe when mounted on train hull, hanging to viaduct, or inside VS2 ship!
        return true;
    }
}
