package com.deadreckoning.train;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * 3D armored locomotive engineer chair. Right-clicking seats the player facing
 * straight down the tracks across the interactive 3D levers, dials, CRT monitor, and line map.
 */
public class CabSeatBlock extends HorizontalDirectionalBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(4.0D, 0.0D, 4.0D, 12.0D, 5.0D, 12.0D),
            Block.box(2.0D, 5.0D, 2.0D, 14.0D, 9.0D, 14.0D)
    );

    public CabSeatBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.EAST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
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
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        Direction facing = state.getValue(FACING);
        // Native Valkyrien Skies 2 ShipMountingEntity when train is running as a VS2 ship!
        if (com.deadreckoning.compat.ValkyrienCompat.tryMountShipSeat(level, pos, player, facing)) {
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.45F, 0.8F);
            player.displayClientMessage(
                    Component.literal("▸ Вы за пультом DR-1047 | Наведите на рычаг ТЯГИ/ТОРМОЗА (колёсико / ПКМ / ЛКМ) | Shift — встать")
                            .withStyle(ChatFormatting.GREEN),
                    true
            );
            return InteractionResult.CONSUME;
        }

        List<SeatEntity> existing = level.getEntitiesOfClass(SeatEntity.class, new AABB(pos).inflate(0.2D));
        SeatEntity seat;
        if (!existing.isEmpty()) {
            seat = existing.get(0);
            if (!seat.getPassengers().isEmpty() && !seat.hasPassenger(player)) {
                player.displayClientMessage(Component.literal("Кресло машиниста уже занято!")
                        .withStyle(ChatFormatting.YELLOW), true);
                return InteractionResult.CONSUME;
            }
        } else {
            seat = new SeatEntity(level, pos);
            level.addFreshEntity(seat);
        }

        float yaw = facing.toYRot();
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        player.setXRot(10.0F);
        if (player instanceof ServerPlayer sp) {
            sp.connection.teleport(seat.getX(), seat.getY(), seat.getZ(), yaw, 10.0F);
        }
        player.startRiding(seat, true);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.45F, 0.8F);
        player.displayClientMessage(
                Component.literal("▸ Вы за пультом DR-1047 | Наведите на рычаг ТЯГИ/ТОРМОЗА (колёсико / ПКМ / ЛКМ) | Shift — встать")
                        .withStyle(ChatFormatting.GREEN),
                true
        );
        return InteractionResult.CONSUME;
    }
}
