package com.deadreckoning.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Automated & manual combat med-injector («Стим-инъектор»).
 * Automatically triggers when taking damage from hostile mobs (see {@link ExpeditionLifeHandler}),
 * or can be injected manually with Right-Click anytime while injured.
 */
public class MedInjectorItem extends Item {
    public static final int COOLDOWN_TICKS = 80; // 4 seconds between injections
    public static final float INSTANT_HEAL_AMOUNT = 6.0F; // 3 full hearts + short regen

    public MedInjectorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getHealth() >= player.getMaxHealth()) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.literal("Здоровье полное").withStyle(ChatFormatting.GRAY), true);
            }
            return InteractionResultHolder.pass(stack);
        }
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            applyInjection(sp, stack, false);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    public static void applyInjection(ServerPlayer player, ItemStack stack, boolean automatic) {
        player.heal(INSTANT_HEAL_AMOUNT);
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, false, false, true));
        player.getCooldowns().addCooldown(stack.getItem(), COOLDOWN_TICKS);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.45F, 1.85F);
        player.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.55F, 1.4F);
        level.sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.2D, player.getZ(),
                4, 0.35D, 0.35D, 0.35D, 0.02D);
        player.displayClientMessage(Component.literal(
                automatic ? "✚ Стим-инъектор сработал (+HP)" : "✚ Инъекция введена (+HP)"
        ).withStyle(ChatFormatting.GREEN), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.appendStandard(tooltip, "МЕДИЦИНА", ChatFormatting.GREEN,
                "Авто-лечение при ударе моба, пока лежит в инвентаре (+3 ❤ и регенерация).",
                "ПКМ — ввести вручную при ранении (перезарядка 4 сек.)");
    }
}
