package com.deadreckoning.gun;

import com.deadreckoning.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity backing {@link GunWorkbenchBlock} for its 3D custom renderer.
 */
public class GunWorkbenchBlockEntity extends BlockEntity {
    public GunWorkbenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GUN_WORKBENCH.get(), pos, state);
    }
}
