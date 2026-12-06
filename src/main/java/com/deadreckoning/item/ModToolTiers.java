package com.deadreckoning.item;

import com.deadreckoning.registry.ModItems;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Custom salvaged alloy tool tier for industrial Abyssal Rail equipment.
 */
public enum ModToolTiers implements Tier {
    ABYSS_ALLOY(2, 540, 7.5F, 2.5F, 12);

    private final int level;
    private final int uses;
    private final float speed;
    private final float damage;
    private final int enchantmentValue;

    ModToolTiers(int level, int uses, float speed, float damage, int enchantmentValue) {
        this.level = level;
        this.uses = uses;
        this.speed = speed;
        this.damage = damage;
        this.enchantmentValue = enchantmentValue;
    }

    @Override
    public int getUses() { return uses; }

    @Override
    public float getSpeed() { return speed; }

    @Override
    public float getAttackDamageBonus() { return damage; }

    @Override
    public int getLevel() { return level; }

    @Override
    public int getEnchantmentValue() { return enchantmentValue; }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.of(ModItems.ABYSS_SCRAP.get());
    }
}
