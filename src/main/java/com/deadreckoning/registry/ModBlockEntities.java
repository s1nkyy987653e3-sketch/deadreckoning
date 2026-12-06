package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.gun.GunWorkbenchBlockEntity;
import com.deadreckoning.lobby.LobbyPanelBlockEntity;
import com.deadreckoning.train.CabControlsBlockEntity;
import com.deadreckoning.train.CabCrtPanelBlockEntity;
import com.deadreckoning.train.CabGaugesBlockEntity;
import com.deadreckoning.train.CabLineMapBlockEntity;
import com.deadreckoning.train.CabSwitchPanelBlockEntity;
import com.deadreckoning.train.CargoCrateBlockEntity;
import com.deadreckoning.train.CassetteDeckBlockEntity;
import com.deadreckoning.train.RepairNodeBlockEntity;
import com.deadreckoning.train.SupplyLockerBlockEntity;
import com.deadreckoning.train.UpgradeStationBlockEntity;
import com.deadreckoning.world.DungeonPortalBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, DeadReckoningMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<CabControlsBlockEntity>> CAB_CONTROLS = BLOCK_ENTITIES.register(
            "cab_controls",
            () -> BlockEntityType.Builder.of(CabControlsBlockEntity::new, ModBlocks.CAB_CONTROLS.get()).build(null));

    public static final RegistryObject<BlockEntityType<CabGaugesBlockEntity>> CAB_GAUGES = BLOCK_ENTITIES.register(
            "cab_gauges",
            () -> BlockEntityType.Builder.of(CabGaugesBlockEntity::new, ModBlocks.CAB_GAUGES.get()).build(null));

    public static final RegistryObject<BlockEntityType<CabCrtPanelBlockEntity>> CAB_CRT_PANEL = BLOCK_ENTITIES.register(
            "cab_crt_panel",
            () -> BlockEntityType.Builder.of(CabCrtPanelBlockEntity::new, ModBlocks.CAB_CRT_PANEL.get()).build(null));

    public static final RegistryObject<BlockEntityType<CabLineMapBlockEntity>> CAB_LINE_MAP = BLOCK_ENTITIES.register(
            "cab_line_map",
            () -> BlockEntityType.Builder.of(CabLineMapBlockEntity::new, ModBlocks.CAB_LINE_MAP.get()).build(null));

    public static final RegistryObject<BlockEntityType<LobbyPanelBlockEntity>> LOBBY_PANEL = BLOCK_ENTITIES.register(
            "lobby_panel",
            () -> BlockEntityType.Builder.of(LobbyPanelBlockEntity::new, ModBlocks.LOBBY_PANEL.get()).build(null));

    public static final RegistryObject<BlockEntityType<CassetteDeckBlockEntity>> CASSETTE_DECK = BLOCK_ENTITIES.register(
            "cassette_deck",
            () -> BlockEntityType.Builder.of(CassetteDeckBlockEntity::new, ModBlocks.CASSETTE_DECK.get()).build(null));

    public static final RegistryObject<BlockEntityType<RepairNodeBlockEntity>> REPAIR_NODE = BLOCK_ENTITIES.register(
            "repair_node",
            () -> BlockEntityType.Builder.of(RepairNodeBlockEntity::new, ModBlocks.REPAIR_NODE.get()).build(null));

    public static final RegistryObject<BlockEntityType<UpgradeStationBlockEntity>> UPGRADE_STATION = BLOCK_ENTITIES.register(
            "upgrade_station",
            () -> BlockEntityType.Builder.of(UpgradeStationBlockEntity::new, ModBlocks.UPGRADE_STATION.get()).build(null));

    public static final RegistryObject<BlockEntityType<SupplyLockerBlockEntity>> SUPPLY_LOCKER = BLOCK_ENTITIES.register(
            "supply_locker",
            () -> BlockEntityType.Builder.of(SupplyLockerBlockEntity::new, ModBlocks.SUPPLY_LOCKER.get()).build(null));

    public static final RegistryObject<BlockEntityType<CargoCrateBlockEntity>> CARGO_CRATE = BLOCK_ENTITIES.register(
            "cargo_crate",
            () -> BlockEntityType.Builder.of(CargoCrateBlockEntity::new, ModBlocks.CARGO_CRATE.get()).build(null));

    public static final RegistryObject<BlockEntityType<CabSwitchPanelBlockEntity>> CAB_SWITCH_PANEL = BLOCK_ENTITIES.register(
            "cab_switch_panel",
            () -> BlockEntityType.Builder.of(CabSwitchPanelBlockEntity::new, ModBlocks.CAB_SWITCH_PANEL.get()).build(null));

    public static final RegistryObject<BlockEntityType<DungeonPortalBlockEntity>> DUNGEON_PORTAL = BLOCK_ENTITIES.register(
            "dungeon_portal",
            () -> BlockEntityType.Builder.of(DungeonPortalBlockEntity::new, ModBlocks.DUNGEON_PORTAL.get()).build(null));

    public static final RegistryObject<BlockEntityType<GunWorkbenchBlockEntity>> GUN_WORKBENCH = BLOCK_ENTITIES.register(
            "gun_workbench",
            () -> BlockEntityType.Builder.of(GunWorkbenchBlockEntity::new, ModBlocks.GUN_WORKBENCH.get()).build(null));

    private ModBlockEntities() {
    }

    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}
