package com.deadreckoning.train;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity backing {@link CassetteDeckBlock} for 3D animated rendering.
 * Playback & insertion animation state is tracked globally via {@link com.deadreckoning.client.ClientTrainState}
 * so the cassette keeps inserting and spinning seamlessly when the train departs or stops!
 */
public class CassetteDeckBlockEntity extends BlockEntity {
    public CassetteDeckBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CASSETTE_DECK.get(), pos, state);
    }
}
