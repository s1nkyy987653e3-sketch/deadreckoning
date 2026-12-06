package com.deadreckoning.world;

import net.minecraft.ChatFormatting;

/**
 * The 3 distinct subterranean teleportable dungeon archetypes discovered across the Abyssal Canyon.
 * Each dungeon generates its own block palette, architectural mood, exclusive boss/guardian mobs,
 * environmental hazards, and specialized high-tier loot tables.
 */
public enum DungeonType {
    REACTOR_VAULT(
            0,
            "reactor_vault",
            "РЕАКТОРНЫЙ БУНКЕР",
            "Расплавленные турбины и шлаковые галереи. Охраняется Шлаковыми Громилами и Пепельными Сталкерами.",
            ChatFormatting.GOLD,
            0xFFFF7A26,
            0xFFAA2814
    ),
    CRYO_ARCHIVE(
            1,
            "cryo_archive",
            "КРИО-АРХИВ СЕКТОРА",
            "Промерзшие серверные и криокамеры. Патрулируется Крио-Тенями и Рельсовыми Призраками.",
            ChatFormatting.AQUA,
            0xFF3CE8FF,
            0xFF1A5B8A
    ),
    NEST_MINE(
            2,
            "nest_mine",
            "ШАХТА ГНЕЗДОВИЩА",
            "Заброшенный рудник, захваченный паразитами. Логово Матки Выводка и роя Рельсовых Клещей.",
            ChatFormatting.GREEN,
            0xFF66FF5E,
            0xFF285C24
    );

    private final int index;
    private final String id;
    private final String displayName;
    private final String description;
    private final ChatFormatting chatColor;
    private final int primaryRgb;
    private final int secondaryRgb;

    DungeonType(int index, String id, String displayName, String description,
                ChatFormatting chatColor, int primaryRgb, int secondaryRgb) {
        this.index = index;
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.chatColor = chatColor;
        this.primaryRgb = primaryRgb;
        this.secondaryRgb = secondaryRgb;
    }

    public int getIndex() { return index; }
    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public String getDescription() { return description; }
    public ChatFormatting getChatColor() { return chatColor; }
    public int getPrimaryRgb() { return primaryRgb; }
    public int getSecondaryRgb() { return secondaryRgb; }

    public static DungeonType byIndex(int idx) {
        DungeonType[] vals = values();
        return vals[Math.floorMod(idx, vals.length)];
    }
}
