package com.deadreckoning.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Custom expedition armor piece with unified Russian Dead Reckoning tooltips & set-bonus helpers.
 */
public class ExpeditionArmorItem extends ArmorItem {
    private final String category;
    private final ChatFormatting accent;
    private final String summary;
    private final String bonusLine;

    public ExpeditionArmorItem(ArmorMaterial material, Type type, Properties properties,
                               String category, ChatFormatting accent, String summary, String bonusLine) {
        super(material, type, properties);
        this.category = category;
        this.accent = accent;
        this.summary = summary;
        this.bonusLine = bonusLine;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.appendStandard(tooltip, category, accent, summary, bonusLine);
    }

    public static int countEquippedPieces(Player player, ModArmorMaterials mat) {
        int count = 0;
        for (ItemStack s : player.getArmorSlots()) {
            if (s.getItem() instanceof ArmorItem ai && ai.getMaterial() == mat) {
                count++;
            }
        }
        return count;
    }

    public static boolean hasFullSet(Player player, ModArmorMaterials mat) {
        return countEquippedPieces(player, mat) >= 4;
    }
}
