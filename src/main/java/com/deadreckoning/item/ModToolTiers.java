package com.deadreckoning.item;

import com.deadreckoning.registry.ModItems;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Custom Dead Reckoning weapon & tool tiers:
 * <ul>
 *   <li>{@link #ABYSS_ALLOY} — Tier 1 salvaged Abyss Scrap equipment (Wrench Blade, Rivet Pick).</li>
 *   <li>{@link #ABYSS_EXO} — Tier 2 forged Dungeon Abyss Alloy equipment (Arc Cutter, Pneumatic Drill).</li>
 * </ul>
 */
public enum ModToolTiers implements Tier {
    ABYSS_ALLOY(2, 540, 7.5F, 2.5F, 12, false),
    ABYSS_EXO(4, 1480, 11.0F, 5.0F, 16, true);

    private final int level;
    private final int uses;
    private final float speed;
    private final float damage;
    private final int enchantmentValue;
    private final boolean exo;

    ModToolTiers(int level, int uses, float speed, float damage, int enchantmentValue, boolean exo) {
        this.level = level;
        this.uses = uses;
        this.speed = speed;
        this.damage = damage;
        this.enchantmentValue = enchantmentValue;
        this.exo = exo;
    }

    @Override
    public int getUses() {
        return uses;
    }

    @Override
    public float getSpeed() {
        return speed;
    }

    @Override
    public float getAttackDamageBonus() {
        return damage;
    }

    @Override
    public int getLevel() {
        return level;
    }

    @Override
    public int getEnchantmentValue() {
        return enchantmentValue;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(exo ? ModItems.ABYSS_ALLOY.get() : ModItems.ABYSS_SCRAP.get());
    }
}
