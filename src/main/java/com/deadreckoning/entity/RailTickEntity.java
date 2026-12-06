package com.deadreckoning.entity;

import com.deadreckoning.registry.ModItems;
import com.deadreckoning.world.GameStateSavedData;
import com.deadreckoning.world.MobScalingHelper;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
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
import net.minecraft.world.phys.Vec3;

/**
 * Third custom Abyssal Canyon mob («Клещ-путеец»):
 * armored 6-legged mechanical saboteur that skitters along the viaduct, latches onto
 * train DR-1047's undercarriage, slows the locomotive, siphons fuel, and damages systems!
 * Players can either kill it with weapons or blast it off using the cab SAND switch / Emergency Brake.
 */
public class RailTickEntity extends Monster {
    private static final EntityDataAccessor<Boolean> DATA_LATCHED =
            SynchedEntityData.defineId(RailTickEntity.class, EntityDataSerializers.BOOLEAN);

    private double latchOffsetX = 0.0D;
    private double latchSideZ = -2.25D;
    private int latchCooldownTicks = 0;

    public RailTickEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 10;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 15.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.32D)
                .add(Attributes.ATTACK_DAMAGE, 3.5D)
                .add(Attributes.ARMOR, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 30.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_LATCHED, false);
    }

    public boolean isLatchedToTrain() {
        return this.entityData.get(DATA_LATCHED);
    }

    public void setLatchedToTrain(boolean latched) {
        this.entityData.set(DATA_LATCHED, latched);
    }

    /**
     * Blasts this Rail Tick off the train hull (triggered by cab SAND jet or Emergency Brake).
     */
    public void shakeOff(ServerLevel level) {
        if (!isLatchedToTrain()) return;
        setLatchedToTrain(false);
        latchCooldownTicks = 120; // 6s stun before it can re-latch
        double pushZ = latchSideZ < 0 ? -0.65D : 0.65D;
        this.setDeltaMovement(new Vec3(-0.45D, 0.42D, pushZ));
        this.hurtMarked = true;
        this.hurt(level.damageSources().generic(), 4.5F);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.3D, getZ(), 8, 0.3, 0.2, 0.3, 0.04);
        level.playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_HURT, getSoundSource(), 0.75F, 1.55F);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.25D, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.85D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide) {
            if (this.isLatchedToTrain() && this.random.nextInt(3) == 0) {
                this.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                        this.getX(), this.getY() + 0.3D, this.getZ(),
                        (this.random.nextDouble() - 0.5) * 0.1, 0.08, (this.random.nextDouble() - 0.5) * 0.1);
            }
            return;
        }

        if (!(this.level() instanceof ServerLevel sl)) return;
        if (latchCooldownTicks > 0) latchCooldownTicks--;

        GameStateSavedData gs = GameStateSavedData.get(sl);
        if (!gs.isTrainBuilt() || gs.getTrainOrigin() == null) {
            if (isLatchedToTrain()) setLatchedToTrain(false);
            return;
        }

        double trainX = gs.getExactTrainX();
        double trainY = gs.getTrainOrigin().getY();
        double trainZ = gs.getTrainOrigin().getZ();

        if (isLatchedToTrain()) {
            // Cling smoothly to the side skirt of the locomotive/carriage!
            double tx = trainX + latchOffsetX;
            double ty = trainY + 0.35D;
            double tz = trainZ + latchSideZ;
            this.setPos(tx, ty, tz);
            this.setDeltaMovement(Vec3.ZERO);
            this.fallDistance = 0.0F;
            this.setYRot(latchSideZ < 0 ? 0.0F : 180.0F);

            if (this.tickCount % 30 == 0) {
                sl.playSound(null, blockPosition(), SoundEvents.GRINDSTONE_USE, getSoundSource(), 0.45F, 1.75F);
            }
            return;
        }

        // If near the viaduct & within 20m of train, home in & latch onto hull!
        double relX = this.getX() - trainX;
        double relZ = this.getZ() - trainZ;
        if (latchCooldownTicks == 0 && Math.abs(this.getY() - trainY) < 4.0D) {
            if (relX >= -15.5D && relX <= 10.5D && Math.abs(relZ) <= 3.4D) {
                latchOffsetX = Math.max(-13.5D, Math.min(8.5D, relX));
                latchSideZ = relZ < 0 ? -2.28D : 2.28D;
                setLatchedToTrain(true);
                sl.playSound(null, blockPosition(), SoundEvents.CHAIN_PLACE, getSoundSource(), 0.9F, 1.4F);
            } else if (this.getTarget() == null && Math.abs(relX) < 26.0D && Math.abs(relZ) < 12.0D && this.tickCount % 10 == 0) {
                this.getNavigation().moveTo(trainX - 2.0D, trainY, trainZ + (relZ < 0 ? -2.5D : 2.5D), 1.2D);
            }
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        int tier = MobScalingHelper.getTier(this);
        this.spawnAtLocation(new ItemStack(ModItems.ABYSS_SCRAP.get(), 2 + this.random.nextInt(2 + looting + (tier / 2))));
        if (this.random.nextFloat() < 0.75F) {
            this.spawnAtLocation(new ItemStack(ModItems.COAL_BRIQUETTE.get(), 1 + this.random.nextInt(2)));
        }
        if (this.random.nextFloat() < 0.18F + tier * 0.05F) {
            this.spawnAtLocation(new ItemStack(ModItems.ABYSS_CORE.get(), 1));
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.CHAIN_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ITEM_BREAK;
    }

    @Override
    public boolean fireImmune() {
        return true;
    }
}
