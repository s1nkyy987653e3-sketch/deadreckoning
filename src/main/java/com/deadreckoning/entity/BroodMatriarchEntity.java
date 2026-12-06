package com.deadreckoning.entity;

import com.deadreckoning.registry.ModEntities;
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
import net.minecraft.world.phys.AABB;

/**
 * Oversized toxic armored arachnid boss exclusive to {@code NEST_MINE} dungeons («Матка Выводка»).
 * Poisons targets in melee and periodically releases fresh {@link RailTickEntity} hatchlings!
 */
public class BroodMatriarchEntity extends Monster {
    private int spawnCooldown = 140;

    public BroodMatriarchEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 30;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 82.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 8.0D)
                .add(Attributes.ARMOR, 6.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.65D)
                .add(Attributes.FOLLOW_RANGE, 28.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.18D, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.80D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide && this.tickCount % 5 == 0) {
            this.level().addParticle(ParticleTypes.SPORE_BLOSSOM_AIR,
                    this.getX() + (random.nextDouble() - 0.5D) * 1.1D,
                    this.getY() + 0.9D,
                    this.getZ() + (random.nextDouble() - 0.5D) * 1.1D,
                    0.0D, 0.02D, 0.0D);
        } else if (this.level() instanceof ServerLevel sl) {
            if (spawnCooldown > 0) spawnCooldown--;
            LivingEntity tgt = this.getTarget();
            if (tgt != null && tgt.isAlive() && spawnCooldown <= 0 && this.distanceToSqr(tgt) < 324.0D) {
                AABB nearby = this.getBoundingBox().inflate(14.0D);
                int ticks = sl.getEntitiesOfClass(RailTickEntity.class, nearby).size();
                if (ticks < 4) {
                    RailTickEntity rt = ModEntities.RAIL_TICK.get().create(sl);
                    if (rt != null) {
                        rt.moveTo(this.getX() + (random.nextDouble() - 0.5D) * 1.6D,
                                this.getY() + 0.3D,
                                this.getZ() + (random.nextDouble() - 0.5D) * 1.6D,
                                this.getYRot(), 0.0F);
                        sl.addFreshEntity(rt);
                        sl.sendParticles(ParticleTypes.ITEM_SLIME, getX(), getY() + 0.8D, getZ(), 14, 0.5, 0.3, 0.5, 0.06);
                        this.playSound(SoundEvents.SPIDER_AMBIENT, 1.0F, 0.55F);
                    }
                }
                spawnCooldown = 200;
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.POISON, 90, 0));
        }
        return hit;
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(ModItems.ABYSS_ALLOY.get(), 2 + random.nextInt(2 + Math.min(2, looting))));
        this.spawnAtLocation(new ItemStack(ModItems.ABYSS_CORE.get(), 1 + (random.nextFloat() < 0.45F ? 1 : 0)));
        this.spawnAtLocation(new ItemStack(ModItems.ABYSS_SCRAP.get(), 4 + random.nextInt(4)));
    }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.SPIDER_AMBIENT; }
    @Override
    protected SoundEvent getHurtSound(DamageSource src) { return SoundEvents.SPIDER_HURT; }
    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
}
