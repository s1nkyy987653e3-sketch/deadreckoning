package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.gun.GunWorkbenchBlock;
import com.deadreckoning.lobby.LobbyPanelBlock;
import com.deadreckoning.sonar.SonarConsoleBlock;
import com.deadreckoning.tether.TetherAnchorBlock;
import com.deadreckoning.train.BlackBoxBlock;
import com.deadreckoning.train.CabControlsBlock;
import com.deadreckoning.train.CabCrtPanelBlock;
import com.deadreckoning.train.CabGaugesBlock;
import com.deadreckoning.train.CabLineMapBlock;
import com.deadreckoning.train.CabSeatBlock;
import com.deadreckoning.train.CabSwitchPanelBlock;
import com.deadreckoning.train.CargoCrateBlock;
import com.deadreckoning.train.CassetteDeckBlock;
import com.deadreckoning.train.RepairNodeBlock;
import com.deadreckoning.train.SupplyLockerBlock;
import com.deadreckoning.train.TrainLadderBlock;
import com.deadreckoning.train.UpgradeStationBlock;
import com.deadreckoning.train.CatenaryStrutBlock;
import com.deadreckoning.train.CautionSignBlock;
import com.deadreckoning.train.SignalLampBlock;
import com.deadreckoning.train.ToggleLampBlock;
import com.deadreckoning.train.TrackSwitchBlock;
import com.deadreckoning.train.TrainWindowBlock;
import com.deadreckoning.train.ViaductRailBlock;
import com.deadreckoning.world.BaseDriveBlock;
import com.deadreckoning.world.DungeonPortalBlock;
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

    // ── Core Gameplay Blocks ────────────────────────────────────────────────────
    public static final RegistryObject<Block> TETHER_ANCHOR = BLOCKS.register(
            "tether_anchor",
            () -> new TetherAnchorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(4.0F, 12.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(TetherAnchorBlock.ACTIVE) ? 9 : 2))
    );

    public static final RegistryObject<Block> SONAR_CONSOLE = BLOCKS.register(
            "sonar_console",
            () -> new SonarConsoleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(4.0F, 12.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 10))
    );

    public static final RegistryObject<Block> BASE_DRIVE = BLOCKS.register(
            "base_drive",
            () -> new BaseDriveBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(4.0F, 12.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 10))
    );

    // ── Custom Canyon, Lobby & Viaduct World Blocks ─────────────────────────────
    public static final RegistryObject<Block> ABYSS_SLATE = BLOCKS.register(
            "abyss_slate",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.DEEPSLATE)
                    .strength(3.0F, 9.0F)
                    .sound(SoundType.DEEPSLATE)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistryObject<Block> WET_LOBBY_TILE = BLOCKS.register(
            "wet_lobby_tile",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(3.5F, 12.0F)
                    .sound(SoundType.POLISHED_DEEPSLATE)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 2))
    );

    public static final RegistryObject<Block> EMBER_SLATE = BLOCKS.register(
            "ember_slate",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NETHER)
                    .strength(3.0F, 8.0F)
                    .sound(SoundType.DEEPSLATE)
                    .requiresCorrectToolForDrops()
                    .lightLevel(state -> 11))
    );

    public static final RegistryObject<Block> MOSSY_ABYSS_STONE = BLOCKS.register(
            "mossy_abyss_stone",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_CYAN)
                    .strength(2.8F, 8.0F)
                    .sound(SoundType.DEEPSLATE_BRICKS)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistryObject<Block> VIADUCT_MASONRY = BLOCKS.register(
            "viaduct_masonry",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(3.5F, 10.0F)
                    .sound(SoundType.DEEPSLATE_BRICKS)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistryObject<Block> VIADUCT_RAIL = BLOCKS.register(
            "viaduct_rail",
            () -> new ViaductRailBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5F, 8.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> CATENARY_STRUT = BLOCKS.register(
            "catenary_strut",
            () -> new CatenaryStrutBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.0F, 10.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> SIGNAL_LAMP = BLOCKS.register(
            "signal_lamp",
            () -> new SignalLampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(2.5F, 8.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 13))
    );

    public static final RegistryObject<Block> WATCHER_EYE = BLOCKS.register(
            "watcher_eye",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(3.5F, 10.0F)
                    .sound(SoundType.DEEPSLATE_BRICKS)
                    .lightLevel(state -> 12))
    );

    public static final RegistryObject<Block> HAZARD_STEEL = BLOCKS.register(
            "hazard_steel",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(4.0F, 12.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistryObject<Block> CAUTION_SIGN = BLOCKS.register(
            "caution_sign",
            () -> new CautionSignBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(2.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 6))
    );

    public static final RegistryObject<Block> TRACK_SWITCH = BLOCKS.register(
            "track_switch",
            () -> new TrackSwitchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5F, 15.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 12))
    );

    // ── Armored Expedition Train Hull & Lighting Blocks ─────────────────────────
    public static final RegistryObject<Block> TRAIN_HULL_DARK = BLOCKS.register(
            "train_hull_dark",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 16.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistryObject<Block> TRAIN_HULL_CRIMSON = BLOCKS.register(
            "train_hull_crimson",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.CRIMSON_STEM)
                    .strength(5.0F, 16.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistryObject<Block> TRAIN_GRATE_FLOOR = BLOCKS.register(
            "train_grate_floor",
            () -> new Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(4.5F, 14.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistryObject<Block> TRAIN_WINDOW = BLOCKS.register(
            "train_window",
            () -> new TrainWindowBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_CYAN)
                    .strength(2.5F, 10.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, entityType) -> false)
                    .isRedstoneConductor((state, level, pos) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false))
    );

    public static final RegistryObject<Block> TRAIN_HEADLIGHT = BLOCKS.register(
            "train_headlight",
            () -> new ToggleLampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_YELLOW)
                    .strength(4.0F, 12.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(ToggleLampBlock.LIT) ? 15 : 0), false)
    );

    public static final RegistryObject<Block> CAB_LAMP = BLOCKS.register(
            "cab_lamp",
            () -> new ToggleLampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(2.5F, 8.0F)
                    .sound(SoundType.LANTERN)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(ToggleLampBlock.LIT) ? 14 : 0), true)
    );

    // ── Interactive 3D Dispatcher Cab & Lobby Monument Blocks ───────────────────
    public static final RegistryObject<Block> CAB_SEAT = BLOCKS.register(
            "cab_seat",
            () -> new CabSeatBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BROWN)
                    .strength(3.5F, 12.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    public static final RegistryObject<Block> CAB_CONTROLS = BLOCKS.register(
            "cab_controls",
            () -> new CabControlsBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 18.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 7))
    );

    public static final RegistryObject<Block> CAB_GAUGES = BLOCKS.register(
            "cab_gauges",
            () -> new CabGaugesBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 18.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 11))
    );

    public static final RegistryObject<Block> CAB_CRT_PANEL = BLOCKS.register(
            "cab_crt_panel",
            () -> new CabCrtPanelBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(5.0F, 18.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 12))
    );

    public static final RegistryObject<Block> CAB_LINE_MAP = BLOCKS.register(
            "cab_line_map",
            () -> new CabLineMapBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 18.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 10))
    );

    public static final RegistryObject<Block> LOBBY_PANEL = BLOCKS.register(
            "lobby_panel",
            () -> new LobbyPanelBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.POLISHED_DEEPSLATE)
                    .noLootTable()
                    .lightLevel(state -> 11))
    );

    // v2.2 interactive 3D devices & POI black box
    public static final RegistryObject<Block> CASSETTE_DECK = BLOCKS.register(
            "cassette_deck",
            () -> new CassetteDeckBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(4.0F, 16.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 8))
    );

    public static final RegistryObject<Block> BLACK_BOX = BLOCKS.register(
            "black_box",
            () -> new BlackBoxBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.5F, 24.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(BlackBoxBlock.OPENED) ? 2 : 9))
    );

    public static final RegistryObject<Block> REPAIR_NODE = BLOCKS.register(
            "repair_node",
            () -> new RepairNodeBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(5.0F, 18.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 8))
    );

    public static final RegistryObject<Block> UPGRADE_STATION = BLOCKS.register(
            "upgrade_station",
            () -> new UpgradeStationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 18.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 10))
    );

    // v2.3 stylized custom storage containers & freestanding steel boarding ladder
    public static final RegistryObject<Block> SUPPLY_LOCKER = BLOCKS.register(
            "supply_locker",
            () -> new SupplyLockerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(4.0F, 16.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(SupplyLockerBlock.OPEN) ? 5 : 2))
    );

    public static final RegistryObject<Block> CARGO_CRATE = BLOCKS.register(
            "cargo_crate",
            () -> new CargoCrateBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.5F, 14.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(CargoCrateBlock.OPEN) ? 4 : 2))
    );

    public static final RegistryObject<Block> TRAIN_LADDER = BLOCKS.register(
            "train_ladder",
            () -> new TrainLadderBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(2.5F, 12.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion())
    );

    // v2.4 ergonomic side cab switchboard & subterranean dungeon portal airlock
    public static final RegistryObject<Block> CAB_SWITCH_PANEL = BLOCKS.register(
            "cab_switch_panel",
            () -> new CabSwitchPanelBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(5.0F, 18.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 11))
    );

    public static final RegistryObject<Block> DUNGEON_PORTAL = BLOCKS.register(
            "dungeon_portal",
            () -> new DungeonPortalBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(-1.0F, 3600000.0F)
                    .sound(SoundType.METAL)
                    .noLootTable()
                    .lightLevel(state -> 13))
    );

    // v2.5 dedicated firearms crafting & attachment modding workbench
    public static final RegistryObject<Block> GUN_WORKBENCH = BLOCKS.register(
            "gun_workbench",
            () -> new GunWorkbenchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(4.0F, 14.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    .lightLevel(state -> 9))
    );

    private ModBlocks() {
    }

    public static void register(IEventBus eventBus) {
        BLOCKS.register(eventBus);
    }
}
