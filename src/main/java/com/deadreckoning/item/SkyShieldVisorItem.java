package com.deadreckoning.item;

import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Portable sky-radiation field screen («Полевой экран «Купол»») granting the Dispatcher
 * temporary immunity to open-sky exposure so they can safely step outside the locomotive.
 */
public class SkyShieldVisorItem extends Item {
    public static final int SHIELD_DURATION_TICKS = 45 * 20; // 45 seconds per charge

    public SkyShieldVisorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.pass(stack);
        }

        IPlayerRoleData data = PlayerRoleCapability.get(sp).orElse(null);
        if (data == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (data.getRole() == PlayerRole.DIVER && !sp.isCreative()) {
            sp.displayClientMessage(Component.literal("Скафандр Ныряльщика уже защищает от неба")
                    .withStyle(ChatFormatting.AQUA), true);
            return InteractionResultHolder.pass(stack);
        }
        if (sp.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        data.setSkyShieldTicks(SHIELD_DURATION_TICKS);
        data.setExposureTickCounter(0);
        PlayerRoleCapability.sync(sp);

        if (!sp.getAbilities().instabuild) {
            stack.hurtAndBreak(1, sp, p -> p.broadcastBreakEvent(hand));
        }
        sp.getCooldowns().addCooldown(this, 40);

        ServerLevel sl = sp.serverLevel();
        sl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.45F);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, sp.getX(), sp.getY() + 1.1D, sp.getZ(),
                20, 0.5D, 0.7D, 0.5D, 0.05D);
        sp.displayClientMessage(Component.literal("🛡 Экран «Купол» активен (45с защиты от неба)")
                .withStyle(ChatFormatting.AQUA), true);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int left = stack.getMaxDamage() - stack.getDamageValue();
        DescribedItem.appendStandard(tooltip, "ЗАЩИТА", ChatFormatting.AQUA,
                "Полевой экран Диспетчера от радиации открытого неба (зарядов: " + left + "/" + stack.getMaxDamage() + ").",
                "ПКМ — активировать купол защиты на 45 секунд");
    }
}
