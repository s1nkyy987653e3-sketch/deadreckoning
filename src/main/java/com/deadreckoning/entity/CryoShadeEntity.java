package com.deadreckoning.entity;

import com.deadreckoning.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Swift freezing phantom exclusive to {@code CRYO_ARCHIVE} dungeons («Крио-Тень»).
 * Inflicts chilling slowness & frostbite particles, occasionally blinking closer to its prey.
 */
public class CryoShadeEntity extends Monster {
    private int blinkCooldown = 80;

    public CryoShadeEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 18;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 48.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.29D)
                .add(Attributes.ATTACK_DAMAGE, 7.0D)
                .add(Attributes.ARMOR, 3.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.30D, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.90D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && this.tickCount % 3 == 0) {
            this.level().addParticle(ParticleTypes.SNOWFLAKE,
                    this.getX() + (random.nextDouble() - 0.5D) * 0.7D,
                    this.getY() + 0.5D + random.nextDouble() * 1.4D,
                    this.getZ() + (random.nextDouble() - 0.5D) * 0.7D,
                    0.0D, 0.01D, 0.0D);
        } else if (this.level() instanceof ServerLevel sl) {
            if (blinkCooldown > 0) blinkCooldown--;
            LivingEntity tgt = this.getTarget();
            if (tgt != null && tgt.isAlive() && blinkCooldown <= 0) {
                double distSq = this.distanceToSqr(tgt);
                if (distSq > 36.0D && distSq < 256.0D && this.hasLineOfSight(tgt)) {
                    double nx = tgt.getX() + (random.nextDouble() - 0.5D) * 3.5D;
                    double nz = tgt.getZ() + (random.nextDouble() - 0.5D) * 3.5D;
                    double ny = tgt.getY();
                    sl.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 1.0D, getZ(), 18, 0.35, 0.6, 0.35, 0.05);
                    if (this.randomTeleport(nx, ny, nz, false)) {
                        this.playSound(SoundEvents.GLASS_BREAK, 0.55F, 1.75F);
                        sl.sendParticles(ParticleTypes.SNOWFLAKE, getX(), getY() + 1.0D, getZ(), 18, 0.35, 0.6, 0.35, 0.05);
                    }
                    blinkCooldown = 110;
                }
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 75, 1));
            living.setTicksFrozen(Math.min(200, living.getTicksFrozen() + 70));
            this.playSound(SoundEvents.PLAYER_HURT_FREEZE, 0.7F, 1.25F);
        }
        return hit;
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        if (random.nextFloat() < 0.75F || this.hasCustomName()) {
            this.spawnAtLocation(new ItemStack(ModItems.ABYSS_ALLOY.get(), 1 + (this.hasCustomName() ? 1 : 0)));
        }
        if (random.nextFloat() < 0.55F) {
            this.spawnAtLocation(new ItemStack(ModItems.OXYGEN_CANISTER.get(), 1));
        }
        if (this.hasCustomName() || random.nextFloat() < 0.30F) {
            this.spawnAtLocation(new ItemStack(ModItems.ABYSS_CORE.get(), 1));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.STRAY_AMBIENT; }
    @Override
    protected SoundEvent getHurtSound(DamageSource src) { return SoundEvents.STRAY_HURT; }
    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.STRAY_DEATH; }
}
