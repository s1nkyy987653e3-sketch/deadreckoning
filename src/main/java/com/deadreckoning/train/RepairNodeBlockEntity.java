package com.deadreckoning.train;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class RepairNodeBlockEntity extends BlockEntity {
    public RepairNodeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REPAIR_NODE.get(), pos, state);
    }
}
