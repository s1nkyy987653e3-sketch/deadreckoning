package com.deadreckoning.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Cohesive Dead Reckoning item & tool wrappers displaying crisp, stylized Russian tooltips
 * so every held item clearly explains its category, purpose, and exact controls.
 */
public class DescribedItem extends Item {
    private final String category;
    private final ChatFormatting catColor;
    private final String summary;
    private final String usage;

    public DescribedItem(Properties properties, String category, ChatFormatting catColor, String summary, String usage) {
        super(properties);
        this.category = category;
        this.catColor = catColor;
        this.summary = summary;
        this.usage = usage;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        appendStandard(tooltip, category, catColor, summary, usage);
    }

    public static void appendStandard(List<Component> tooltip, String category, ChatFormatting catColor,
                                      String summary, @Nullable String usage) {
        tooltip.add(Component.literal("▪ [" + category + "]").withStyle(catColor));
        if (summary != null && !summary.isEmpty()) {
            tooltip.add(Component.literal(summary).withStyle(ChatFormatting.GRAY));
        }
        if (usage != null && !usage.isEmpty()) {
            tooltip.add(Component.literal("▸ " + usage).withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    public static class DescribedSword extends SwordItem {
        private final String category;
        private final ChatFormatting catColor;
        private final String summary;
        private final String usage;

        public DescribedSword(Tier tier, int dmg, float speed, Properties props,
                              String category, ChatFormatting catColor, String summary, String usage) {
            super(tier, dmg, speed, props);
            this.category = category;
            this.catColor = catColor;
            this.summary = summary;
            this.usage = usage;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            appendStandard(tooltip, category, catColor, summary, usage);
        }
    }

    public static class DescribedPickaxe extends PickaxeItem {
        private final String category;
        private final ChatFormatting catColor;
        private final String summary;
        private final String usage;

        public DescribedPickaxe(Tier tier, int dmg, float speed, Properties props,
                                String category, ChatFormatting catColor, String summary, String usage) {
            super(tier, dmg, speed, props);
            this.category = category;
            this.catColor = catColor;
            this.summary = summary;
            this.usage = usage;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            appendStandard(tooltip, category, catColor, summary, usage);
        }
    }

    public static class DescribedBlock extends BlockItem {
        private final String category;
        private final ChatFormatting catColor;
        private final String summary;
        private final String usage;

        public DescribedBlock(Block block, Properties props,
                              String category, ChatFormatting catColor, String summary, @Nullable String usage) {
            super(block, props);
            this.category = category;
            this.catColor = catColor;
            this.summary = summary;
            this.usage = usage;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            appendStandard(tooltip, category, catColor, summary, usage);
        }
    }
}
