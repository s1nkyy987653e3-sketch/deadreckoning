package com.deadreckoning.entity;

import com.deadreckoning.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.network.NetworkHooks;

/**
 * Molten crimson slag bolt fired by {@link RailWraithEntity}.
 * Non-griefing (never destroys viaduct blocks or catches the armored train on fire).
 */
public class SlagBoltEntity extends ThrowableProjectile {
    private int lifeTicks = 0;

    public SlagBoltEntity(EntityType<? extends SlagBoltEntity> type, Level level) {
        super(type, level);
    }

    public SlagBoltEntity(Level level, LivingEntity shooter) {
        super(ModEntities.SLAG_BOLT.get(), shooter, level);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected float getGravity() {
        return 0.008F;
    }

    @Override
    public void tick() {
        super.tick();
        lifeTicks++;
        if (this.level().isClientSide) {
            this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 0, 0.01, 0);
        } else if (lifeTicks > 90) {
            this.discard();
        }
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide) {
            Entity target = result.getEntity();
            Entity owner = this.getOwner();
            if (target != owner && target instanceof LivingEntity living) {
                float boltDmg = 5.2F;
                if (owner instanceof net.minecraft.world.entity.monster.Monster monster) {
                    boltDmg *= com.deadreckoning.world.MobScalingHelper.getProjectileDamageMult(
                            com.deadreckoning.world.MobScalingHelper.getTier(monster));
                }
                if (owner instanceof LivingEntity ownerLiving) {
                    living.hurt(this.damageSources().mobProjectile(this, ownerLiving), boltDmg);
                } else {
                    living.hurt(this.damageSources().magic(), boltDmg);
                }
                living.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 65, 0, false, false, true));
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false, true));
            }
            this.level().playSound(null, this.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.5F, 1.3F);
            this.discard();
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide) {
            this.discard();
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
