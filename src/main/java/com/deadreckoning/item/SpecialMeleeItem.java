package com.deadreckoning.item;

import com.deadreckoning.entity.RailTickEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Specialized industrial melee weapons with unique on-hit effects (v2.5 arsenal expansion):
 * <ul>
 *   <li>{@link EffectKind#ANTI_TICK} — Crowbar: bonus armor-piercing damage against Rail Ticks & Brood!</li>
 *   <li>{@link EffectKind#SHOCK} — Shock Baton: electric slow + spark stun.</li>
 *   <li>{@link EffectKind#THERMAL} — Thermal Axe: heavy ignite & molten burst.</li>
 *   <li>{@link EffectKind#CRYO} — Cryo Blade (Tier II): freezes & slows target.</li>
 *   <li>{@link EffectKind#QUAKE} — Abyss Hammer (Tier II): 3.2m AoE shockwave knockback!</li>
 * </ul>
 */
public class SpecialMeleeItem extends SwordItem {
    public enum EffectKind {
        ANTI_TICK, SHOCK, THERMAL, CRYO, QUAKE
    }

    private final EffectKind kind;
    private final String category;
    private final ChatFormatting accent;
    private final String summary;
    private final String usage;

    public SpecialMeleeItem(Tier tier, int attackDamageMod, float attackSpeedMod, Properties props,
                            EffectKind kind, String category, ChatFormatting accent, String summary, String usage) {
        super(tier, attackDamageMod, attackSpeedMod, props);
        this.kind = kind;
        this.category = category;
        this.accent = accent;
        this.summary = summary;
        this.usage = usage;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean ok = super.hurtEnemy(stack, target, attacker);
        if (!ok || !(attacker.level() instanceof ServerLevel sl)) return ok;

        double tx = target.getX();
        double ty = target.getY() + target.getBbHeight() * 0.55D;
        double tz = target.getZ();

        switch (kind) {
            case ANTI_TICK -> {
                if (target instanceof RailTickEntity) {
                    target.hurt(sl.damageSources().mobAttack(attacker), 6.0F);
                    sl.sendParticles(ParticleTypes.CRIT, tx, ty, tz, 8, 0.25, 0.25, 0.25, 0.08);
                }
                sl.playSound(null, target.blockPosition(), SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.25F, 1.8F);
            }
            case SHOCK -> {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 55, 1));
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 45, 0));
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, tx, ty, tz, 12, 0.3, 0.3, 0.3, 0.10);
                sl.playSound(null, target.blockPosition(), SoundEvents.BEE_STING, SoundSource.PLAYERS, 0.35F, 1.9F);
            }
            case THERMAL -> {
                target.setSecondsOnFire(4);
                sl.sendParticles(ParticleTypes.FLAME, tx, ty, tz, 10, 0.35, 0.3, 0.35, 0.06);
                sl.playSound(null, target.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.35F, 1.35F);
            }
            case CRYO -> {
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
                target.setTicksFrozen(Math.min(240, target.getTicksFrozen() + 100));
                sl.sendParticles(ParticleTypes.SNOWFLAKE, tx, ty, tz, 14, 0.35, 0.4, 0.35, 0.05);
                sl.playSound(null, target.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 0.45F, 1.4F);
            }
            case QUAKE -> {
                AABB area = target.getBoundingBox().inflate(3.2D, 1.5D, 3.2D);
                for (Monster m : sl.getEntitiesOfClass(Monster.class, area, e -> e.isAlive() && e != target && e != attacker)) {
                    m.hurt(sl.damageSources().mobAttack(attacker), 5.5F);
                    Vec3 push = m.position().subtract(target.position()).normalize().scale(0.55D);
                    m.push(push.x, 0.28D, push.z);
                }
                Vec3 mainPush = target.position().subtract(attacker.position()).normalize().scale(0.75D);
                target.push(mainPush.x, 0.36D, mainPush.z);
                sl.sendParticles(ParticleTypes.EXPLOSION, tx, ty, tz, 1, 0, 0, 0, 0);
                sl.sendParticles(ParticleTypes.PORTAL, tx, ty, tz, 16, 0.8, 0.3, 0.8, 0.1);
                sl.playSound(null, target.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.50F, 0.62F);
            }
        }
        return ok;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        DescribedItem.appendStandard(tooltip, category, accent, summary, usage);
    }
}
