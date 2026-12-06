package com.deadreckoning.train;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CabSwitchPanelBlockEntity extends BlockEntity {
    public CabSwitchPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAB_SWITCH_PANEL.get(), pos, state);
    }
}
