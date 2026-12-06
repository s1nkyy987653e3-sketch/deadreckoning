package com.deadreckoning.train;

import com.deadreckoning.item.LoreCassetteItem;
import com.deadreckoning.registry.ModItems;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * High-visibility armored orange-and-charcoal 3D Flight Recorder («Чёрный ящик»)
 * spawned in canyon vaults & stations. Right-click cracks it open to salvage a voiced
 * lore cassette (#01..#04) plus Abyss Scrap & rare Abyss Core!
 */
public class BlackBoxBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty OPENED = BooleanProperty.create("opened");
    public static final IntegerProperty CASSETTE = IntegerProperty.create("cassette", 1, 4);

    private static final VoxelShape SHAPE = Block.box(2.0D, 0.0D, 3.0D, 14.0D, 9.0D, 13.0D);

    public BlackBoxBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(OPENED, false)
                .setValue(CASSETTE, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPENED, CASSETTE);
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
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.PASS;
        }
        if (state.getValue(OPENED)) {
            sp.displayClientMessage(Component.literal("Чёрный ящик уже вскрыт").withStyle(ChatFormatting.DARK_GRAY), true);
            return InteractionResult.CONSUME;
        }

        int tapeId = state.getValue(CASSETTE);
        sl.setBlock(pos, state.setValue(OPENED, true), Block.UPDATE_ALL);

        ItemStack tape = LoreCassetteItem.createStackForId(tapeId);
        ItemStack scrap = new ItemStack(ModItems.ABYSS_SCRAP.get(), 3 + sl.random.nextInt(3));
        giveOrDrop(sp, tape);
        giveOrDrop(sp, scrap);
        if (sl.random.nextFloat() < 0.45F) {
            giveOrDrop(sp, new ItemStack(ModItems.ABYSS_CORE.get(), 1));
        }

        sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.9F, 0.95F);
        sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 1.4F);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                16, 0.35, 0.25, 0.35, 0.05);

        LoreCassetteItem.CassetteMeta meta = LoreCassetteItem.getMeta(tapeId);
        sp.displayClientMessage(Component.literal("📼 Найдена кассета: " + meta.titleRu())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
        return InteractionResult.CONSUME;
    }

    private static void giveOrDrop(ServerPlayer sp, ItemStack stack) {
        if (!stack.isEmpty() && !sp.getInventory().add(stack)) {
            sp.drop(stack, false);
        }
    }
}
