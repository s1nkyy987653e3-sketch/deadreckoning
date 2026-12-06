package com.deadreckoning.item;

import com.deadreckoning.role.IPlayerRoleData;
import com.deadreckoning.role.PlayerRole;
import com.deadreckoning.role.PlayerRoleCapability;
import com.deadreckoning.tether.TetherManager;
import com.deadreckoning.train.TrainBuilder;
import com.deadreckoning.world.GameStateSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Rare high-tier revival device («Реаниматор «Импульс»») that pulls a fallen teammate
 * out of downed spectator state directly beside the rescuer with full vitals & brief protection.
 */
public class ReviveBeaconItem extends Item {
    public ReviveBeaconItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        if (!(player instanceof ServerPlayer rescuer) || !(level instanceof ServerLevel sl)) {
            return InteractionResultHolder.pass(stack);
        }

        // Find any downed teammate on the server
        ServerPlayer target = null;
        for (ServerPlayer cand : sl.getServer().getPlayerList().getPlayers()) {
            if (cand == rescuer) {
                continue;
            }
            IPlayerRoleData d = PlayerRoleCapability.get(cand).orElse(null);
            if (d != null && d.isDowned()) {
                target = cand;
                break;
            }
        }

        if (target == null) {
            rescuer.displayClientMessage(Component.literal("Нет павших напарников для реанимации")
                    .withStyle(ChatFormatting.YELLOW), true);
            return InteractionResultHolder.fail(stack);
        }

        // Determine safe revival spot right next to the rescuer (or inside train cab/workshop)
        double rx = rescuer.getX();
        double ry = rescuer.getY() + 0.1D;
        double rz = rescuer.getZ();

        target.setGameMode(GameType.SURVIVAL);
        target.teleportTo(sl, rx, ry, rz, rescuer.getYRot(), 0.0F);
        target.setHealth(target.getMaxHealth());
        target.getFoodData().setFoodLevel(18);
        target.resetFallDistance();
        target.removeAllEffects();
        target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 4, false, false, true));
        target.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 240, 1, false, false, true));

        IPlayerRoleData td = PlayerRoleCapability.get(target).orElse(null);
        if (td != null) {
            td.setDowned(false);
            td.setOxygen(100.0F);
            td.setExposureTickCounter(0);
            td.setSuffocationTickCounter(0);
            GameStateSavedData gs = GameStateSavedData.get(sl);
            if (td.getRole() == PlayerRole.DIVER && gs.isTrainBuilt() && gs.getTrainOrigin() != null) {
                BlockPos anchor = gs.getTrainOrigin().offset(TrainBuilder.OFFSET_TETHER);
                if (sl.isLoaded(anchor)) {
                    TetherManager.attachDiver(target, td, sl, anchor);
                }
            }
            PlayerRoleCapability.sync(target);
        }

        if (!rescuer.getAbilities().instabuild) {
            stack.shrink(1);
        }
        rescuer.getCooldowns().addCooldown(this, 60);

        sl.playSound(null, rescuer.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.35F);
        sl.playSound(null, rescuer.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9F, 1.0F);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, rx, ry + 1.0D, rz, 36, 0.7D, 0.9D, 0.7D, 0.08D);
        sl.sendParticles(ParticleTypes.END_ROD, rx, ry + 1.0D, rz, 18, 0.45D, 0.8D, 0.45D, 0.04D);

        // Broadcast concise single-line notification + sync teammate status
        Component note = Component.literal("✚ " + target.getScoreboardName() + " реанимирован (" + rescuer.getScoreboardName() + ")")
                .withStyle(ChatFormatting.GREEN);
        for (ServerPlayer sp : sl.players()) {
            sp.displayClientMessage(note, true);
            PlayerRoleCapability.sync(sp);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.literal("ПКМ — возродить павшего напарника рядом с собой").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("Редкий одноразовый прибор (крафт из Ядер Бездны)").withStyle(ChatFormatting.DARK_GRAY));
    }
}
