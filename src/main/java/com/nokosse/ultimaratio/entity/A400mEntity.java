package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.client.animation.AnimationPlayType;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationContext;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationInstance;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.init.ModItems;
import com.nokosse.ultimaratio.inventory.A400mMenu;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector4d;
import com.google.common.collect.ImmutableList;
import com.nokosse.ultimaratio.mixin.EntityPassengersAccessor;
import net.minecraft.world.entity.Entity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Airbus A400M Atlas: SBW aircraft flight model (like the AC-130H), unarmed; our gear clips and a cargo ramp. */
public class A400mEntity extends VehicleEntity {
    private static final String GEAR_UP_ANIM = "animation.a400m.gear-up";
    private static final String GEAR_DOWN_ANIM = "animation.a400m.gear-down";
    private static final String RAMP_OPEN_ANIM = "open_door";
    private static final String RAMP_CLOSE_ANIM = "close_door";
    /** Pilot and co-pilot work the ramp. */
    public static final int RAMP_SEATS = 2;

    private static final EntityDataAccessor<Boolean> RAMP_OPEN =
            SynchedEntityData.defineId(A400mEntity.class, EntityDataSerializers.BOOLEAN);
    /** Ticks left of the ramp clip in progress: the ramp cannot be worked, nor cargo dropped, until it is done. */
    private static final EntityDataAccessor<Integer> RAMP_MOVING =
            SynchedEntityData.defineId(A400mEntity.class, EntityDataSerializers.INT);
    /** What the hold carries, for the menu: {List: [{Name, Mass, Length}]} (see A400mHold). */
    private static final EntityDataAccessor<CompoundTag> HOLD_SUMMARY =
            SynchedEntityData.defineId(A400mEntity.class, EntityDataSerializers.COMPOUND_TAG);
    /** open_door / close_door are 3 s long. */
    private static final int RAMP_TICKS = 60;

    /** Airdrop panel of the menu: 9 cargo cells, one crate takes them all. Parachutes come from the A400M inventory. */
    public static final int CARGO_SLOTS = 9;
    /** Where crates leave: behind the open ramp, in vehicle coordinates (x left, y up, z forward). */
    private static final Vec3 RAMP_EXIT = new Vec3(0, 2, -18);

    public final SimpleContainer airdrop = new SimpleContainer(CARGO_SLOTS);

    public final A400mHold hold = new A400mHold(this);
    /** Vehicles in the hold: passengers of the plane kept out of SBW's seat list, listed first in getPassengers(). */
    private final List<VehicleEntity> carried = new ArrayList<>();

    /** Client: ramp state the animation shows, null until first synced so a loaded open ramp plays once. */
    private Boolean shownRampOpen;

    public A400mEntity(EntityType<? extends A400mEntity> type, Level level) {
        super(type, level);
        // OBBs with Transform/Rotation "Ramp" (soute1_hitbox, see tools/a400m_geo.py) turn with the ramp about its hinge
        this.getPositionTransform().put("Ramp", t -> this.getVehicleTransform(t)
                .translate(RAMP_HINGE.x, RAMP_HINGE.y, RAMP_HINGE.z).rotateX(Math.toRadians(this.rampAngle())));
        this.getRotationTransform().put("Ramp", t -> this.getRotationFromString("Default", t).mul(
                new org.joml.Quaterniond().rotateX(Math.toRadians(this.rampAngle()))));
    }

    /** soute1's hinge, vehicle coordinates (printed by tools/a400m_geo.py), and its rest tilt in the model. */
    private static final Vec3 RAMP_HINGE = new Vec3(0, 1.56341125, -8.2261475);
    private static final double RAMP_REST = -3, RAMP_DOWN = -28.25;

    /**
     * soute1's angle (deg, about x) as open_door / close_door pose it, from the synced ramp state: open turns it 0 to
     * RAMP_DOWN between 1 s and 3 s, close back to 0 between 0 s and 2 s (linear keys). Both sides: same OBBs.
     */
    private double rampAngle() {
        double t = (RAMP_TICKS - this.entityData.get(RAMP_MOVING)) / 20.0;
        double a;
        if (!this.isRampMoving()) {
            a = this.isRampOpen() ? RAMP_DOWN : 0;
        } else if (this.isRampOpen()) {
            a = RAMP_DOWN * Mth.clamp((t - 1) / 2, 0, 1);
        } else {
            a = RAMP_DOWN * (1 - Mth.clamp(t / 2, 0, 1));
        }
        return RAMP_REST + a;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(RAMP_OPEN, false);
        this.entityData.define(RAMP_MOVING, 0);
        this.entityData.define(HOLD_SUMMARY, new CompoundTag());
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("RampOpen", this.isRampOpen());
        compound.put("Airdrop", saveAirdrop(this.airdrop));
        this.hold.save(compound);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.entityData.set(RAMP_OPEN, compound.getBoolean("RampOpen"));
        this.hold.load(compound);
        if (compound.contains("Airdrop")) {
            // copied cell by cell: the save may hold more cells than the airdrop. Older saves had parachute
            // cells (cell 1 of 2, cells 9 and 10 of 11): their parachutes go to the A400M inventory.
            NonNullList<ItemStack> saved = loadAirdrop(compound.getCompound("Airdrop"));
            boolean old = saved.size() == 2;
            for (int i = 0; i < saved.size(); i++) {
                if ((old && i == 1) || i >= CARGO_SLOTS) {
                    ItemStack rest = saved.get(i);
                    for (int slot = 0; slot < this.getInventory().getSlots() && !rest.isEmpty(); slot++) {
                        rest = this.getInventory().insertItem(slot, rest, false);
                    }
                } else {
                    this.airdrop.setItem(i, saved.get(i));
                }
            }
        }
    }

    /** Same layout Forge's ItemStackHandler wrote ("Items" with an int "Slot", and "Size"), so saves carry over. */
    private static CompoundTag saveAirdrop(SimpleContainer container) {
        ListTag items = new ListTag();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                CompoundTag item = new CompoundTag();
                item.putInt("Slot", i);
                stack.save(item);
                items.add(item);
            }
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Items", items);
        tag.putInt("Size", container.getContainerSize());
        return tag;
    }

    private static NonNullList<ItemStack> loadAirdrop(CompoundTag tag) {
        NonNullList<ItemStack> stacks = NonNullList.withSize(tag.contains("Size", Tag.TAG_INT) ? tag.getInt("Size") : 1, ItemStack.EMPTY);
        ListTag items = tag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag item = items.getCompound(i);
            int slot = item.getInt("Slot");
            if (slot >= 0 && slot < stacks.size()) {
                stacks.set(slot, ItemStack.of(item));
            }
        }
        return stacks;
    }

    public boolean isRampOpen() {
        return this.entityData.get(RAMP_OPEN);
    }

    public CompoundTag getHoldSummary() {
        return this.entityData.get(HOLD_SUMMARY);
    }

    void setHoldSummary(CompoundTag summary) {
        this.entityData.set(HOLD_SUMMARY, summary);
    }

    /** True while the ramp clip plays (synced). */
    public boolean isRampMoving() {
        return this.entityData.get(RAMP_MOVING) > 0;
    }

    /** Server. Ignored mid-movement, so a clip is never cut short or reversed halfway. */
    public void toggleRamp() {
        if (this.isRampMoving()) {
            return;
        }
        this.entityData.set(RAMP_OPEN, !this.isRampOpen());
        this.entityData.set(RAMP_MOVING, RAMP_TICKS);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                com.nokosse.ultimaratio.init.ModSounds.A400M_HATCH, this.getSoundSource(), 2F, 1F);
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
        Vector4d at = this.transformPosition(this.getVehicleTransform(1F), 0, A400mHold.FLOOR_Y, this.hold.slotZ(v));
        callback.accept(v, at.x, at.y, at.z);
        v.setYRot(this.getYRot());
        v.setXRot(this.getXRot());
        v.setRoll(this.getRoll());
    }

    /** Distance from the end of the ramp, where nearby vehicles are loaded from. */
    public float distanceFromRamp(net.minecraft.world.entity.Entity e) {
        Vector4d r = this.transformPosition(this.getVehicleTransform(1F), 0, 0.5, A400mHold.RAMP_END_Z);
        return (float) e.position().distanceTo(new Vec3(r.x, r.y, r.z));
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory, @NotNull Player player) {
        return player.isSpectator() ? null : new A400mMenu(id, inventory, this.getId());
    }

    /** Why a drop cannot happen now (lang key), or null when it can. Read on both sides from synced state. */
    public @Nullable String airdropBlocker() {
        boolean empty = true;
        for (int i = 0; i < CARGO_SLOTS; i++) {
            empty &= this.airdrop.getItem(i).isEmpty();
        }
        if (empty) {
            return "gui.ultimaratio.airdrop.need_cargo";
        }
        if (this.parachuteSlot() < 0) {
            return "gui.ultimaratio.airdrop.need_parachute";
        }
        return this.isRampOpen() && !this.isRampMoving() ? null : "gui.ultimaratio.airdrop.need_ramp";
    }

    /** Server: every cargo cell goes out of the ramp in one crate under one parachute. */
    public void dropCargo() {
        if (this.level().isClientSide || this.airdropBlocker() != null) {
            return;
        }
        java.util.List<ItemStack> cargo = new java.util.ArrayList<>();
        for (int i = 0; i < CARGO_SLOTS; i++) {
            ItemStack stack = this.airdrop.getItem(i);
            if (!stack.isEmpty()) {
                cargo.add(stack);
                this.airdrop.setItem(i, ItemStack.EMPTY);
            }
        }
        Vector4d at = this.transformPosition(this.getVehicleTransform(1F), RAMP_EXIT.x, RAMP_EXIT.y, RAMP_EXIT.z);
        AirdropCrateEntity crate = new AirdropCrateEntity(this.level(), at.x, at.y, at.z, cargo, this.takeParachute());
        crate.setYRot(this.getYRot());
        crate.setDeltaMovement(this.getDeltaMovement());
        this.level().addFreshEntity(crate);
    }

    /** The first A400M inventory slot holding an SBW parachute, or -1 (both sides: the open menu syncs it). */
    int parachuteSlot() {
        for (int i = 0; i < this.getInventory().getSlots(); i++) {
            if (this.getInventory().getStackInSlot(i).is(ModItems.PARACHUTE)) {
                return i;
            }
        }
        return -1;
    }

    /** Server: takes one parachute out of the A400M inventory (empty if there is none). */
    ItemStack takeParachute() {
        int slot = this.parachuteSlot();
        return slot < 0 ? ItemStack.EMPTY : this.getInventory().extractItem(slot, 1, false);
    }

    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (!this.level().isClientSide && reason == RemovalReason.KILLED) {
            for (int i = 0; i < this.airdrop.getContainerSize(); i++) {
                this.spawnAtLocation(this.airdrop.getItem(i), 0.5F);
            }
            this.hold.spill();
        }
        super.remove(reason);
    }

    @Override
    public void baseTick() {
        super.baseTick();
        if (!this.level().isClientSide) {
            if (this.isRampMoving()) {
                this.entityData.set(RAMP_MOVING, this.entityData.get(RAMP_MOVING) - 1);
            }
            this.hold.tick();
            return;
        }
        VehicleAnimationInstance<?> anim = this.getAnim();
        VehicleAnimationContext<?> ctx = anim == null ? null : anim.getContext();
        if (ctx == null) {
            return;
        }

        // Same gear logic as SBW's Ac130hEntity, with the A400M clips.
        float gearRot = this.getSynchedGearRot();
        boolean up = this.getGearUp();
        boolean gearUp = (up && gearRot > 0 && gearRot < 1) || gearRot == 1f;
        boolean gearDown = (!up && gearRot > 0 && gearRot < 1) || gearRot == 0f;
        if (gearUp && !this.getWasGearUp()) {
            ctx.stopAnimation(GEAR_DOWN_ANIM, 0);
            ctx.playAnimation(GEAR_UP_ANIM, AnimationPlayType.PLAY_ONCE_HOLD, 0);
            this.setWasGearUp(true);
        } else if (gearDown && this.getWasGearUp()) {
            ctx.stopAnimation(GEAR_UP_ANIM, 0);
            ctx.playAnimation(GEAR_DOWN_ANIM, AnimationPlayType.PLAY_ONCE_HOLD, 0);
            this.setWasGearUp(false);
        }

        boolean open = this.isRampOpen();
        if (this.shownRampOpen == null ? open : this.shownRampOpen != open) {
            ctx.stopAnimation(open ? RAMP_CLOSE_ANIM : RAMP_OPEN_ANIM, 0);
            ctx.playAnimation(open ? RAMP_OPEN_ANIM : RAMP_CLOSE_ANIM, AnimationPlayType.PLAY_ONCE_HOLD, 0);
        }
        this.shownRampOpen = open;
    }
}
