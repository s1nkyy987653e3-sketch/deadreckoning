package com.deadreckoning.train;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class CabControlsBlockEntity extends BlockEntity {
    public CabControlsBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAB_CONTROLS.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1.2D);
    }
}
