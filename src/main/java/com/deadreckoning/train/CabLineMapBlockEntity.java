package com.deadreckoning.train;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class CabLineMapBlockEntity extends BlockEntity {
    public CabLineMapBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAB_LINE_MAP.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(2.0D);
    }
}
