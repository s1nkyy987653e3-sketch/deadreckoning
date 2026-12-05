package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.sonar.SignalFlareItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DeadReckoningMod.MOD_ID);

    public static final RegistryObject<Item> TETHER_ANCHOR_ITEM = ITEMS.register(
            "tether_anchor",
            () -> new BlockItem(ModBlocks.TETHER_ANCHOR.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> SONAR_CONSOLE_ITEM = ITEMS.register(
            "sonar_console",
            () -> new BlockItem(ModBlocks.SONAR_CONSOLE.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> BASE_DRIVE_ITEM = ITEMS.register(
            "base_drive",
            () -> new BlockItem(ModBlocks.BASE_DRIVE.get(), new Item.Properties())
    );

    public static final RegistryObject<Item> SIGNAL_FLARE = ITEMS.register(
            "signal_flare",
            () -> new SignalFlareItem(new Item.Properties().stacksTo(16))
    );

    private ModItems() {
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
