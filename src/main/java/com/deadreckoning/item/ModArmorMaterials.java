package com.deadreckoning.item;

import com.deadreckoning.DeadReckoningMod;
import com.deadreckoning.registry.ModItems;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.EnumMap;
import java.util.function.Supplier;

/**
 * Custom Dead Reckoning industrial armor tiers:
 * <ul>
 *   <li>{@link #RAIL_SCRAP} — Tier 1 salvaged steel rail-worker plating (crafted from Abyss Scrap).</li>
 *   <li>{@link #ABYSS_EXO} — Tier 2 pressurized Abyssal Exo-Rig (forged from Dungeon Abyss Alloy & Cores).</li>
 * </ul>
 */
public enum ModArmorMaterials implements ArmorMaterial {
    RAIL_SCRAP(
            "rail_scrap",
            20,
            makeMap(2, 5, 6, 3),
            10,
            SoundEvents.ARMOR_EQUIP_IRON,
            0.8F,
            0.05F,
            () -> Ingredient.of(ModItems.ABYSS_SCRAP.get())
    ),
    ABYSS_EXO(
            "abyss_exo",
            36,
            makeMap(4, 7, 9, 4),
            16,
            SoundEvents.ARMOR_EQUIP_NETHERITE,
            2.6F,
            0.15F,
            () -> Ingredient.of(ModItems.ABYSS_ALLOY.get())
    );

    private static final EnumMap<ArmorItem.Type, Integer> BASE_DURABILITY = makeMap(13, 15, 16, 11);

    private final String name;
    private final int durabilityMultiplier;
    private final EnumMap<ArmorItem.Type, Integer> protection;
    private final int enchantability;
    private final SoundEvent equipSound;
    private final float toughness;
    private final float knockbackResistance;
    private final Supplier<Ingredient> repairIngredient;

    ModArmorMaterials(String name, int durabilityMultiplier, EnumMap<ArmorItem.Type, Integer> protection,
                      int enchantability, SoundEvent equipSound, float toughness, float knockbackResistance,
                      Supplier<Ingredient> repairIngredient) {
        this.name = name;
        this.durabilityMultiplier = durabilityMultiplier;
        this.protection = protection;
        this.enchantability = enchantability;
        this.equipSound = equipSound;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
        this.repairIngredient = repairIngredient;
    }

    private static EnumMap<ArmorItem.Type, Integer> makeMap(int boots, int leggings, int chest, int helm) {
        EnumMap<ArmorItem.Type, Integer> m = new EnumMap<>(ArmorItem.Type.class);
        m.put(ArmorItem.Type.BOOTS, boots);
        m.put(ArmorItem.Type.LEGGINGS, leggings);
        m.put(ArmorItem.Type.CHESTPLATE, chest);
        m.put(ArmorItem.Type.HELMET, helm);
        return m;
    }

    @Override
    public int getDurabilityForType(ArmorItem.Type type) {
        return BASE_DURABILITY.get(type) * durabilityMultiplier;
    }

    @Override
    public int getDefenseForType(ArmorItem.Type type) {
        return protection.get(type);
    }

    @Override
    public int getEnchantmentValue() {
        return enchantability;
    }

    @Override
    public SoundEvent getEquipSound() {
        return equipSound;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return repairIngredient.get();
    }

    @Override
    public String getName() {
        return DeadReckoningMod.MOD_ID + ":" + name;
    }

    @Override
    public float getToughness() {
        return toughness;
    }

    @Override
    public float getKnockbackResistance() {
        return knockbackResistance;
    }
}
