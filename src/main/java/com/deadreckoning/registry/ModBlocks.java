package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.sonar.SonarConsoleBlock;
import com.deadreckoning.tether.TetherAnchorBlock;
import com.deadreckoning.world.BaseDriveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, DeadReckoningMod.MOD_ID);

    public static final RegistryObject<Block> TETHER_ANCHOR = BLOCKS.register(
            "tether_anchor",
            () -> new TetherAnchorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(4.0F, 8.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(TetherAnchorBlock.ACTIVE) ? 7 : 0))
    );

    public static final RegistryObject<Block> SONAR_CONSOLE = BLOCKS.register(
            "sonar_console",
            () -> new SonarConsoleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(4.0F, 8.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 9))
    );

    public static final RegistryObject<Block> BASE_DRIVE = BLOCKS.register(
            "base_drive",
            () -> new BaseDriveBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(4.0F, 8.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 9))
    );

    private ModBlocks() {
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
