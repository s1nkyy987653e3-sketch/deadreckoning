package com.deadreckoning.train;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public class CabCrtPanelBlockEntity extends BlockEntity {
    public CabCrtPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAB_CRT_PANEL.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1.8D);
    }
}
