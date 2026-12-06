package com.deadreckoning.world;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Interactive armored subterranean airlock / elevator hatch that teleports players into
 * (or safely back out of) one of the 3 instanced underground dungeons:
 * {@link DungeonType#REACTOR_VAULT}, {@link DungeonType#CRYO_ARCHIVE}, or {@link DungeonType#NEST_MINE}.
 */
public class DungeonPortalBlock extends Block implements EntityBlock {
    public static final IntegerProperty DUNGEON_KIND = IntegerProperty.create("kind", 0, 2);
    public static final BooleanProperty IS_EXIT = BooleanProperty.create("exit", false);

    private static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 16.0D, 16.0D);

    public DungeonPortalBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(DUNGEON_KIND, 0)
                .setValue(IS_EXIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(DUNGEON_KIND, IS_EXIT);
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DungeonPortalBlockEntity(pos, state);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) return;
        int kind = state.getValue(DUNGEON_KIND);
        double px = pos.getX() + 0.15D + random.nextDouble() * 0.70D;
        double py = pos.getY() + 1.05D + random.nextDouble() * 0.45D;
        double pz = pos.getZ() + 0.15D + random.nextDouble() * 0.70D;
        if (state.getValue(IS_EXIT)) {
            level.addParticle(ParticleTypes.END_ROD, px, py, pz, 0.0D, 0.04D, 0.0D);
        } else if (kind == 0) {
            level.addParticle(ParticleTypes.FLAME, px, py, pz, 0.0D, 0.03D, 0.0D);
        } else if (kind == 1) {
            level.addParticle(ParticleTypes.SNOWFLAKE, px, py, pz, 0.0D, 0.025D, 0.0D);
        } else {
            level.addParticle(ParticleTypes.SPORE_BLOSSOM_AIR, px, py, pz, 0.0D, 0.025D, 0.0D);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
            return InteractionResult.PASS;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof DungeonPortalBlockEntity portal)) {
            sp.displayClientMessage(Component.literal("Шлюз не откалиброван.").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        if (state.getValue(IS_EXIT)) {
            DungeonManager.exitDungeon(sl, sp, portal);
        } else {
            DungeonManager.enterDungeon(sl, sp, pos, portal);
        }
        return InteractionResult.SUCCESS;
    }
}
