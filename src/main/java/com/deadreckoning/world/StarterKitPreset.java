package com.deadreckoning.world;

import com.deadreckoning.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Selectable starting loadout kits configurable separately for Dispatcher & Diver
 * inside both the Lobby Menu ([K]) and the World Setup screen!
 */
public enum StarterKitPreset {
    MINIMAL(0, "МИНИМУМ", "Ключ, кирка, 2 пайка, 2 брикета", 0xFF9AA5B4),
    STANDARD(1, "СТАНДАРТ", "Ключ, кирка, револьвер + 18п, 2 инъект., 4 пайка", 0xFF55E088),
    COMBAT(2, "БОЕВОЙ", "Дробовик + 24к, термотопор, броня (2/4), 3 инъект.", 0xFFFF6644),
    ENGINEER(3, "ИНЖЕНЕР", "Револьвер + 18п, 14 лома, 1 ядро, 12 брик., 2 ячейки", 0xFFFFC844),
    SCOUT(4, "РАЗВЕДЧИК", "ПП + 48п, электродубинка, 4 O₂, 8 флаеров, броня (2/4)", 0xFF46D4FF),
    ARSENAL(5, "АРСЕНАЛ", "Винтовка + 40п, фулл броня Тир I, 20 лома, 2 ядра", 0xFFC86BFF);

    private final int index;
    private final String titleRu;
    private final String summaryRu;
    private final int accentColor;

    StarterKitPreset(int index, String titleRu, String summaryRu, int accentColor) {
        this.index = index;
        this.titleRu = titleRu;
        this.summaryRu = summaryRu;
        this.accentColor = accentColor;
    }

    public int getIndex() { return index; }
    public String getTitleRu() { return titleRu; }
    public String getSummaryRu() { return summaryRu; }
    public int getAccentColor() { return accentColor; }

    public StarterKitPreset step(int delta) {
        StarterKitPreset[] vals = values();
        return vals[Math.floorMod(this.index + delta, vals.length)];
    }

    public static StarterKitPreset byIndex(int idx) {
        StarterKitPreset[] vals = values();
        return vals[Math.floorMod(idx, vals.length)];
    }

    /**
     * Grants this starter kit cleanly to {@code player}, factoring in whether they are Dispatcher or Diver.
     */
    public void applyTo(ServerPlayer player, boolean isDispatcher, boolean isSolo) {
        player.getInventory().clearContent();
        switch (this) {
            case MINIMAL -> {
                give(player, new ItemStack(ModItems.WRENCH_BLADE.get(), 1));
                give(player, new ItemStack(ModItems.RIVET_PICK.get(), 1));
                give(player, new ItemStack(ModItems.RATION_PACK.get(), 2));
                give(player, new ItemStack(ModItems.COAL_BRIQUETTE.get(), 2));
                give(player, new ItemStack(ModItems.MED_INJECTOR.get(), 1));
                if (isDispatcher) give(player, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
                else give(player, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 1));
            }
            case STANDARD -> {
                give(player, new ItemStack(isDispatcher ? ModItems.WRENCH_BLADE.get() : ModItems.CROWBAR.get(), 1));
                give(player, new ItemStack(ModItems.SCRAP_PISTOL.get(), 1));
                give(player, new ItemStack(ModItems.RIVET_PICK.get(), 1));
                give(player, new ItemStack(ModItems.PISTOL_AMMO.get(), 18));
                give(player, new ItemStack(ModItems.MED_INJECTOR.get(), 2));
                give(player, new ItemStack(ModItems.RATION_PACK.get(), 4));
                give(player, new ItemStack(ModItems.COAL_BRIQUETTE.get(), isDispatcher ? 6 : 3));
                give(player, new ItemStack(ModItems.ABYSS_SCRAP.get(), 4));
                if (isDispatcher) {
                    give(player, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
                } else {
                    give(player, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 2));
                    give(player, new ItemStack(ModItems.SIGNAL_FLARE.get(), 4));
                    give(player, new ItemStack(ModItems.VIADUCT_MASONRY_ITEM.get(), 12));
                }
                if (isSolo) {
                    give(player, new ItemStack(ModItems.SIGNAL_FLARE.get(), 4));
                    give(player, new ItemStack(ModItems.VIADUCT_MASONRY_ITEM.get(), 12));
                }
            }
            case COMBAT -> {
                give(player, new ItemStack(ModItems.TRENCH_SHOTGUN.get(), 1));
                give(player, new ItemStack(ModItems.THERMAL_AXE.get(), 1));
                give(player, new ItemStack(ModItems.RIVET_PICK.get(), 1));
                give(player, new ItemStack(ModItems.SHOTGUN_SHELL.get(), 24));
                give(player, new ItemStack(ModItems.MED_INJECTOR.get(), 3));
                give(player, new ItemStack(ModItems.RATION_PACK.get(), 4));
                give(player, new ItemStack(ModItems.RAIL_SCRAP_HELMET.get(), 1));
                give(player, new ItemStack(ModItems.RAIL_SCRAP_CHESTPLATE.get(), 1));
                if (isDispatcher) give(player, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
                else give(player, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 2));
                give(player, new ItemStack(ModItems.COAL_BRIQUETTE.get(), 4));
            }
            case ENGINEER -> {
                give(player, new ItemStack(ModItems.WRENCH_BLADE.get(), 1));
                give(player, new ItemStack(ModItems.SCRAP_PISTOL.get(), 1));
                give(player, new ItemStack(ModItems.RIVET_PICK.get(), 1));
                give(player, new ItemStack(ModItems.PISTOL_AMMO.get(), 18));
                give(player, new ItemStack(ModItems.ABYSS_SCRAP.get(), 14));
                give(player, new ItemStack(ModItems.ABYSS_CORE.get(), 1));
                give(player, new ItemStack(ModItems.COAL_BRIQUETTE.get(), 12));
                give(player, new ItemStack(ModItems.REFINED_FUEL_CELL.get(), 2));
                give(player, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
                give(player, new ItemStack(ModItems.MED_INJECTOR.get(), 2));
                give(player, new ItemStack(ModItems.RATION_PACK.get(), 4));
                give(player, new ItemStack(ModItems.VIADUCT_MASONRY_ITEM.get(), 16));
            }
            case SCOUT -> {
                give(player, new ItemStack(ModItems.RAIL_SMG.get(), 1));
                give(player, new ItemStack(ModItems.SHOCK_BATON.get(), 1));
                give(player, new ItemStack(ModItems.RIVET_PICK.get(), 1));
                give(player, new ItemStack(ModItems.PISTOL_AMMO.get(), 48));
                give(player, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 4));
                give(player, new ItemStack(ModItems.SIGNAL_FLARE.get(), 8));
                give(player, new ItemStack(ModItems.MED_INJECTOR.get(), 2));
                give(player, new ItemStack(ModItems.RATION_PACK.get(), 5));
                give(player, new ItemStack(ModItems.RAIL_SCRAP_LEGGINGS.get(), 1));
                give(player, new ItemStack(ModItems.RAIL_SCRAP_BOOTS.get(), 1));
                give(player, new ItemStack(ModItems.VIADUCT_MASONRY_ITEM.get(), 20));
                if (isDispatcher) give(player, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
            }
            case ARSENAL -> {
                give(player, new ItemStack(ModItems.ABYSS_RIFLE.get(), 1));
                give(player, new ItemStack(ModItems.THERMAL_AXE.get(), 1));
                give(player, new ItemStack(ModItems.RIVET_PICK.get(), 1));
                give(player, new ItemStack(ModItems.RIFLE_AMMO.get(), 40));
                give(player, new ItemStack(ModItems.ATT_HOLO_SIGHT.get(), 1));
                give(player, new ItemStack(ModItems.RAIL_SCRAP_HELMET.get(), 1));
                give(player, new ItemStack(ModItems.RAIL_SCRAP_CHESTPLATE.get(), 1));
                give(player, new ItemStack(ModItems.RAIL_SCRAP_LEGGINGS.get(), 1));
                give(player, new ItemStack(ModItems.RAIL_SCRAP_BOOTS.get(), 1));
                give(player, new ItemStack(ModItems.ABYSS_SCRAP.get(), 20));
                give(player, new ItemStack(ModItems.ABYSS_CORE.get(), 2));
                give(player, new ItemStack(ModItems.COAL_BRIQUETTE.get(), 16));
                give(player, new ItemStack(ModItems.REFINED_FUEL_CELL.get(), 2));
                give(player, new ItemStack(ModItems.MED_INJECTOR.get(), 4));
                give(player, new ItemStack(ModItems.OXYGEN_CANISTER.get(), 3));
                give(player, new ItemStack(ModItems.RATION_PACK.get(), 6));
                give(player, new ItemStack(ModItems.SKY_SHIELD_VISOR.get(), 1));
            }
        }
        player.containerMenu.broadcastChanges();
    }

    private static void give(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty()) {
            player.getInventory().add(stack);
        }
    }
}
