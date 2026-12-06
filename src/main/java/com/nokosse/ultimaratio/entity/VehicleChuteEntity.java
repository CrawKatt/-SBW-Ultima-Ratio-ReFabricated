package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.init.ModSounds;
import com.nokosse.ultimaratio.init.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Heavy-drop canopies over a vehicle para-dropped from the A400M: no body of its own, it follows the vehicle and holds
 * its fall to SBW-parachute speed until it touches down, then collapses.
 */
public class VehicleChuteEntity extends Entity {
    /** Extraction: the vehicle drops clear of the ramp before the canopies open. */
    public static final int CANOPY_OPENS = 15;
    private static final double DESCENT = -0.2, DRAG = 0.92;
    private static final int MAX_LIFE = 20 * 60 * 5;
    private static final EntityDataAccessor<Integer> VEHICLE =
            SynchedEntityData.defineId(VehicleChuteEntity.class, EntityDataSerializers.INT);
    /** Touched down: canopies collapsed (not drawn), the vehicle held on the ground for SETTLE ticks. */
    private static final EntityDataAccessor<Boolean> LANDED =
            SynchedEntityData.defineId(VehicleChuteEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int SETTLE = 20;
    private int landedTicks;

    private @Nullable UUID vehicleUuid;
    /** The parachute item spent on the drop: left on the ground by the vehicle when it lands. */
    private ItemStack parachute = ItemStack.EMPTY;

    public VehicleChuteEntity(EntityType<? extends VehicleChuteEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public VehicleChuteEntity(Level level, Entity vehicle, ItemStack parachute) {
        this(ModEntities.VEHICLE_CHUTE.get(), level);
        this.parachute = parachute;
        this.vehicleUuid = vehicle.getUUID();
        this.entityData.set(VEHICLE, vehicle.getId());
        this.setPos(vehicle.getX(), vehicle.getY() + vehicle.getBbHeight(), vehicle.getZ());
    }

    /** Client and server: the vehicle under the canopies, if loaded. */
    public @Nullable Entity vehicle() {
        if (!this.level().isClientSide && this.vehicleUuid != null) {
            return ((ServerLevel) this.level()).getEntity(this.vehicleUuid);
        }
        return this.level().getEntity(this.entityData.get(VEHICLE));
    }

    @Override
    public void tick() {
        super.tick();
        boolean server = !this.level().isClientSide;
        Entity v = this.vehicle();
        if (v == null || !v.isAlive()) {
            if (server && (this.tickCount > 40 || v != null)) {
                this.land();
            }
            return;
        }
        if (server) {
            this.entityData.set(VEHICLE, v.getId()); // a save reload gives the vehicle a new id
            this.setPos(v.getX(), v.getY() + v.getBbHeight(), v.getZ());
            if (this.tickCount == CANOPY_OPENS) {
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PARACHUTE_OPEN.get(), SoundSource.NEUTRAL, 3F, 0.7F);
            }
        }
        // both sides: the client runs SBW's vehicle physics too, and without the canopy there it fell and bounced
        // while the server pulled it back
        if (this.tickCount >= CANOPY_OPENS) {
            Vec3 m = v.getDeltaMovement();
            // under canopy it only goes down, never faster than DESCENT: nothing can bounce it back up
            v.setDeltaMovement(m.x * DRAG, Mth.clamp(m.y, DESCENT, 0), m.z * DRAG);
            v.fallDistance = 0;
            if (v instanceof VehicleEntity ve) {
                ve.setCollisionCoolDown(4); // SBW skips its ground bounce (y speed x -0.8) and strike damage meanwhile
            }
        }
        if (this.isLanded()) {
            // settling: no rebound, the vehicle stays on the ground
            Vec3 m = v.getDeltaMovement();
            v.setDeltaMovement(m.x * 0.5, Math.min(m.y, 0), m.z * 0.5);
            if (server && ++this.landedTicks > SETTLE) {
                this.land();
            }
        } else if (server && this.tickCount > CANOPY_OPENS && (v.onGround() || v.isInWater() || v.isInLava())) {
            this.entityData.set(LANDED, true);
            v.setDeltaMovement(v.getDeltaMovement().multiply(0.5, 0, 0.5));
        } else if (server && this.tickCount > MAX_LIFE) {
            this.land();
        }
    }

    public boolean isLanded() {
        return this.entityData.get(LANDED);
    }

    /** Canopies collapse: the parachute item drops beside the vehicle (or where it was last seen). */
    private void land() {
        if (!this.parachute.isEmpty()) {
            Containers.dropItemStack(this.level(), this.getX() + 1.5, this.getY(), this.getZ(), this.parachute);
            this.parachute = ItemStack.EMPTY;
        }
        this.discard();
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(VEHICLE, -1);
        this.entityData.define(LANDED, false);
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        this.vehicleUuid = tag.hasUUID("Vehicle") ? tag.getUUID("Vehicle") : null;
        this.parachute = ItemStack.of(tag.getCompound("Parachute"));
        this.tickCount = CANOPY_OPENS;
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        if (this.vehicleUuid != null) {
            tag.putUUID("Vehicle", this.vehicleUuid);
        }
        tag.put("Parachute", this.parachute.save(new CompoundTag()));
    }

    @Override
    public @NotNull Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
