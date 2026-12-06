package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.item.LoreCassetteItem;
import com.deadreckoning.item.MedInjectorItem;
import com.deadreckoning.item.ModToolTiers;
import com.deadreckoning.item.OxygenCanisterItem;
import com.deadreckoning.item.ReviveBeaconItem;
import com.deadreckoning.item.SkyShieldVisorItem;
import com.deadreckoning.lobby.LobbyRemoteItem;
import com.deadreckoning.sonar.SignalFlareItem;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DeadReckoningMod.MOD_ID);

    // Core survival equipment (replaces vanilla gear/food/fuel!)
    public static final RegistryObject<Item> MED_INJECTOR = ITEMS.register(
            "med_injector", () -> new MedInjectorItem(new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> REVIVE_BEACON = ITEMS.register(
            "revive_beacon", () -> new ReviveBeaconItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> SKY_SHIELD_VISOR = ITEMS.register(
            "sky_shield_visor", () -> new SkyShieldVisorItem(new Item.Properties().durability(6).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> OXYGEN_CANISTER = ITEMS.register(
            "oxygen_canister", () -> new OxygenCanisterItem(new Item.Properties().stacksTo(6).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> RATION_PACK = ITEMS.register(
            "ration_pack", () -> new Item(new Item.Properties().stacksTo(16).food(
                    new FoodProperties.Builder().nutrition(8).saturationMod(0.85F).meat().build())));
    public static final RegistryObject<Item> COAL_BRIQUETTE = ITEMS.register(
            "coal_briquette", () -> new Item(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> REFINED_FUEL_CELL = ITEMS.register(
            "refined_fuel_cell", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> ABYSS_SCRAP = ITEMS.register(
            "abyss_scrap", () -> new Item(new Item.Properties().stacksTo(64)));
    public static final RegistryObject<Item> ABYSS_CORE = ITEMS.register(
            "abyss_core", () -> new Item(new Item.Properties().stacksTo(16).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> WRENCH_BLADE = ITEMS.register(
            "wrench_blade", () -> new SwordItem(ModToolTiers.ABYSS_ALLOY, 4, -2.3F, new Item.Properties()));
    public static final RegistryObject<Item> RIVET_PICK = ITEMS.register(
            "rivet_pick", () -> new PickaxeItem(ModToolTiers.ABYSS_ALLOY, 1, -2.7F, new Item.Properties()));

    // Spawn eggs for custom Abyssal Canyon mobs
    public static final RegistryObject<Item> CINDER_STALKER_EGG = ITEMS.register(
            "cinder_stalker_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.CINDER_STALKER, 0x1E1A20, 0xFF6A1E, new Item.Properties()));
    public static final RegistryObject<Item> RAIL_WRAITH_EGG = ITEMS.register(
            "rail_wraith_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.RAIL_WRAITH, 0x151A22, 0xE62222, new Item.Properties()));
    public static final RegistryObject<Item> RAIL_TICK_EGG = ITEMS.register(
            "rail_tick_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.RAIL_TICK, 0x202228, 0xF5B82E, new Item.Properties()));

    // Voiced Lore Cassettes salvaged from Canyon Black Boxes (#01..#04)
    public static final RegistryObject<Item> LORE_CASSETTE_1 = ITEMS.register(
            "lore_cassette_1", () -> new LoreCassetteItem(1, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> LORE_CASSETTE_2 = ITEMS.register(
            "lore_cassette_2", () -> new LoreCassetteItem(2, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> LORE_CASSETTE_3 = ITEMS.register(
            "lore_cassette_3", () -> new LoreCassetteItem(3, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> LORE_CASSETTE_4 = ITEMS.register(
            "lore_cassette_4", () -> new LoreCassetteItem(4, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    // Core gameplay tools & block items
    public static final RegistryObject<Item> TETHER_ANCHOR_ITEM = blockItem("tether_anchor", ModBlocks.TETHER_ANCHOR);
    public static final RegistryObject<Item> SONAR_CONSOLE_ITEM = blockItem("sonar_console", ModBlocks.SONAR_CONSOLE);
    public static final RegistryObject<Item> BASE_DRIVE_ITEM = blockItem("base_drive", ModBlocks.BASE_DRIVE);
    public static final RegistryObject<Item> SIGNAL_FLARE = ITEMS.register(
            "signal_flare", () -> new SignalFlareItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> LOBBY_REMOTE = ITEMS.register(
            "lobby_remote", () -> new LobbyRemoteItem(new Item.Properties().stacksTo(1)));

    // World & viaduct block items
    public static final RegistryObject<Item> ABYSS_SLATE_ITEM = blockItem("abyss_slate", ModBlocks.ABYSS_SLATE);
    public static final RegistryObject<Item> WET_LOBBY_TILE_ITEM = blockItem("wet_lobby_tile", ModBlocks.WET_LOBBY_TILE);
    public static final RegistryObject<Item> EMBER_SLATE_ITEM = blockItem("ember_slate", ModBlocks.EMBER_SLATE);
    public static final RegistryObject<Item> MOSSY_ABYSS_STONE_ITEM = blockItem("mossy_abyss_stone", ModBlocks.MOSSY_ABYSS_STONE);
    public static final RegistryObject<Item> VIADUCT_MASONRY_ITEM = blockItem("viaduct_masonry", ModBlocks.VIADUCT_MASONRY);
    public static final RegistryObject<Item> VIADUCT_RAIL_ITEM = blockItem("viaduct_rail", ModBlocks.VIADUCT_RAIL);
    public static final RegistryObject<Item> CATENARY_STRUT_ITEM = blockItem("catenary_strut", ModBlocks.CATENARY_STRUT);
    public static final RegistryObject<Item> SIGNAL_LAMP_ITEM = blockItem("signal_lamp", ModBlocks.SIGNAL_LAMP);
    public static final RegistryObject<Item> WATCHER_EYE_ITEM = blockItem("watcher_eye", ModBlocks.WATCHER_EYE);
    public static final RegistryObject<Item> HAZARD_STEEL_ITEM = blockItem("hazard_steel", ModBlocks.HAZARD_STEEL);
    public static final RegistryObject<Item> CAUTION_SIGN_ITEM = blockItem("caution_sign", ModBlocks.CAUTION_SIGN);
    public static final RegistryObject<Item> TRACK_SWITCH_ITEM = blockItem("track_switch", ModBlocks.TRACK_SWITCH);

    // Train hull & cab block items
    public static final RegistryObject<Item> TRAIN_HULL_DARK_ITEM = blockItem("train_hull_dark", ModBlocks.TRAIN_HULL_DARK);
    public static final RegistryObject<Item> TRAIN_HULL_CRIMSON_ITEM = blockItem("train_hull_crimson", ModBlocks.TRAIN_HULL_CRIMSON);
    public static final RegistryObject<Item> TRAIN_GRATE_FLOOR_ITEM = blockItem("train_grate_floor", ModBlocks.TRAIN_GRATE_FLOOR);
    public static final RegistryObject<Item> TRAIN_WINDOW_ITEM = blockItem("train_window", ModBlocks.TRAIN_WINDOW);
    public static final RegistryObject<Item> TRAIN_HEADLIGHT_ITEM = blockItem("train_headlight", ModBlocks.TRAIN_HEADLIGHT);
    public static final RegistryObject<Item> CAB_LAMP_ITEM = blockItem("cab_lamp", ModBlocks.CAB_LAMP);
    public static final RegistryObject<Item> CAB_SEAT_ITEM = blockItem("cab_seat", ModBlocks.CAB_SEAT);
    public static final RegistryObject<Item> CAB_CONTROLS_ITEM = blockItem("cab_controls", ModBlocks.CAB_CONTROLS);
    public static final RegistryObject<Item> CAB_GAUGES_ITEM = blockItem("cab_gauges", ModBlocks.CAB_GAUGES);
    public static final RegistryObject<Item> CAB_CRT_PANEL_ITEM = blockItem("cab_crt_panel", ModBlocks.CAB_CRT_PANEL);
    public static final RegistryObject<Item> CAB_LINE_MAP_ITEM = blockItem("cab_line_map", ModBlocks.CAB_LINE_MAP);
    public static final RegistryObject<Item> LOBBY_PANEL_ITEM = blockItem("lobby_panel", ModBlocks.LOBBY_PANEL);
    public static final RegistryObject<Item> CASSETTE_DECK_ITEM = blockItem("cassette_deck", ModBlocks.CASSETTE_DECK);
    public static final RegistryObject<Item> BLACK_BOX_ITEM = blockItem("black_box", ModBlocks.BLACK_BOX);
    public static final RegistryObject<Item> REPAIR_NODE_ITEM = blockItem("repair_node", ModBlocks.REPAIR_NODE);
    public static final RegistryObject<Item> UPGRADE_STATION_ITEM = blockItem("upgrade_station", ModBlocks.UPGRADE_STATION);

    private ModItems() {
    }

    private static RegistryObject<Item> blockItem(String name, RegistryObject<Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
