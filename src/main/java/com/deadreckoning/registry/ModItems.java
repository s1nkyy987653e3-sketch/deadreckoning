package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.lobby.LobbyRemoteItem;
import com.deadreckoning.sonar.SignalFlareItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DeadReckoningMod.MOD_ID);

    // Core gameplay items & block items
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

    // Train hull & interactive 3D cab block items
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

    private ModItems() {
    }

    private static RegistryObject<Item> blockItem(String name, RegistryObject<Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
