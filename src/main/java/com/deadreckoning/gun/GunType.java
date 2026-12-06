package com.deadreckoning.gun;

import com.deadreckoning.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;

import java.util.function.Supplier;

/**
 * All 5 Dead Reckoning firearms craftable at the Gun Workbench & found inside tiered Dungeons.
 */
public enum GunType {
    SCRAP_PISTOL(
            0, "Револьвер «Шлак-6»", "ОГНЕСТРЕЛ · ТИР I", ChatFormatting.YELLOW,
            6.0F, 1, 11, 6, 2.2F, 4.0F, 2.2F, 30,
            ModItems.PISTOL_AMMO, "9мм", 0xFFFFD866, 1.45F, false,
            ModItems.SCRAP_PISTOL, 8, 0, 0
    ),
    TRENCH_SHOTGUN(
            1, "Дробовик «Виадук-12»", "ОГНЕСТРЕЛ · ТИР I", ChatFormatting.GOLD,
            2.6F, 6, 23, 5, 8.2F, 3.6F, 4.8F, 44,
            ModItems.SHOTGUN_SHELL, "12к дробь", 0xFFFF8833, 0.72F, false,
            ModItems.TRENCH_SHOTGUN, 14, 1, 0
    ),
    RAIL_SMG(
            2, "ПП «Импульс-С»", "ОГНЕСТРЕЛ · ТИР I", ChatFormatting.AQUA,
            3.4F, 1, 4, 20, 4.4F, 4.2F, 1.4F, 36,
            ModItems.PISTOL_AMMO, "9мм", 0xFF7CEEFF, 1.75F, false,
            ModItems.RAIL_SMG, 14, 2, 0
    ),
    ABYSS_RIFLE(
            3, "Винтовка «АК-1047»", "ОГНЕСТРЕЛ · ТИР II", ChatFormatting.RED,
            7.0F, 1, 7, 18, 1.8F, 5.0F, 2.4F, 42,
            ModItems.RIFLE_AMMO, "7.62мм", 0xFFFFB244, 1.05F, false,
            ModItems.ABYSS_RIFLE, 16, 4, 2
    ),
    PLASMA_CARBINE(
            4, "Карабин «Разлом»", "ПЛАЗМА · ТИР II", ChatFormatting.LIGHT_PURPLE,
            11.0F, 1, 11, 10, 0.9F, 5.4F, 1.6F, 48,
            ModItems.PLASMA_CELL, "Плазма", 0xFFCE6BFF, 1.90F, true,
            ModItems.PLASMA_CARBINE, 14, 6, 3
    );

    private final int index;
    private final String titleRu;
    private final String categoryRu;
    private final ChatFormatting chatColor;
    private final float damagePerPellet;
    private final int pellets;
    private final int cooldownTicks;
    private final int magSize;
    private final float spreadDeg;
    private final float bulletSpeed;
    private final float recoilDeg;
    private final int reloadTicks;
    private final Supplier<Item> ammoItem;
    private final String ammoLabelRu;
    private final int tracerRgb;
    private final float soundPitch;
    private final boolean plasma;
    private final Supplier<Item> gunItem;
    private final int scrapCost;
    private final int alloyCost;
    private final int coreCost;

    GunType(int index, String titleRu, String categoryRu, ChatFormatting chatColor,
            float damagePerPellet, int pellets, int cooldownTicks, int magSize,
            float spreadDeg, float bulletSpeed, float recoilDeg, int reloadTicks,
            Supplier<Item> ammoItem, String ammoLabelRu, int tracerRgb, float soundPitch, boolean plasma,
            Supplier<Item> gunItem, int scrapCost, int alloyCost, int coreCost) {
        this.index = index;
        this.titleRu = titleRu;
        this.categoryRu = categoryRu;
        this.chatColor = chatColor;
        this.damagePerPellet = damagePerPellet;
        this.pellets = pellets;
        this.cooldownTicks = cooldownTicks;
        this.magSize = magSize;
        this.spreadDeg = spreadDeg;
        this.bulletSpeed = bulletSpeed;
        this.recoilDeg = recoilDeg;
        this.reloadTicks = reloadTicks;
        this.ammoItem = ammoItem;
        this.ammoLabelRu = ammoLabelRu;
        this.tracerRgb = tracerRgb;
        this.soundPitch = soundPitch;
        this.plasma = plasma;
        this.gunItem = gunItem;
        this.scrapCost = scrapCost;
        this.alloyCost = alloyCost;
        this.coreCost = coreCost;
    }

    public int getIndex() { return index; }
    public String getTitleRu() { return titleRu; }
    public String getCategoryRu() { return categoryRu; }
    public ChatFormatting getChatColor() { return chatColor; }
    public float getDamagePerPellet() { return damagePerPellet; }
    public int getPellets() { return pellets; }
    public int getCooldownTicks() { return cooldownTicks; }
    public int getMagSize() { return magSize; }
    public float getSpreadDeg() { return spreadDeg; }
    public float getBulletSpeed() { return bulletSpeed; }
    public float getRecoilDeg() { return recoilDeg; }
    public int getReloadTicks() { return reloadTicks; }
    public Item getAmmoItem() { return ammoItem.get(); }
    public String getAmmoLabelRu() { return ammoLabelRu; }
    public int getTracerRgb() { return tracerRgb; }
    public float getSoundPitch() { return soundPitch; }
    public boolean isPlasma() { return plasma; }
    public Item getGunItem() { return gunItem.get(); }
    public int getScrapCost() { return scrapCost; }
    public int getAlloyCost() { return alloyCost; }
    public int getCoreCost() { return coreCost; }

    public static GunType byIndex(int idx) {
        GunType[] v = values();
        return v[Math.floorMod(idx, v.length)];
    }
}
