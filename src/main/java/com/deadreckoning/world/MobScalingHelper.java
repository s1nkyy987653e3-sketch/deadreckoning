package com.deadreckoning.world;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;

/**
 * Fair, soft-capped progressive difficulty scaling based on how far east the expedition train has traveled.
 * Mobs become noticeably tougher and hit harder in deep sectors while always remaining killable.
 */
public final class MobScalingHelper {
    public static final int METERS_PER_TIER = 160;
    public static final int MAX_TIER = 7;

    private static final double[] HP_MULT  = {1.00D, 1.16D, 1.34D, 1.54D, 1.76D, 1.98D, 2.22D, 2.45D};
    private static final double[] DMG_MULT = {1.00D, 1.11D, 1.22D, 1.34D, 1.46D, 1.59D, 1.72D, 1.85D};
    private static final double[] SPD_MULT = {1.00D, 1.03D, 1.05D, 1.08D, 1.10D, 1.12D, 1.14D, 1.16D};
    private static final String[] ROMAN    = {"", "II", "III", "IV", "V", "VI", "VII", "MAX"};

    private static final String TAG_SCALED_TIER = "dr_scaled_tier";

    private MobScalingHelper() {
    }

    public static int computeTier(int distanceMeters) {
        return Mth.clamp(Math.max(0, distanceMeters) / METERS_PER_TIER, 0, MAX_TIER);
    }

    public static int getTier(Monster mob) {
        return Mth.clamp(mob.getPersistentData().getInt(TAG_SCALED_TIER), 0, MAX_TIER);
    }

    public static void applyScaling(ServerLevel level, Monster mob, int worldX) {
        if (mob.getPersistentData().contains(TAG_SCALED_TIER)) {
            return;
        }
        GameStateSavedData gs = GameStateSavedData.get(level);
        int dist = Math.max(gs.getDistanceTraveled(), Math.max(0, worldX - gs.getStartX()));
        int tier = computeTier(dist);
        float diffMult = gs.getDifficulty().getMobStatMult() * gs.getCustomMobStatMult();
        mob.getPersistentData().putInt(TAG_SCALED_TIER, tier);
        if (tier <= 0 && Math.abs(diffMult - 1.0F) < 0.01F) {
            return;
        }

        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            double scaled = Math.max(6.0D, Math.round(hp.getBaseValue() * HP_MULT[tier] * diffMult));
            hp.setBaseValue(scaled);
            mob.setHealth((float) scaled);
        }

        AttributeInstance dmg = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null) {
            dmg.setBaseValue(dmg.getBaseValue() * DMG_MULT[tier] * diffMult);
        }

        AttributeInstance spd = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spd != null && tier > 0) {
            spd.setBaseValue(spd.getBaseValue() * SPD_MULT[tier]);
        }

        AttributeInstance armor = mob.getAttribute(Attributes.ARMOR);
        if (armor != null && tier > 0) {
            armor.setBaseValue(Math.min(14.0D, armor.getBaseValue() + tier * 1.2D));
        }

        if (tier > 0) {
            ChatFormatting col = tier >= 5 ? ChatFormatting.DARK_RED
                    : (tier >= 3 ? ChatFormatting.RED : ChatFormatting.GOLD);
            mob.setCustomName(mob.getType().getDescription().copy()
                    .append(Component.literal(" [" + ROMAN[tier] + "]").withStyle(col)));
            mob.setCustomNameVisible(false);
        }
    }

    public static float getProjectileDamageMult(int tier) {
        return (float) DMG_MULT[Mth.clamp(tier, 0, MAX_TIER)];
    }

    public static String formatTierLabel(int tier) {
        int t = Mth.clamp(tier, 0, MAX_TIER);
        return t == 0 ? "I (База)" : ROMAN[t];
    }
}
