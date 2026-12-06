package com.deadreckoning.registry;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.gun.FirearmItem;
import com.deadreckoning.gun.GunType;
import com.deadreckoning.item.ArcCutterItem;
import com.deadreckoning.item.DescribedItem;
import com.deadreckoning.item.ExpeditionArmorItem;
import com.deadreckoning.item.LoreCassetteItem;
import com.deadreckoning.item.MedInjectorItem;
import com.deadreckoning.item.ModArmorMaterials;
import com.deadreckoning.item.ModToolTiers;
import com.deadreckoning.item.OxygenCanisterItem;
import com.deadreckoning.item.ReviveBeaconItem;
import com.deadreckoning.item.SkyShieldVisorItem;
import com.deadreckoning.item.SpecialMeleeItem;
import com.deadreckoning.lobby.LobbyRemoteItem;
import com.deadreckoning.sonar.SignalFlareItem;
import net.minecraft.ChatFormatting;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DeadReckoningMod.MOD_ID);

    // ── Core survival equipment — unified 3D models & clear Russian descriptions ──
    public static final RegistryObject<Item> MED_INJECTOR = ITEMS.register(
            "med_injector", () -> new MedInjectorItem(new Item.Properties().stacksTo(8).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> REVIVE_BEACON = ITEMS.register(
            "revive_beacon", () -> new ReviveBeaconItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> SKY_SHIELD_VISOR = ITEMS.register(
            "sky_shield_visor", () -> new SkyShieldVisorItem(new Item.Properties().durability(6).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> OXYGEN_CANISTER = ITEMS.register(
            "oxygen_canister", () -> new OxygenCanisterItem(new Item.Properties().stacksTo(6).rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> RATION_PACK = ITEMS.register(
            "ration_pack", () -> new DescribedItem(
                    new Item.Properties().stacksTo(16).food(
                            new FoodProperties.Builder().nutrition(8).saturationMod(0.85F).meat().build()),
                    "ПРОВИЗИЯ", ChatFormatting.GOLD,
                    "Герметичный армейский паёк экипажа DR-1047 (+4 сытости).",
                    "Удерживайте ПКМ, чтобы перекусить в дороге"
            ));
    public static final RegistryObject<Item> COAL_BRIQUETTE = ITEMS.register(
            "coal_briquette", () -> new DescribedItem(
                    new Item.Properties().stacksTo(64),
                    "ТОПЛИВО", ChatFormatting.GOLD,
                    "Прессованный угольно-шлаковый брикет для котла локомотива.",
                    "ПКМ по топке в кабине (Shift+ПКМ — загрузить всю стопку)"
            ));
    public static final RegistryObject<Item> REFINED_FUEL_CELL = ITEMS.register(
            "refined_fuel_cell", () -> new DescribedItem(
                    new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                    "ТОПЛИВО", ChatFormatting.GREEN,
                    "Концентрированный энергоэлемент с большим запасом хода.",
                    "ПКМ по топке — даёт в разы больше топлива, чем брикет"
            ));
    public static final RegistryObject<Item> ABYSS_SCRAP = ITEMS.register(
            "abyss_scrap", () -> new DescribedItem(
                    new Item.Properties().stacksTo(64),
                    "РЕСУРС", ChatFormatting.AQUA,
                    "Клёпаный сплав Бездны для ремонта узлов, апгрейдов и крафта.",
                    "ПКМ по ремонтному узлу (+50% прочности) или на станции апгрейда"
            ));
    public static final RegistryObject<Item> ABYSS_CORE = ITEMS.register(
            "abyss_core", () -> new DescribedItem(
                    new Item.Properties().stacksTo(16).rarity(Rarity.RARE),
                    "РЕДКОЕ ЯДРО", ChatFormatting.LIGHT_PURPLE,
                    "Стабилизированный кристалл Разлома из тайников и сильных мобов.",
                    "Нужно для апгрейдов DR-1047 и крафта Реаниматора «Импульс»"
            ));
    public static final RegistryObject<Item> ABYSS_ALLOY = ITEMS.register(
            "abyss_alloy", () -> new DescribedItem(
                    new Item.Properties().stacksTo(64).rarity(Rarity.RARE),
                    "СПЛАВ · ТИР II", ChatFormatting.LIGHT_PURPLE,
                    "Высокопрочный слиток из подземных данжей Бездны и стражей.",
                    "Используется для ковки Экзоброни, Дугового резака и Пневмобура"
            ));
    public static final RegistryObject<Item> WRENCH_BLADE = ITEMS.register(
            "wrench_blade", () -> new DescribedItem.DescribedSword(
                    ModToolTiers.ABYSS_ALLOY, 4, -2.3F, new Item.Properties(),
                    "ОРУЖИЕ", ChatFormatting.RED,
                    "Тяжёлый разводной ключ-клинок с закалённой кромкой.",
                    "ЛКМ — ближний бой против сталкеров, надзирателей и клещей"
            ));
    public static final RegistryObject<Item> RIVET_PICK = ITEMS.register(
            "rivet_pick", () -> new DescribedItem.DescribedPickaxe(
                    ModToolTiers.ABYSS_ALLOY, 1, -2.7F, new Item.Properties(),
                    "ИНСТРУМЕНТ", ChatFormatting.YELLOW,
                    "Пневматическая путевая кирка с латунным усилителем.",
                    "ЛКМ — разбор завалов, сланца и конструкций каньона"
            ));
    public static final RegistryObject<Item> ARC_CUTTER = ITEMS.register(
            "arc_cutter", () -> new ArcCutterItem(
                    ModToolTiers.ABYSS_EXO, 5, -2.15F, new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> PNEUMATIC_DRILL = ITEMS.register(
            "pneumatic_drill", () -> new DescribedItem.DescribedPickaxe(
                    ModToolTiers.ABYSS_EXO, 2, -2.5F, new Item.Properties().rarity(Rarity.RARE),
                    "ИНСТРУМЕНТ · ТИР II", ChatFormatting.AQUA,
                    "Ударный пневмобур из сплава Бездны с высокой скоростью проходки.",
                    "ЛКМ — мгновенный разбор породы и бронеблоков в данжах"
            ));

    // ── Tier 1 Armor: Salvaged Rail-Scrap Plating ──
    public static final RegistryObject<Item> RAIL_SCRAP_HELMET = ITEMS.register(
            "rail_scrap_helmet", () -> new ExpeditionArmorItem(ModArmorMaterials.RAIL_SCRAP, ArmorItem.Type.HELMET,
                    new Item.Properties(), "БРОНЯ · ТИР I", ChatFormatting.AQUA,
                    "Клёпаный шлем путейца с защитным забралом от шлака.",
                    "Полный сет (4/4): Сопротивление I"));
    public static final RegistryObject<Item> RAIL_SCRAP_CHESTPLATE = ITEMS.register(
            "rail_scrap_chestplate", () -> new ExpeditionArmorItem(ModArmorMaterials.RAIL_SCRAP, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties(), "БРОНЯ · ТИР I", ChatFormatting.AQUA,
                    "Стальная нагрудная кираса из лома Бездны.",
                    "Полный сет (4/4): Сопротивление I"));
    public static final RegistryObject<Item> RAIL_SCRAP_LEGGINGS = ITEMS.register(
            "rail_scrap_leggings", () -> new ExpeditionArmorItem(ModArmorMaterials.RAIL_SCRAP, ArmorItem.Type.LEGGINGS,
                    new Item.Properties(), "БРОНЯ · ТИР I", ChatFormatting.AQUA,
                    "Усиленные поножи путейца со щитками на коленях.",
                    "Полный сет (4/4): Сопротивление I"));
    public static final RegistryObject<Item> RAIL_SCRAP_BOOTS = ITEMS.register(
            "rail_scrap_boots", () -> new ExpeditionArmorItem(ModArmorMaterials.RAIL_SCRAP, ArmorItem.Type.BOOTS,
                    new Item.Properties(), "БРОНЯ · ТИР I", ChatFormatting.AQUA,
                    "Тяжёлые рельсовые ботинки с противоскользящим протектором.",
                    "Полный сет (4/4): Сопротивление I"));

    // ── Tier 2 Armor: Pressurized Abyssal Exo-Rig ──
    public static final RegistryObject<Item> ABYSS_EXO_HELMET = ITEMS.register(
            "abyss_exo_helmet", () -> new ExpeditionArmorItem(ModArmorMaterials.ABYSS_EXO, ArmorItem.Type.HELMET,
                    new Item.Properties().rarity(Rarity.EPIC), "ЭКЗОБРОНЯ · ТИР II", ChatFormatting.LIGHT_PURPLE,
                    "Гермошлем с замкнутым циклом фильтрации и ПНВ-визором.",
                    "Полный сет (4/4): Сопр. I + Огнестойкость + Ночное зрение + −40% расхода O₂"));
    public static final RegistryObject<Item> ABYSS_EXO_CHESTPLATE = ITEMS.register(
            "abyss_exo_chestplate", () -> new ExpeditionArmorItem(ModArmorMaterials.ABYSS_EXO, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().rarity(Rarity.EPIC), "ЭКЗОБРОНЯ · ТИР II", ChatFormatting.LIGHT_PURPLE,
                    "Силовой экзокаркас из сплава Бездны со стабилизатором.",
                    "Полный сет (4/4): Сопр. I + Огнестойкость + Ночное зрение + −40% расхода O₂"));
    public static final RegistryObject<Item> ABYSS_EXO_LEGGINGS = ITEMS.register(
            "abyss_exo_leggings", () -> new ExpeditionArmorItem(ModArmorMaterials.ABYSS_EXO, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().rarity(Rarity.EPIC), "ЭКЗОБРОНЯ · ТИР II", ChatFormatting.LIGHT_PURPLE,
                    "Сервоприводные экзо-поножи для штурма подземных бункеров.",
                    "Полный сет (4/4): Сопр. I + Огнестойкость + Ночное зрение + −40% расхода O₂"));
    public static final RegistryObject<Item> ABYSS_EXO_BOOTS = ITEMS.register(
            "abyss_exo_boots", () -> new ExpeditionArmorItem(ModArmorMaterials.ABYSS_EXO, ArmorItem.Type.BOOTS,
                    new Item.Properties().rarity(Rarity.EPIC), "ЭКЗОБРОНЯ · ТИР II", ChatFormatting.LIGHT_PURPLE,
                    "Амортизирующие магнитные экзо-ботинки.",
                    "Полный сет (4/4): Сопр. I + Огнестойкость + Ночное зрение + −40% расхода O₂"));

    // ── Spawn eggs for custom Abyssal Canyon & Dungeon mobs ──
    public static final RegistryObject<Item> CINDER_STALKER_EGG = ITEMS.register(
            "cinder_stalker_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.CINDER_STALKER, 0x1E1A20, 0xFF6A1E, new Item.Properties()));
    public static final RegistryObject<Item> RAIL_WRAITH_EGG = ITEMS.register(
            "rail_wraith_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.RAIL_WRAITH, 0x151A22, 0xE62222, new Item.Properties()));
    public static final RegistryObject<Item> RAIL_TICK_EGG = ITEMS.register(
            "rail_tick_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.RAIL_TICK, 0x202228, 0xF5B82E, new Item.Properties()));
    public static final RegistryObject<Item> SLAG_BRUTE_EGG = ITEMS.register(
            "slag_brute_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.SLAG_BRUTE, 0x2A1A14, 0xFF7B1C, new Item.Properties()));
    public static final RegistryObject<Item> CRYO_SHADE_EGG = ITEMS.register(
            "cryo_shade_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.CRYO_SHADE, 0x12263A, 0x5CEEFF, new Item.Properties()));
    public static final RegistryObject<Item> BROOD_MATRIARCH_EGG = ITEMS.register(
            "brood_matriarch_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.BROOD_MATRIARCH, 0x1A281A, 0x6BFF5E, new Item.Properties()));

    // ── Voiced Lore Cassettes salvaged from Canyon Black Boxes (#01..#04) ──
    public static final RegistryObject<Item> LORE_CASSETTE_1 = ITEMS.register(
            "lore_cassette_1", () -> new LoreCassetteItem(1, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> LORE_CASSETTE_2 = ITEMS.register(
            "lore_cassette_2", () -> new LoreCassetteItem(2, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> LORE_CASSETTE_3 = ITEMS.register(
            "lore_cassette_3", () -> new LoreCassetteItem(3, new Item.Properties().stacksTo(1).rarity(Rarity.RARE)));
    public static final RegistryObject<Item> LORE_CASSETTE_4 = ITEMS.register(
            "lore_cassette_4", () -> new LoreCassetteItem(4, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    // ── Core gameplay tools & interactive block items ──
    public static final RegistryObject<Item> TETHER_ANCHOR_ITEM = describedBlock("tether_anchor", ModBlocks.TETHER_ANCHOR,
            "СИСТЕМА ПОЕЗДА", ChatFormatting.AQUA, "Лебёдка кислородного троса Ныряльщика.", "ПКМ — пристегнуть/подтянуть трос");
    public static final RegistryObject<Item> SONAR_CONSOLE_ITEM = describedBlock("sonar_console", ModBlocks.SONAR_CONSOLE,
            "СИСТЕМА ПОЕЗДА", ChatFormatting.GREEN, "Бортовой радар Диспетчера для поиска POI и мобов.", "ПКМ — открыть экран сонара");
    public static final RegistryObject<Item> BASE_DRIVE_ITEM = describedBlock("base_drive", ModBlocks.BASE_DRIVE,
            "СИСТЕМА ПОЕЗДА", ChatFormatting.GOLD, "Топка котла локомотива DR-1047.", "ПКМ топливом — заправить состав");
    public static final RegistryObject<Item> SIGNAL_FLARE = ITEMS.register(
            "signal_flare", () -> new SignalFlareItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> LOBBY_REMOTE = ITEMS.register(
            "lobby_remote", () -> new LobbyRemoteItem(new Item.Properties().stacksTo(1)));

    // ── Stylized storage & boarding ladders (v2.3) ──
    public static final RegistryObject<Item> SUPPLY_LOCKER_ITEM = describedBlock("supply_locker", ModBlocks.SUPPLY_LOCKER,
            "ХРАНИЛИЩЕ", ChatFormatting.GOLD, "Бронированный стальной шкаф снабжения на 27 слотов.", "ПКМ — открыть бортовой шкаф");
    public static final RegistryObject<Item> CARGO_CRATE_ITEM = describedBlock("cargo_crate", ModBlocks.CARGO_CRATE,
            "ХРАНИЛИЩЕ", ChatFormatting.GOLD, "Герметичный грузовой контейнер Бездны на 27 слотов.", "ПКМ — открыть контейнер");
    public static final RegistryObject<Item> TRAIN_LADDER_ITEM = describedBlock("train_ladder", ModBlocks.TRAIN_LADDER,
            "ДОСТУП", ChatFormatting.YELLOW, "Самонесущая стальная лестница с жёлтыми ступенями.", "Крепится на борт вагона для подъёма с виадука");

    // ── World & viaduct block items ──
    public static final RegistryObject<Item> ABYSS_SLATE_ITEM = describedBlock("abyss_slate", ModBlocks.ABYSS_SLATE,
            "ПОРОДА", ChatFormatting.DARK_GRAY, "Плотный тёмный сланец Каньона Бездны.", null);
    public static final RegistryObject<Item> WET_LOBBY_TILE_ITEM = describedBlock("wet_lobby_tile", ModBlocks.WET_LOBBY_TILE,
            "КОНСТРУКЦИЯ", ChatFormatting.DARK_GRAY, "Влажная станционная плитка глубокого депо.", null);
    public static final RegistryObject<Item> EMBER_SLATE_ITEM = describedBlock("ember_slate", ModBlocks.EMBER_SLATE,
            "ПОРОДА", ChatFormatting.RED, "Раскалённый сланец с тлеющими прожилками лавы.", null);
    public static final RegistryObject<Item> MOSSY_ABYSS_STONE_ITEM = describedBlock("mossy_abyss_stone", ModBlocks.MOSSY_ABYSS_STONE,
            "ПОРОДА", ChatFormatting.DARK_AQUA, "Сырой камень с биолюминесцентным налётом.", null);
    public static final RegistryObject<Item> VIADUCT_MASONRY_ITEM = describedBlock("viaduct_masonry", ModBlocks.VIADUCT_MASONRY,
            "МОСТОВОЙ БЛОК", ChatFormatting.GRAY, "Усиленный бетонный блок для настила и переходов.", "Подходит для ремонта мостов и вылазок");
    public static final RegistryObject<Item> VIADUCT_RAIL_ITEM = describedBlock("viaduct_rail", ModBlocks.VIADUCT_RAIL,
            "ПУТЬ", ChatFormatting.GRAY, "Тяжёлый стальной рельс на пропитанных шпалах.", null);
    public static final RegistryObject<Item> CATENARY_STRUT_ITEM = describedBlock("catenary_strut", ModBlocks.CATENARY_STRUT,
            "КОНСТРУКЦИЯ", ChatFormatting.GRAY, "Стальная опора контактной сети и ферм.", null);
    public static final RegistryObject<Item> SIGNAL_LAMP_ITEM = describedBlock("signal_lamp", ModBlocks.SIGNAL_LAMP,
            "СИГНАЛИЗАЦИЯ", ChatFormatting.RED, "Путевой сигнальный фонарь виадука.", null);
    public static final RegistryObject<Item> WATCHER_EYE_ITEM = describedBlock("watcher_eye", ModBlocks.WATCHER_EYE,
            "ОБЪЕКТ", ChatFormatting.DARK_RED, "Модуль наблюдения сторожевых башен каньона.", null);
    public static final RegistryObject<Item> HAZARD_STEEL_ITEM = describedBlock("hazard_steel", ModBlocks.HAZARD_STEEL,
            "БРОНЯ", ChatFormatting.YELLOW, "Усиленная сталь с предупредительной разметкой.", null);
    public static final RegistryObject<Item> CAUTION_SIGN_ITEM = describedBlock("caution_sign", ModBlocks.CAUTION_SIGN,
            "СИГНАЛИЗАЦИЯ", ChatFormatting.YELLOW, "Информационная табличка опасной зоны.", null);
    public static final RegistryObject<Item> TRACK_SWITCH_ITEM = describedBlock("track_switch", ModBlocks.TRACK_SWITCH,
            "СИГНАЛИЗАЦИЯ", ChatFormatting.GREEN, "Стрелочный пульт открытия семафорных ворот.", "ПКМ — открыть путь поезду");

    // ── Train hull & cab block items ──
    public static final RegistryObject<Item> TRAIN_HULL_DARK_ITEM = describedBlock("train_hull_dark", ModBlocks.TRAIN_HULL_DARK,
            "БРОНЯ", ChatFormatting.GRAY, "Тёмный клёпаный бронелист состава DR-1047.", null);
    public static final RegistryObject<Item> TRAIN_HULL_CRIMSON_ITEM = describedBlock("train_hull_crimson", ModBlocks.TRAIN_HULL_CRIMSON,
            "БРОНЯ", ChatFormatting.RED, "Алый бронепояс экспедиционного локомотива.", null);
    public static final RegistryObject<Item> TRAIN_GRATE_FLOOR_ITEM = describedBlock("train_grate_floor", ModBlocks.TRAIN_GRATE_FLOOR,
            "КОНСТРУКЦИЯ", ChatFormatting.GRAY, "Противоскользящий стальной решётчатый настил.", null);
    public static final RegistryObject<Item> TRAIN_WINDOW_ITEM = describedBlock("train_window", ModBlocks.TRAIN_WINDOW,
            "БРОНЯ", ChatFormatting.AQUA, "Армированный бронестеклопакет вагона.", null);
    public static final RegistryObject<Item> TRAIN_HEADLIGHT_ITEM = describedBlock("train_headlight", ModBlocks.TRAIN_HEADLIGHT,
            "ОСВЕЩЕНИЕ", ChatFormatting.YELLOW, "Головной прожектор локомотива DR-1047.", null);
    public static final RegistryObject<Item> CAB_LAMP_ITEM = describedBlock("cab_lamp", ModBlocks.CAB_LAMP,
            "ОСВЕЩЕНИЕ", ChatFormatting.GOLD, "Тёплый промышленный светильник в защитной клетке.", "Можно ставить в тёмных секторах и на поезде");
    public static final RegistryObject<Item> CAB_SEAT_ITEM = describedBlock("cab_seat", ModBlocks.CAB_SEAT,
            "КАБИНА", ChatFormatting.GOLD, "Кресло машиниста бронепоезда.", "ПКМ — сесть за пульт (Shift — встать)");
    public static final RegistryObject<Item> CAB_CONTROLS_ITEM = describedBlock("cab_controls", ModBlocks.CAB_CONTROLS,
            "КАБИНА", ChatFormatting.GOLD, "Консоль рычагов тяги и пневмотормоза.", "Колёсико / ПКМ / ЛКМ по рычагам");
    public static final RegistryObject<Item> CAB_GAUGES_ITEM = describedBlock("cab_gauges", ModBlocks.CAB_GAUGES,
            "КАБИНА", ChatFormatting.GOLD, "Аналоговая панель манометров, скорости и тяги.", null);
    public static final RegistryObject<Item> CAB_CRT_PANEL_ITEM = describedBlock("cab_crt_panel", ModBlocks.CAB_CRT_PANEL,
            "КАБИНА", ChatFormatting.GREEN, "ЭЛТ-монитор и блок тумблеров кабины.", "ПКМ по тумблерам — фары, двери, песок, гудок");
    public static final RegistryObject<Item> CAB_LINE_MAP_ITEM = describedBlock("cab_line_map", ModBlocks.CAB_LINE_MAP,
            "КАБИНА", ChatFormatting.GOLD, "Схема маршрута и индикатор приближения Стены.", null);
    public static final RegistryObject<Item> LOBBY_PANEL_ITEM = describedBlock("lobby_panel", ModBlocks.LOBBY_PANEL,
            "ТЕРМИНАЛ", ChatFormatting.GRAY, "Настенный терминал брифинга депо.", null);
    public static final RegistryObject<Item> CASSETTE_DECK_ITEM = describedBlock("cassette_deck", ModBlocks.CASSETTE_DECK,
            "АРХИВ", ChatFormatting.GOLD, "Бортовой кассетный магнитофон DR-1047.", "ПКМ кассетой — вставить и прослушать запись");
    public static final RegistryObject<Item> BLACK_BOX_ITEM = describedBlock("black_box", ModBlocks.BLACK_BOX,
            "АРХИВ", ChatFormatting.GOLD, "Аварийный бортовой самописец пропавших составов.", "ПКМ — вскрыть и извлечь озвученную аудиокассету");
    public static final RegistryObject<Item> REPAIR_NODE_ITEM = describedBlock("repair_node", ModBlocks.REPAIR_NODE,
            "СИСТЕМА ПОЕЗДА", ChatFormatting.YELLOW, "Узел диагностики и ремонта (котёл/тормоза/сонар).", "ПКМ Ломом Бездны (+50%) или рукой (+15%)");
    public static final RegistryObject<Item> UPGRADE_STATION_ITEM = describedBlock("upgrade_station", ModBlocks.UPGRADE_STATION,
            "СИСТЕМА ПОЕЗДА", ChatFormatting.LIGHT_PURPLE, "Верстак постоянных улучшений DR-1047.", "ПКМ — открыть меню апгрейдов состава");
    public static final RegistryObject<Item> CAB_SWITCH_PANEL_ITEM = describedBlock("cab_switch_panel", ModBlocks.CAB_SWITCH_PANEL,
            "КАБИНА", ChatFormatting.GOLD, "Боковой пульт из 8 подсвеченных тумблеров у кресла машиниста.", "ПКМ по тумблерам — фары, свет, дворники, гудок, песок, двери, лебёдка, сонар");
    public static final RegistryObject<Item> DUNGEON_PORTAL_ITEM = describedBlock("dungeon_portal", ModBlocks.DUNGEON_PORTAL,
            "ПОДЗЕМЕЛЬЕ", ChatFormatting.LIGHT_PURPLE, "Бронированный шлюз-лифт в подземный данж Бездны.", "ПКМ — спуститься в данж или вернуться на поверхность");
    public static final RegistryObject<Item> GUN_WORKBENCH_ITEM = describedBlock("gun_workbench", ModBlocks.GUN_WORKBENCH,
            "ОРУЖЕЙНАЯ", ChatFormatting.GOLD, "Оружейный верстак: сборка огнестрела, патронов и установка обвесов.", "ПКМ — открыть (стоит в вагоне DR-1047, доступен всем ролям)");

    // ── v2.5 New 3D Melee Weapons ───────────────────────────────────────────────
    public static final RegistryObject<Item> CROWBAR = ITEMS.register("crowbar",
            () -> new SpecialMeleeItem(ModToolTiers.ABYSS_ALLOY, 3, -2.0F, new Item.Properties(),
                    SpecialMeleeItem.EffectKind.ANTI_TICK, "ОРУЖИЕ · ТИР I", ChatFormatting.RED,
                    "Быстрая стальная монтировка путейца. +6 доп. урона по Рельсовым Клещам.", "ЛКМ — быстрый удар"));
    public static final RegistryObject<Item> SHOCK_BATON = ITEMS.register("shock_baton",
            () -> new SpecialMeleeItem(ModToolTiers.ABYSS_ALLOY, 3, -2.1F, new Item.Properties().rarity(Rarity.UNCOMMON),
                    SpecialMeleeItem.EffectKind.SHOCK, "ОРУЖИЕ · ТИР I", ChatFormatting.AQUA,
                    "Шоковая дубинка охраны депо. Замедляет и ослабляет врага разрядом.", "ЛКМ — электрошок"));
    public static final RegistryObject<Item> THERMAL_AXE = ITEMS.register("thermal_axe",
            () -> new SpecialMeleeItem(ModToolTiers.ABYSS_ALLOY, 5, -2.65F, new Item.Properties().rarity(Rarity.UNCOMMON),
                    SpecialMeleeItem.EffectKind.THERMAL, "ОРУЖИЕ · ТИР I", ChatFormatting.GOLD,
                    "Тяжёлый пожарный термотопор с раскалённой кромкой. Поджигает цель (4 с).", "ЛКМ — рубящий удар"));
    public static final RegistryObject<Item> CRYO_BLADE = ITEMS.register("cryo_blade",
            () -> new SpecialMeleeItem(ModToolTiers.ABYSS_EXO, 4, -2.15F, new Item.Properties().rarity(Rarity.RARE),
                    SpecialMeleeItem.EffectKind.CRYO, "ОРУЖИЕ · ТИР II", ChatFormatting.AQUA,
                    "Элитный клинок из крио-архивов. Сильно замораживает и замедляет врагов.", "ЛКМ — ледяной разрез"));
    public static final RegistryObject<Item> ABYSS_HAMMER = ITEMS.register("abyss_hammer",
            () -> new SpecialMeleeItem(ModToolTiers.ABYSS_EXO, 7, -3.05F, new Item.Properties().rarity(Rarity.EPIC),
                    SpecialMeleeItem.EffectKind.QUAKE, "ОРУЖИЕ · ТИР II", ChatFormatting.LIGHT_PURPLE,
                    "Титановый молот Бездны. Создаёт ударную волну (3.2 м) по всем врагам вокруг.", "ЛКМ — сокрушающий удар"));

    // ── v2.5 Firearms, Ammo & Modular Attachments ───────────────────────────────
    public static final RegistryObject<Item> SCRAP_PISTOL = ITEMS.register("scrap_pistol",
            () -> new FirearmItem(GunType.SCRAP_PISTOL, new Item.Properties()));
    public static final RegistryObject<Item> TRENCH_SHOTGUN = ITEMS.register("trench_shotgun",
            () -> new FirearmItem(GunType.TRENCH_SHOTGUN, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> RAIL_SMG = ITEMS.register("rail_smg",
            () -> new FirearmItem(GunType.RAIL_SMG, new Item.Properties().rarity(Rarity.UNCOMMON)));
    public static final RegistryObject<Item> ABYSS_RIFLE = ITEMS.register("abyss_rifle",
            () -> new FirearmItem(GunType.ABYSS_RIFLE, new Item.Properties().rarity(Rarity.RARE)));
    public static final RegistryObject<Item> PLASMA_CARBINE = ITEMS.register("plasma_carbine",
            () -> new FirearmItem(GunType.PLASMA_CARBINE, new Item.Properties().rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> PISTOL_AMMO = ITEMS.register("pistol_ammo",
            () -> new DescribedItem(new Item.Properties().stacksTo(64),
                    "ПАТРОНЫ", ChatFormatting.YELLOW, "Патроны калибра 9мм для револьвера «Шлак-6» и ПП «Импульс-С».", "Нажмите [R] для перезарядки"));
    public static final RegistryObject<Item> SHOTGUN_SHELL = ITEMS.register("shotgun_shell",
            () -> new DescribedItem(new Item.Properties().stacksTo(64),
                    "ПАТРОНЫ", ChatFormatting.GOLD, "Охотничья картечь 12к (6 дробин) для дробовика «Виадук-12».", "Нажмите [R] для перезарядки"));
    public static final RegistryObject<Item> RIFLE_AMMO = ITEMS.register("rifle_ammo",
            () -> new DescribedItem(new Item.Properties().stacksTo(64),
                    "ПАТРОНЫ", ChatFormatting.RED, "Бронебойные патроны 7.62мм для винтовки «АК-1047».", "Нажмите [R] для перезарядки"));
    public static final RegistryObject<Item> PLASMA_CELL = ITEMS.register("plasma_cell",
            () -> new DescribedItem(new Item.Properties().stacksTo(64).rarity(Rarity.RARE),
                    "ПАТРОНЫ", ChatFormatting.LIGHT_PURPLE, "Высоковольтные плазмоячейки для карабина «Разлом».", "Нажмите [R] для перезарядки"));

    public static final RegistryObject<Item> ATT_HOLO_SIGHT = ITEMS.register("att_holo_sight",
            () -> new DescribedItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                    "ОБВЕС ОРУЖИЯ", ChatFormatting.AQUA, "Коллиматорный прицел: −45% разброс пуль.", "Устанавливается на Оружейном верстаке"));
    public static final RegistryObject<Item> ATT_HEAVY_BARREL = ITEMS.register("att_heavy_barrel",
            () -> new DescribedItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                    "ОБВЕС ОРУЖИЯ", ChatFormatting.GOLD, "Удлинённый ствол: +25% урон и +18% скорость пули.", "Устанавливается на Оружейном верстаке"));
    public static final RegistryObject<Item> ATT_EXT_MAG = ITEMS.register("att_ext_mag",
            () -> new DescribedItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON),
                    "ОБВЕС ОРУЖИЯ", ChatFormatting.GREEN, "Расширенный магазин: +50% ёмкость магазина.", "Устанавливается на Оружейном верстаке"));
    public static final RegistryObject<Item> ATT_COMPENSATOR = ITEMS.register("att_compensator",
            () -> new DescribedItem(new Item.Properties().stacksTo(16).rarity(Rarity.RARE),
                    "ОБВЕС ОРУЖИЯ", ChatFormatting.YELLOW, "Компенсатор: +30% скорострельность и ниже отдача.", "Устанавливается на Оружейном верстаке"));
    public static final RegistryObject<Item> ATT_INCENDIARY_MOD = ITEMS.register("att_incendiary_mod",
            () -> new DescribedItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC),
                    "ОБВЕС ОРУЖИЯ", ChatFormatting.RED, "Зажигательный модуль: поджигает врагов и +2.5 ед. урона.", "Устанавливается на Оружейном верстаке"));

    private ModItems() {
    }

    private static RegistryObject<Item> describedBlock(String name, RegistryObject<Block> block,
                                                       String category, ChatFormatting color,
                                                       String summary, String usage) {
        return ITEMS.register(name, () -> new DescribedItem.DescribedBlock(
                block.get(), new Item.Properties(), category, color, summary, usage));
    }

    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
