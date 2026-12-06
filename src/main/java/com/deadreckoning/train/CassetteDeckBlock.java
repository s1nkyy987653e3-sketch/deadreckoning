package com.deadreckoning.train;

import com.deadreckoning.item.LoreCassetteItem;
import com.deadreckoning.network.CassetteAudioPacket;
import com.deadreckoning.network.ModNetwork;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Interactive 3D retro-industrial Cassette Deck mounted inside DR-1047.
 * Inserting a {@link LoreCassetteItem} plays a smooth 3D door-open + slide-in + reel-spin
 * animation and streams the voiced Russian black-box recording to players aboard the train!
 */
public class CassetteDeckBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(1.0D, 0.0D, 1.0D, 15.0D, 11.0D, 15.0D);

    public CassetteDeckBlock(Properties props) {
        super(props);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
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
        return new CassetteDeckBlockEntity(pos, state);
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
        return handleInteraction(sl, sp, hand, pos);
    }

    /**
     * Shared interaction handler invoked both when stopped (real block RMB)
     * and while smoothly moving (virtual contraption raycast).
     */
    public static InteractionResult handleInteraction(ServerLevel level, ServerPlayer player, InteractionHand hand, BlockPos soundPos) {
        GameStateSavedData state = GameStateSavedData.get(level);
        ItemStack held = player.getItemInHand(hand);
        int loaded = state.getLoadedCassetteId();

        // 1. Insert a cassette from hand if deck is empty (or swap existing one back into inventory)
        if (held.getItem() instanceof LoreCassetteItem tape) {
            int newId = tape.getCassetteId();
            if (loaded > 0) {
                ItemStack prev = LoreCassetteItem.createStackForId(loaded);
                if (!prev.isEmpty() && !player.getInventory().add(prev)) {
                    player.drop(prev, false);
                }
            }
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            state.insertCassette(newId);
            level.playSound(null, soundPos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.55F, 1.65F);
            level.playSound(null, soundPos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7F, 1.3F);

            LoreCassetteItem.CassetteMeta meta = LoreCassetteItem.getMeta(newId);
            ModNetwork.sendToLevel(level, new CassetteAudioPacket(CassetteAudioPacket.Action.INSERT_AND_PLAY, newId));
            TrainPhysicsManager.syncTrainStateToAll(level, state);
            player.displayClientMessage(Component.literal("📼 Загружена: " + meta.titleRu())
                    .withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.CONSUME;
        }

        // 2. Empty hand (or non-cassette): Shift+RMB toggles play/replay, RMB ejects with animation!
        if (loaded > 0) {
            if (player.isShiftKeyDown()) {
                if (state.isCassettePlaying()) {
                    state.setCassettePlaying(false);
                    ModNetwork.sendToLevel(level, new CassetteAudioPacket(CassetteAudioPacket.Action.STOP, loaded));
                    player.displayClientMessage(Component.literal("⏹ Воспроизведение остановлено (ПКМ — извлечь)")
                            .withStyle(ChatFormatting.GRAY), true);
                } else {
                    state.setCassettePlaying(true);
                    state.setCassettePlayTick(0);
                    ModNetwork.sendToLevel(level, new CassetteAudioPacket(CassetteAudioPacket.Action.PLAY_ONLY, loaded));
                    player.displayClientMessage(Component.literal("▶ Повтор записи #" + loaded)
                            .withStyle(ChatFormatting.GREEN), true);
                }
                level.playSound(null, soundPos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.65F, 1.25F);
                TrainPhysicsManager.syncTrainStateToAll(level, state);
                return InteractionResult.CONSUME;
            }

            // Eject cassette back to player with reverse slide-out animation!
            ItemStack out = LoreCassetteItem.createStackForId(loaded);
            if (!out.isEmpty() && !player.getInventory().add(out)) {
                player.drop(out, false);
            }
            state.ejectCassette();
            level.playSound(null, soundPos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.55F, 1.5F);
            level.playSound(null, soundPos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.35F, 1.85F);
            ModNetwork.sendToLevel(level, new CassetteAudioPacket(CassetteAudioPacket.Action.EJECT, loaded));
            TrainPhysicsManager.syncTrainStateToAll(level, state);
            player.displayClientMessage(Component.literal("⏏ Кассета #0" + loaded + " извлечена")
                    .withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.CONSUME;
        }

        player.displayClientMessage(Component.literal("📼 Вставьте аудиокассету из чёрного ящика (ПКМ)")
                .withStyle(ChatFormatting.GRAY), true);
        return InteractionResult.CONSUME;
    }
}
