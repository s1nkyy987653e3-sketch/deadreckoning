package com.deadreckoning.gun;

import com.deadreckoning.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/**
 * 5 modular firearm attachments installable/removable at the {@link GunWorkbenchBlock} («Оружейный верстак»).
 * Each gun can hold all 5 attachment slots simultaneously!
 */
public enum GunAttachment {
    HOLO_SIGHT(
            0, "att_holo_sight", "Коллиматорный прицел", "−35% разброс · +точность",
            ChatFormatting.AQUA, 0xFF4CEEFF, ModItems.ATT_HOLO_SIGHT,
            6, 0, 0 // scrap, alloy, core
    ),
    HEAVY_BARREL(
            1, "att_heavy_barrel", "Удлинённый ствол", "+18% урон · быстрее пуля",
            ChatFormatting.GOLD, 0xFFFFB844, ModItems.ATT_HEAVY_BARREL,
            7, 1, 0
    ),
    EXT_MAG(
            2, "att_ext_mag", "Расширенный магазин", "+35% ёмкость магазина",
            ChatFormatting.GREEN, 0xFF55E088, ModItems.ATT_EXT_MAG,
            6, 1, 0
    ),
    COMPENSATOR(
            3, "att_compensator", "Компенсатор отдачи", "+20% скорострельность · ↓отдача",
            ChatFormatting.YELLOW, 0xFFFFE055, ModItems.ATT_COMPENSATOR,
            6, 2, 0
    ),
    INCENDIARY_MOD(
            4, "att_incendiary_mod", "Зажигательный модуль", "Поджог +1.5 ед. доп. урона",
            ChatFormatting.RED, 0xFFFF5533, ModItems.ATT_INCENDIARY_MOD,
            6, 2, 2
    );

    private final int index;
    private final String nbtKey;
    private final String titleRu;
    private final String effectRu;
    private final ChatFormatting chatColor;
    private final int rgb;
    private final Supplier<Item> itemSupplier;
    private final int scrapCost;
    private final int alloyCost;
    private final int coreCost;

    GunAttachment(int index, String nbtKey, String titleRu, String effectRu,
                  ChatFormatting chatColor, int rgb, Supplier<Item> itemSupplier,
                  int scrapCost, int alloyCost, int coreCost) {
        this.index = index;
        this.nbtKey = nbtKey;
        this.titleRu = titleRu;
        this.effectRu = effectRu;
        this.chatColor = chatColor;
        this.rgb = rgb;
        this.itemSupplier = itemSupplier;
        this.scrapCost = scrapCost;
        this.alloyCost = alloyCost;
        this.coreCost = coreCost;
    }

    public int getIndex() { return index; }
    public String getNbtKey() { return nbtKey; }
    public String getTitleRu() { return titleRu; }
    public String getEffectRu() { return effectRu; }
    public ChatFormatting getChatColor() { return chatColor; }
    public int getRgb() { return rgb; }
    public Item getItem() { return itemSupplier.get(); }
    public int getScrapCost() { return scrapCost; }
    public int getAlloyCost() { return alloyCost; }
    public int getCoreCost() { return coreCost; }

    public static GunAttachment byIndex(int idx) {
        GunAttachment[] v = values();
        return v[Math.floorMod(idx, v.length)];
    }
}
