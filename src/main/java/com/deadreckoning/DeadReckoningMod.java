package com.deadreckoning;

import com.deadreckoning.network.ModNetwork;
import com.deadreckoning.registry.ModBlockEntities;
import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.registry.ModCreativeTabs;
import com.deadreckoning.registry.ModEntities;
import com.deadreckoning.registry.ModItems;
import com.deadreckoning.registry.ModSounds;
import com.deadreckoning.registry.ModWorldGen;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(DeadReckoningMod.MOD_ID)
public class DeadReckoningMod {
    public static final String MOD_ID = "deadreckoning";
    public static final Logger LOGGER = LogUtils.getLogger();

    @SuppressWarnings("removal")
    public DeadReckoningMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        ModBlocks.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModEntities.register(modEventBus);
        ModItems.register(modEventBus);
        ModSounds.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModWorldGen.register(modEventBus);

        modEventBus.addListener(this::onCommonSetup);

        LOGGER.info("Dead Reckoning v2.2 (Abyssal Rail) initialized.");
    }

    private void onCommonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            ModNetwork.register();
            LOGGER.info("Dead Reckoning network channel registered.");
        });
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
