package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.google.common.collect.ImmutableList;
import com.nokosse.ultimaratio.mixin.EntityPassengersAccessor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector4d;

import java.util.ArrayList;
import java.util.List;

/**
 * A vehicle that carries other vehicles (A400M hold, Kerax flatbed): the carried ones are passengers kept out of SBW's
 * seat list and listed first in getPassengers(). Loading, limits and menu rows: see VehicleHold.
 */
public abstract class HoldVehicleEntity extends VehicleEntity {
    /** What the hold carries, for the menu: {List: [{Name, Id, Front, Length}]} (see VehicleHold). */
    private static final EntityDataAccessor<CompoundTag> HOLD_SUMMARY =
            SynchedEntityData.defineId(HoldVehicleEntity.class, EntityDataSerializers.COMPOUND_TAG);

    public final VehicleHold hold = new VehicleHold(this);
    private final List<VehicleEntity> carried = new ArrayList<>();

    protected HoldVehicleEntity(EntityType<? extends HoldVehicleEntity> type, Level level) {
        super(type, level);
    }

    /** Size limits and geometry of this carrier's hold. */
    public abstract VehicleHold.Spec holdSpec();

    /** Both sides: the hold can take or give vehicles (A400M: ramp fully open). */
    public boolean holdReady() {
        return true;
    }

    /** Both sides: carried vehicles can be dropped by parachute now (A400M only). */
    public boolean canParadrop() {
        return false;
    }

    /** Both sides: this carrier can drop vehicles by parachute in flight (A400M only). */
    public boolean paradrops() {
        return false;
    }

    /** Seats from 0 that a player leaving a carried vehicle never takes (pilots, driver). */
    public int reservedSeats() {
        return 1;
    }

    int parachuteSlot() {
        return -1;
    }

    ItemStack takeParachute() {
        return ItemStack.EMPTY;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(HOLD_SUMMARY, new CompoundTag());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        this.hold.save(compound);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.hold.load(compound);
    }

    public CompoundTag getHoldSummary() {
        return this.entityData.get(HOLD_SUMMARY);
    }

    void setHoldSummary(CompoundTag summary) {
        this.entityData.set(HOLD_SUMMARY, summary);
    }

    public List<VehicleEntity> carried() {
        return this.carried;
    }

    @Override
    protected void addPassenger(@NotNull Entity passenger) {
        if (passenger instanceof VehicleEntity v) {
            this.carried.add(v);
        } else {
            super.addPassenger(passenger);
        }
        this.passengersChanged(passenger);
    }

    @Override
    protected void removePassenger(@NotNull Entity passenger) {
        if (passenger instanceof VehicleEntity v) {
            this.carried.remove(v);
        } else {
            super.removePassenger(passenger);
        }
        this.passengersChanged(passenger);
    }

    /** SBW rebuilds the passenger list from its seats only: the carried vehicles are put back in front of them. */
    private void passengersChanged(Entity passenger) {
        ImmutableList.Builder<Entity> all = ImmutableList.<Entity>builder().addAll(this.carried);
        for (Entity e : this.getOrderedPassengers()) {
            if (e != null) {
                all.add(e);
            }
        }
        ((EntityPassengersAccessor) this).ultimaratio$setPassengers(all.build());
        if (passenger instanceof VehicleEntity && !this.level().isClientSide) {
            this.hold.sync();
        }
    }

    @Override
    protected boolean canAddPassenger(@NotNull Entity passenger) {
        return passenger instanceof VehicleEntity || this.getPassengers().size() - this.carried.size() < this.getMaxPassengers();
    }

    @Override
    public void positionRider(@NotNull Entity passenger, @NotNull MoveFunction callback) {
        if (!(passenger instanceof VehicleEntity v) || !this.carried.contains(v)) {
            super.positionRider(passenger, callback);
            return;
        }
        Vector4d at = this.transformPosition(this.getVehicleTransform(1F), 0, this.holdSpec().floorY(), this.hold.slotZ(v));
        callback.accept(v, at.x, at.y, at.z);
        v.setYRot(this.getYRot());
        v.setXRot(this.getXRot());
        v.setRoll(this.getRoll());
    }

    /** Distance from the rear end, where nearby vehicles are loaded from. */
    public float distanceFromRamp(Entity e) {
        Vector4d r = this.transformPosition(this.getVehicleTransform(1F), 0, 0.5, this.holdSpec().rampEndZ());
        return (float) e.position().distanceTo(new Vec3(r.x, r.y, r.z));
    }

    @Override
    public void baseTick() {
        super.baseTick();
        if (!this.level().isClientSide) {
            this.hold.tick();
        }
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (!this.level().isClientSide && reason == RemovalReason.KILLED) {
            this.hold.spill();
        }
        super.remove(reason);
    }
}
