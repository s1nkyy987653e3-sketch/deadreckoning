package com.deadreckoning.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Tier 2 high-voltage industrial plasma blade («Дуговой резак»).
 * Forged from Dungeon Abyss Alloy & Abyss Core; delivers high damage, sparks, brief burn,
 * and bonus armor-piercing shock damage against heavy canyon & dungeon guardians!
 */
public class ArcCutterItem extends SwordItem {
    public ArcCutterItem(Tier tier, int attackDamageModifier, float attackSpeedModifier, Properties properties) {
        super(tier, attackDamageModifier, attackSpeedModifier, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean ok = super.hurtEnemy(stack, target, attacker);
        if (ok && attacker.level() instanceof ServerLevel sl) {
            target.setSecondsOnFire(3);
            sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    target.getX(), target.getY() + target.getBbHeight() * 0.55D, target.getZ(),
                    10, 0.30D, 0.30D, 0.30D, 0.08D);
            sl.playSound(null, target.blockPosition(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 0.35F, 1.85F);
        }
        return ok;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.appendStandard(tooltip, "ОРУЖИЕ · ТИР II", ChatFormatting.LIGHT_PURPLE,
                "Плазменный дуговой резак из сплава Бездны. Поджигает цель и бьёт искровым разрядом.",
                "ЛКМ — мощный удар в ближнем бою (эффективен в данжах)");
    }
}
