package com.deadreckoning.world;

import net.minecraft.ChatFormatting;
import net.minecraft.world.BossEvent;

/**
 * 5 distinct subterranean dungeon themes discovered across the Abyssal Canyon:
 * each can generate as either a procedurally varied <b>Small Dungeon</b> (6 unique layouts)
 * or a massive 2-floor <b>Mega-Dungeon</b> with a named Boss & Boss Bar!
 */
public enum DungeonType {
    REACTOR_VAULT(
            0, "reactor_vault", "РЕАКТОРНЫЙ БУНКЕР",
            "Расплавленные турбины и шлаковые галереи. Много топлива, сплава и огненного оружия.",
            "Владыка Реактора", BossEvent.BossBarColor.YELLOW,
            ChatFormatting.GOLD, 0xFFFF7A26, 0xFFAA2814
    ),
    CRYO_ARCHIVE(
            1, "cryo_archive", "КРИО-АРХИВ СЕКТОРА",
            "Промёрзшие серверные и криокамеры. Хранит броню, ядра Бездны и крио-клинки.",
            "Архивариус Вечного Холода", BossEvent.BossBarColor.BLUE,
            ChatFormatting.AQUA, 0xFF3CE8FF, 0xFF1A5B8A
    ),
    NEST_MINE(
            2, "nest_mine", "ШАХТА ГНЕЗДОВИЩА",
            "Заброшенный рудник с паразитами. Богат ломом Бездны, медициной и трофеями.",
            "Королева Гнездовища", BossEvent.BossBarColor.GREEN,
            ChatFormatting.GREEN, 0xFF66FF5E, 0xFF285C24
    ),
    ARMORY_BUNKER(
            3, "armory_bunker", "ВОЕННЫЙ АРСЕНАЛ",
            "Опечатанный склад охраны виадука. Максимум огнестрела, патронов и обвесов!",
            "Командир Арсенала", BossEvent.BossBarColor.RED,
            ChatFormatting.RED, 0xFFFF4A4A, 0xFF7D1B1B
    ),
    VOID_LAB(
            4, "void_lab", "ЛАБОРАТОРИЯ РАЗЛОМА",
            "Секретный комплекс изучения Стены. Плазменное оружие, экзо-броня и редкие ядра.",
            "Хранитель Разлома", BossEvent.BossBarColor.PURPLE,
            ChatFormatting.LIGHT_PURPLE, 0xFFD06BFF, 0xFF4F1D7A
    );

    private final int index;
    private final String id;
    private final String displayName;
    private final String description;
    private final String bossNameRu;
    private final BossEvent.BossBarColor bossBarColor;
    private final ChatFormatting chatColor;
    private final int primaryRgb;
    private final int secondaryRgb;

    DungeonType(int index, String id, String displayName, String description,
                String bossNameRu, BossEvent.BossBarColor bossBarColor,
                ChatFormatting chatColor, int primaryRgb, int secondaryRgb) {
        this.index = index;
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.bossNameRu = bossNameRu;
        this.bossBarColor = bossBarColor;
        this.chatColor = chatColor;
        this.primaryRgb = primaryRgb;
        this.secondaryRgb = secondaryRgb;
    }

    public int getIndex() { return index; }
    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
    public String getBossNameRu() { return bossNameRu; }
    public BossEvent.BossBarColor getBossBarColor() { return bossBarColor; }
    public ChatFormatting getChatColor() { return chatColor; }
    public int getPrimaryRgb() { return primaryRgb; }
    public int getSecondaryRgb() { return secondaryRgb; }

    public static DungeonType byIndex(int idx) {
        DungeonType[] vals = values();
        return vals[Math.floorMod(idx, vals.length)];
    }
}
