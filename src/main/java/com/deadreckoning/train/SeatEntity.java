package com.deadreckoning.train;

import com.deadreckoning.registry.ModBlocks;
import com.deadreckoning.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Lightweight invisible mount used by {@link CabSeatBlock} so the Dispatcher can sit
 * centered directly behind the Throttle/Brake console and analog gauge cluster.
 * Overrides {@link #lerpTo} to snap seat and passengers without 3-tick interpolation lag,
 * eliminating camera rubber-banding when the locomotive steps along the viaduct.
 */
public class SeatEntity extends Entity {
    private int emptyTicks = 0;

    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SeatEntity(Level level, BlockPos seatPos) {
        this(ModEntities.SEAT.get(), level);
        this.setPos(seatPos.getX() + 0.5D, seatPos.getY() + 0.34D, seatPos.getZ() + 0.5D);
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    /**
     * Immediately snaps the seat and any riding passengers so previous/current frame
     * interpolation positions match the shifted block grid with zero jitter.
     */
    public void snapSeatAndPassengers(double x, double y, double z) {
        this.setPos(x, y, z);
        this.xo = x;
        this.yo = y;
        this.zo = z;
        this.xOld = x;
        this.yOld = y;
        this.zOld = z;
        for (Entity passenger : this.getPassengers()) {
            this.positionRider(passenger);
            passenger.xo = passenger.getX();
            passenger.yo = passenger.getY();
            passenger.zo = passenger.getZ();
            passenger.xOld = passenger.getX();
            passenger.yOld = passenger.getY();
            passenger.zOld = passenger.getZ();
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int lerpSteps, boolean teleport) {
        this.snapSeatAndPassengers(x, y, z);
        this.setRot(yRot, xRot);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            if (TrainBuilder.isMovingTrain()) {
                return;
            }
            BlockPos pos = this.blockPosition();
            boolean validSeat = this.level().getBlockState(pos).is(ModBlocks.CAB_SEAT.get());
            if (!validSeat) {
                this.ejectPassengers();
                this.discard();
                return;
            }
            if (this.getPassengers().isEmpty()) {
                emptyTicks++;
                if (emptyTicks > 2) {
                    this.discard();
                }
            } else {
                emptyTicks = 0;
            }
        }
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.14D;
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        BlockPos pos = this.blockPosition();
        BlockPos back = pos.west();
        if (!this.level().getBlockState(back).blocksMotion()) {
            return new Vec3(back.getX() + 0.5D, back.getY() + 0.1D, back.getZ() + 0.5D);
        }
        return new Vec3(pos.getX() + 0.5D, pos.getY() + 0.55D, pos.getZ() + 0.5D);
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty();
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean shouldRender(double x, double y, double z) {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
