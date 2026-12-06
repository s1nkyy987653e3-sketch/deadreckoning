package com.deadreckoning.entity;

import com.deadreckoning.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Custom Abyssal Canyon ranged automaton («Путевой надзиратель»):
 * tall iron-robed sentinel matching the canyon's red-eyed watchtowers. Fires molten crimson slag bolts.
 */
public class RailWraithEntity extends Monster implements RangedAttackMob {
    public RailWraithEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 32.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.ARMOR, 2.0D)
                .add(Attributes.FOLLOW_RANGE, 34.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new RangedAttackGoal(this, 1.05D, 42, 22.0F));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.72D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 14.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float distanceFactor) {
        SlagBoltEntity bolt = new SlagBoltEntity(this.level(), this);
        bolt.setPos(this.getX(), this.getEyeY() - 0.15D, this.getZ());
        double dx = target.getX() - this.getX();
        double dy = (target.getY() + target.getBbHeight() * 0.45D) - bolt.getY();
        double dz = target.getZ() - this.getZ();
        bolt.shoot(dx, dy, dz, 1.15F, 3.0F);
        this.playSound(SoundEvents.FIRECHARGE_USE, 0.65F, 0.75F);
        this.level().addFreshEntity(bolt);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide && this.random.nextInt(4) == 0) {
            this.level().addParticle(
                    ParticleTypes.ASH,
                    this.getRandomX(0.5D),
                    this.getY() + 0.3D + this.random.nextDouble() * 1.6D,
                    this.getRandomZ(0.5D),
                    0.0D, 0.015D, 0.0D
            );
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        this.spawnAtLocation(new ItemStack(ModItems.ABYSS_SCRAP.get(), 2 + this.random.nextInt(2 + looting)));
        if (this.random.nextFloat() < 0.55F + looting * 0.10F) {
            this.spawnAtLocation(new ItemStack(ModItems.ABYSS_CORE.get(), 1));
        }
        if (this.random.nextFloat() < 0.32F) {
            this.spawnAtLocation(new ItemStack(ModItems.REFINED_FUEL_CELL.get(), 1));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BEACON_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ANVIL_PLACE;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BEACON_DEACTIVATE;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }
}
