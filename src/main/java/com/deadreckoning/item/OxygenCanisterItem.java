package com.deadreckoning.item;

import com.deadreckoning.role.IPlayerRoleData;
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
 * Pressurized spare oxygen cylinder («Баллон O₂») restoring +55% suit oxygen on Right-Click.
 */
public class OxygenCanisterItem extends Item {
    public OxygenCanisterItem(Properties properties) {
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
        if (data.getOxygen() >= 99.0F) {
            sp.displayClientMessage(Component.literal("Кислородный бак полон").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.pass(stack);
        }
        data.addOxygen(55.0F);
        PlayerRoleCapability.sync(sp);
        if (!sp.getAbilities().instabuild) {
            stack.shrink(1);
        }
        ServerLevel sl = sp.serverLevel();
        sl.playSound(null, sp.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.55F, 1.55F);
        sl.sendParticles(ParticleTypes.CLOUD, sp.getX(), sp.getY() + 1.2D, sp.getZ(), 8, 0.25D, 0.25D, 0.25D, 0.02D);
        sp.displayClientMessage(Component.literal(
                "◈ Баллон O₂: " + Math.round(data.getOxygen()) + "%"
        ).withStyle(ChatFormatting.AQUA), true);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.appendStandard(tooltip, "КИСЛОРОД", ChatFormatting.AQUA,
                "Запасной баллон высокого давления для скафандра Ныряльщика.",
                "ПКМ — мгновенно восполнить +55% кислорода");
    }
}
