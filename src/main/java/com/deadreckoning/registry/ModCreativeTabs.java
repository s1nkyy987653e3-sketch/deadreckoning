package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, DeadReckoningMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MAIN_TAB = CREATIVE_MODE_TABS.register(
            "main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.deadreckoning.main"))
                    .withTabsBefore(CreativeModeTabs.COMBAT)
                    .icon(() -> new ItemStack(ModItems.CAB_CONTROLS_ITEM.get()))
                    .displayItems((parameters, output) -> {
                        // Custom Survival Gear & Resources
                        output.accept(ModItems.MED_INJECTOR.get());
                        output.accept(ModItems.REVIVE_BEACON.get());
                        output.accept(ModItems.SKY_SHIELD_VISOR.get());
                        output.accept(ModItems.OXYGEN_CANISTER.get());
                        output.accept(ModItems.RATION_PACK.get());
                        output.accept(ModItems.WRENCH_BLADE.get());
                        output.accept(ModItems.CROWBAR.get());
                        output.accept(ModItems.SHOCK_BATON.get());
                        output.accept(ModItems.THERMAL_AXE.get());
                        output.accept(ModItems.CRYO_BLADE.get());
                        output.accept(ModItems.ABYSS_HAMMER.get());
                        output.accept(ModItems.RIVET_PICK.get());
                        output.accept(ModItems.ARC_CUTTER.get());
                        output.accept(ModItems.PNEUMATIC_DRILL.get());
                        // Firearms, Ammo, Attachments & Gun Workbench (v2.5)
                        output.accept(ModItems.GUN_WORKBENCH_ITEM.get());
                        output.accept(ModItems.SCRAP_PISTOL.get());
                        output.accept(ModItems.TRENCH_SHOTGUN.get());
                        output.accept(ModItems.RAIL_SMG.get());
                        output.accept(ModItems.ABYSS_RIFLE.get());
                        output.accept(ModItems.PLASMA_CARBINE.get());
                        output.accept(ModItems.PISTOL_AMMO.get());
                        output.accept(ModItems.SHOTGUN_SHELL.get());
                        output.accept(ModItems.RIFLE_AMMO.get());
                        output.accept(ModItems.PLASMA_CELL.get());
                        output.accept(ModItems.ATT_HOLO_SIGHT.get());
                        output.accept(ModItems.ATT_HEAVY_BARREL.get());
                        output.accept(ModItems.ATT_EXT_MAG.get());
                        output.accept(ModItems.ATT_COMPENSATOR.get());
                        output.accept(ModItems.ATT_INCENDIARY_MOD.get());
                        // Armor Sets (Tier 1 & Tier 2)
                        output.accept(ModItems.RAIL_SCRAP_HELMET.get());
                        output.accept(ModItems.RAIL_SCRAP_CHESTPLATE.get());
                        output.accept(ModItems.RAIL_SCRAP_LEGGINGS.get());
                        output.accept(ModItems.RAIL_SCRAP_BOOTS.get());
                        output.accept(ModItems.ABYSS_EXO_HELMET.get());
                        output.accept(ModItems.ABYSS_EXO_CHESTPLATE.get());
                        output.accept(ModItems.ABYSS_EXO_LEGGINGS.get());
                        output.accept(ModItems.ABYSS_EXO_BOOTS.get());
                        output.accept(ModItems.COAL_BRIQUETTE.get());
                        output.accept(ModItems.REFINED_FUEL_CELL.get());
                        output.accept(ModItems.ABYSS_SCRAP.get());
                        output.accept(ModItems.ABYSS_ALLOY.get());
                        output.accept(ModItems.ABYSS_CORE.get());
                        output.accept(ModItems.CINDER_STALKER_EGG.get());
                        output.accept(ModItems.RAIL_WRAITH_EGG.get());
                        output.accept(ModItems.RAIL_TICK_EGG.get());
                        output.accept(ModItems.SLAG_BRUTE_EGG.get());
                        output.accept(ModItems.CRYO_SHADE_EGG.get());
                        output.accept(ModItems.BROOD_MATRIARCH_EGG.get());
                        // Lore Cassettes & Black Box
                        output.accept(ModItems.LORE_CASSETTE_1.get());
                        output.accept(ModItems.LORE_CASSETTE_2.get());
                        output.accept(ModItems.LORE_CASSETTE_3.get());
                        output.accept(ModItems.LORE_CASSETTE_4.get());
                        output.accept(ModItems.CASSETTE_DECK_ITEM.get());
                        output.accept(ModItems.BLACK_BOX_ITEM.get());
                        output.accept(ModItems.REPAIR_NODE_ITEM.get());
                        output.accept(ModItems.UPGRADE_STATION_ITEM.get());
                        output.accept(ModItems.SUPPLY_LOCKER_ITEM.get());
                        output.accept(ModItems.CARGO_CRATE_ITEM.get());
                        output.accept(ModItems.TRAIN_LADDER_ITEM.get());
                        // Tools & Core Systems
                        output.accept(ModItems.LOBBY_REMOTE.get());
                        output.accept(ModItems.SIGNAL_FLARE.get());
                        output.accept(ModItems.TETHER_ANCHOR_ITEM.get());
                        output.accept(ModItems.SONAR_CONSOLE_ITEM.get());
                        output.accept(ModItems.BASE_DRIVE_ITEM.get());
                        // 3D Dispatcher Cab
                        output.accept(ModItems.CAB_SEAT_ITEM.get());
                        output.accept(ModItems.CAB_CONTROLS_ITEM.get());
                        output.accept(ModItems.CAB_GAUGES_ITEM.get());
                        output.accept(ModItems.CAB_CRT_PANEL_ITEM.get());
                        output.accept(ModItems.CAB_SWITCH_PANEL_ITEM.get());
                        output.accept(ModItems.CAB_LINE_MAP_ITEM.get());
                        output.accept(ModItems.CAB_LAMP_ITEM.get());
                        output.accept(ModItems.DUNGEON_PORTAL_ITEM.get());
                        // Train Hull
                        output.accept(ModItems.TRAIN_HULL_DARK_ITEM.get());
                        output.accept(ModItems.TRAIN_HULL_CRIMSON_ITEM.get());
                        output.accept(ModItems.TRAIN_GRATE_FLOOR_ITEM.get());
                        output.accept(ModItems.TRAIN_WINDOW_ITEM.get());
                        output.accept(ModItems.TRAIN_HEADLIGHT_ITEM.get());
                        output.accept(ModItems.HAZARD_STEEL_ITEM.get());
                        // Viaduct & Canyon World Blocks
                        output.accept(ModItems.VIADUCT_MASONRY_ITEM.get());
                        output.accept(ModItems.VIADUCT_RAIL_ITEM.get());
                        output.accept(ModItems.CATENARY_STRUT_ITEM.get());
                        output.accept(ModItems.SIGNAL_LAMP_ITEM.get());
                        output.accept(ModItems.CAUTION_SIGN_ITEM.get());
                        output.accept(ModItems.TRACK_SWITCH_ITEM.get());
                        output.accept(ModItems.ABYSS_SLATE_ITEM.get());
                        output.accept(ModItems.WET_LOBBY_TILE_ITEM.get());
                        output.accept(ModItems.EMBER_SLATE_ITEM.get());
                        output.accept(ModItems.MOSSY_ABYSS_STONE_ITEM.get());
                        output.accept(ModItems.WATCHER_EYE_ITEM.get());
                        output.accept(ModItems.LOBBY_PANEL_ITEM.get());
                    })
                    .build()
    );

    private ModCreativeTabs() {
    }

    public static void register(IEventBus eventBus) {
        CREATIVE_MODE_TABS.register(eventBus);
    }
}
