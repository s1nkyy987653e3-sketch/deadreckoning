package com.deadreckoning.train;

import com.deadreckoning.registry.ModItems;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 3D onboard subsystem junction box ({@code BOILER}, {@code BRAKES}, or {@code SONAR}).
 * Right-click with {@code abyss_scrap} restores +50% integrity immediately (or +18% slow patch with Wrench-Blade!).
 */
public class RepairNodeBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<RepairNodeType> NODE_TYPE = EnumProperty.create("node", RepairNodeType.class);

    private static final VoxelShape SHAPE = Block.box(1.5D, 1.0D, 1.5D, 14.5D, 15.0D, 14.5D);

    public RepairNodeBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.SOUTH)
                .setValue(NODE_TYPE, RepairNodeType.BOILER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, NODE_TYPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RepairNodeBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        return handleRepair(sl, sp, hand, state.getValue(NODE_TYPE), pos);
    }

    public static InteractionResult handleRepair(ServerLevel level, ServerPlayer player, InteractionHand hand,
                                                 RepairNodeType type, BlockPos fxPos) {
        GameStateSavedData state = GameStateSavedData.get(level);
        int hp = state.getSystemHealth(type);
        if (hp >= 100) {
            player.displayClientMessage(Component.literal("✓ Узел [" + type.getLabelRu() + "] исправен (100%)")
                    .withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }

        ItemStack held = player.getItemInHand(hand);
        int restore;
        if (held.is(ModItems.ABYSS_SCRAP.get())) {
            restore = 50;
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
        } else if (held.is(ModItems.WRENCH_BLADE.get())) {
            if (player.getCooldowns().isOnCooldown(ModItems.WRENCH_BLADE.get())) {
                return InteractionResult.CONSUME;
            }
            restore = 18;
            player.getCooldowns().addCooldown(ModItems.WRENCH_BLADE.get(), 35);
            if (!player.getAbilities().instabuild) {
                held.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
            }
        } else {
            player.displayClientMessage(Component.literal(
                    "🔧 [" + type.getLabelRu() + ": " + hp + "%] ПКМ Ломом Бездны (+50%) или Тесаком (+18%)"
            ).withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }

        int newHp = Math.min(100, hp + restore);
        state.setSystemHealth(type, newHp);
        TrainPhysicsManager.syncTrainStateToAll(level, state);

        level.playSound(null, fxPos, newHp >= 100 ? SoundEvents.ANVIL_USE : SoundEvents.SMITHING_TABLE_USE,
                SoundSource.BLOCKS, 0.75F, newHp >= 100 ? 1.25F : 1.0F);
        level.sendParticles(newHp >= 100 ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.ELECTRIC_SPARK,
                fxPos.getX() + 0.5, fxPos.getY() + 0.6, fxPos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.04);

        player.displayClientMessage(Component.literal(
                (newHp >= 100 ? "✓ Починено: " : "🔧 Ремонт ") + type.getLabelRu() + " → " + newHp + "%"
        ).withStyle(newHp >= 100 ? ChatFormatting.GREEN : ChatFormatting.GOLD), true);
        return InteractionResult.CONSUME;
    }
}
