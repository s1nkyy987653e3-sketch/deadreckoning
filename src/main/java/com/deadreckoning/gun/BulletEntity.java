package com.deadreckoning.gun;

import com.deadreckoning.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraftforge.network.NetworkHooks;

/**
 * Fast, glowing non-griefing firearm bullet / plasma bolt with 1.45× headshot multiplier.
 */
public class BulletEntity extends ThrowableProjectile {
    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(BulletEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PLASMA =
            SynchedEntityData.defineId(BulletEntity.class, EntityDataSerializers.BOOLEAN);

    private float damage = 6.0F;
    private boolean incendiary = false;
    private int lifeTicks = 0;

    public BulletEntity(EntityType<? extends BulletEntity> type, Level level) {
        super(type, level);
    }

    public BulletEntity(Level level, LivingEntity shooter, float damage, int colorRgb, boolean incendiary, boolean plasma) {
        super(ModEntities.BULLET.get(), shooter, level);
        this.damage = damage;
        this.incendiary = incendiary;
        this.entityData.set(DATA_COLOR, colorRgb);
        this.entityData.set(DATA_PLASMA, plasma);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_COLOR, 0xFFFFD866);
        this.entityData.define(DATA_PLASMA, false);
    }

    public int getTracerRgb() {
        return this.entityData.get(DATA_COLOR);
    }

    public boolean isPlasma() {
        return this.entityData.get(DATA_PLASMA);
    }

    @Override
    protected float getGravity() {
        return isPlasma() ? 0.001F : 0.004F;
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        if (this.level().isClientSide) {
            if (isPlasma()) {
                this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 0, 0, 0);
            } else if (lifeTicks % 2 == 0) {
                this.level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, 0, 0);
            }
        } else if (lifeTicks > 48) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level().isClientSide) return;
        Entity target = result.getEntity();
        Entity owner = this.getOwner();
        if (target == owner) return;

        if (target instanceof LivingEntity living) {
            // Reset brief i-frames so multi-pellet shotguns & fast SMGs register EVERY hit cleanly!
            living.invulnerableTime = 0;

            boolean headshot = this.getY() >= living.getY() + living.getBbHeight() * 0.72D;
            float finalDmg = headshot ? this.damage * 1.45F : this.damage;

            if (owner instanceof LivingEntity ownerLiving) {
                living.hurt(this.damageSources().mobProjectile(this, ownerLiving), finalDmg);
            } else {
                living.hurt(this.damageSources().generic(), finalDmg);
            }
            if (this.incendiary) {
                living.setSecondsOnFire(3);
            }
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(isPlasma() ? ParticleTypes.ELECTRIC_SPARK : (headshot ? ParticleTypes.CRIT : ParticleTypes.DAMAGE_INDICATOR),
                        getX(), getY(), getZ(), headshot ? 7 : 3, 0.15, 0.15, 0.15, 0.06);
                if (headshot) {
                    sl.playSound(null, living.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45F, 1.85F);
                }
            }
        }
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(isPlasma() ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMOKE,
                    getX(), getY(), getZ(), 4, 0.08, 0.08, 0.08, 0.03);
            sl.playSound(null, result.getBlockPos(), SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.35F, 1.55F);
        }
        this.discard();
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
