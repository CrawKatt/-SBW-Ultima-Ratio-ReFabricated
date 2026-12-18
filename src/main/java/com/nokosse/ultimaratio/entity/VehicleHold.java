package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.data.vehicle.subdata.OBBInfo;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.OBB;
import com.atsuishio.superbwarfare.tools.SeekTool;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4d;

import java.util.Comparator;
import java.util.List;

/**
 * The vehicle hold of a carrier (A400M hold, Kerax flatbed). A vehicle near the rear end is loaded from the menu (LOAD)
 * when the carrier stands still on the ground and is ready (A400M: ramp fully open): it becomes a passenger of the
 * carrier outside SBW's seats (see HoldVehicleEntity), its crew still aboard, and is driven out (A400M: or para-dropped)
 * from the menu. Limits are the carrier's {@link Spec}; no mass limit (user's choice); the length is the only count limit.
 */
public class VehicleHold {
    /**
     * What a carrier takes, in its own vehicle coordinates. rampEndZ: where vehicles go in and come out behind; loadRange:
     * LOAD button range from there; floorY and frontZ: vehicles stand nose forward from the front of the floor.
     */
    public record Spec(double maxWidth, double maxHeight, double maxLength, double rampEndZ, double loadRange,
                       double floorY, double frontZ) {
    }

    /** Space left between two carried vehicles. */
    static final double GAP = 0.3;

    private final HoldVehicleEntity plane;
    /** Server: vehicles of saves from before they rode the plane (NBT), put back aboard on the first tick. */
    private final ListTag legacy = new ListTag();
    /** Server: set while the hold itself takes a vehicle off the plane (HoldEvents refuses any other dismount). */
    private boolean releasing;

    public VehicleHold(HoldVehicleEntity plane) {
        this.plane = plane;
    }

    public boolean isReleasing() {
        return this.releasing;
    }

    /**
     * Width, height, length and front z of a vehicle from its damage OBBs (green in SBW's hitbox view; not the red
     * collision or orange interactive boxes), vehicle frame; without any, from the entity's box.
     */
    public static double @Nullable [] size(VehicleEntity vehicle) {
        double[] lo = {1e9, 1e9, 1e9}, hi = {-1e9, -1e9, -1e9};
        boolean heli = vehicle.getVehicleType() == VehicleType.HELICOPTER;
        for (OBBInfo info : vehicle.getObb()) {
            if (info.getPart() == OBB.Part.COLLISION || info.getPart() == OBB.Part.INTERACTIVE) {
                continue;
            }
            // a helicopter's rotors (main = MainEngine box, tail = SubEngine box in SBW) come off for the flight
            if (heli && (info.getPart() == OBB.Part.MAIN_ENGINE || info.getPart() == OBB.Part.SUB_ENGINE)) {
                continue;
            }
            Vec3 s = info.getSize(), p = info.getPosition(), r = info.getCustomRotate();
            // same order as SBW (VehicleEntity OBB update): Y, then X, then Z
            Quaternionf q = new Quaternionf().rotationYXZ((float) Math.toRadians(r.y), (float) Math.toRadians(r.x), (float) Math.toRadians(r.z));
            for (int corner = 0; corner < 8; corner++) {
                Vector3f c = new Vector3f((corner & 1) == 0 ? (float) -s.x : (float) s.x,
                        (corner & 2) == 0 ? (float) -s.y : (float) s.y, (corner & 4) == 0 ? (float) -s.z : (float) s.z).rotate(q);
                double[] v = {p.x + c.x, p.y + c.y, p.z + c.z};
                for (int i = 0; i < 3; i++) {
                    lo[i] = Math.min(lo[i], v[i]);
                    hi[i] = Math.max(hi[i], v[i]);
                }
            }
        }
        if (lo[0] > hi[0]) {
            // no damage OBB (TOW, mortar, towers...): the entity's own box, as long as it is wide, centred on the origin
            double w = vehicle.getBbWidth();
            return new double[]{w, vehicle.getBbHeight(), w, w / 2};
        }
        return new double[]{hi[0] - lo[0], hi[1] - lo[1], hi[2] - lo[2], hi[2]};
    }

    /** Hold length taken, from the synced summary: the same on both sides. */
    public double usedLength() {
        ListTag list = this.plane.getHoldSummary().getList("List", Tag.TAG_COMPOUND);
        double l = 0;
        for (int i = 0; i < list.size(); i++) {
            l += list.getCompound(i).getDouble("Length");
        }
        return l;
    }

    /** Vehicles within the load range of the rear end, nearest first (both sides; the menu lists them with LOAD). */
    public List<VehicleEntity> nearby() {
        List<VehicleEntity> list = this.plane.level().getEntitiesOfClass(VehicleEntity.class, this.plane.getBoundingBox().inflate(32),
                v -> v != this.plane && v.isAlive() && v.getVehicle() == null && this.plane.distanceFromRamp(v) <= this.spec().loadRange());
        list.sort(Comparator.comparingDouble(this.plane::distanceFromRamp));
        return list;
    }

    /** Server, LOAD button: checks again what the client showed, then winches the vehicle in. */
    public void loadNearby(VehicleEntity v, Player loader) {
        if (v == this.plane || !v.isAlive() || this.plane.distanceFromRamp(v) > this.spec().loadRange() + 2) {
            return;
        }
        // not a locked vehicle, nor anyone outside the loader's team: its crew would be carried off (HoldEvents keeps them in)
        Component no = v.getLocked() || v.getPassengersAndSelf()
                .anyMatch(p -> p instanceof Player && !SeekTool.IN_SAME_TEAM.test(loader, p))
                ? Component.translatable("msg.ultimaratio.hold.cannot_load", v.getDisplayName()) : this.refusal(v);
        if (no != null) {
            this.tell(no.copy().withStyle(ChatFormatting.RED));
        } else if (this.canWork()) {
            this.load(v);
        }
    }

    /** Why this vehicle cannot go in (message), or null if it fits in what is left. */
    public @Nullable Component refusal(VehicleEntity v) {
        double[] size = size(v);
        // a carrier that carries stays out: no vehicle riding a vehicle riding a vehicle
        if (size == null || v instanceof HoldVehicleEntity h && !h.carried().isEmpty()) {
            return Component.translatable("msg.ultimaratio.hold.cannot_load", v.getDisplayName());
        }
        Spec spec = this.spec();
        if (size[0] > spec.maxWidth()) {
            return Component.translatable("msg.ultimaratio.hold.too_wide", v.getDisplayName(), fmt(size[0]), fmt(spec.maxWidth()));
        }
        if (size[1] > spec.maxHeight()) {
            return Component.translatable("msg.ultimaratio.hold.too_tall", v.getDisplayName(), fmt(size[1]), fmt(spec.maxHeight()));
        }
        // the gaps between vehicles take floor too (see slotZ)
        double left = spec.maxLength() - this.usedLength() - GAP * this.plane.carried().size();
        if (size[2] > left) {
            return Component.translatable("msg.ultimaratio.hold.too_long", v.getDisplayName(), fmt(size[2]), fmt(Math.max(0, left)));
        }
        return null;
    }

    public Spec spec() {
        return this.plane.holdSpec();
    }

    private static String fmt(double value) {
        return String.format("%.1f", value);
    }

    /** Ground, nearly still, carrier ready (A400M: ramp fully down), not itself carried: vehicles can go in and out. */
    public boolean canWork() {
        return this.plane.onGround() && this.plane.getDeltaMovement().horizontalDistanceSqr() < 0.01
                && this.plane.getVehicle() == null && this.plane.holdReady();
    }

    /** Server tick: vehicles of old saves go back aboard, as passengers. */
    public void tick() {
        while (!this.legacy.isEmpty() && this.plane.level() instanceof net.minecraft.server.level.ServerLevel level) {
            CompoundTag entry = (CompoundTag) this.legacy.remove(0);
            Entity v = EntityType.loadEntityRecursive(entry.getCompound("Entity"), level, e -> {
                e.moveTo(this.plane.getX(), this.plane.getY(), this.plane.getZ(), this.plane.getYRot(), 0F);
                return e;
            });
            if (v != null && level.tryAddFreshEntityWithPassengers(v)) {
                v.startRiding(this.plane, true);
            }
        }
    }

    /** Server: the vehicle goes aboard with whoever rides it (they stay in it). */
    private void load(VehicleEntity v) {
        v.clearTowingInfo();
        if (!v.startRiding(this.plane, true)) {
            return;
        }
        this.plane.level().playSound(null, this.plane.getX(), this.plane.getY(), this.plane.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 1.5F, 0.6F);
        this.tell(Component.translatable("msg.ultimaratio.hold.loaded", v.getDisplayName()).withStyle(ChatFormatting.GREEN));
    }

    /** Where a carried vehicle stands, vehicle coordinates z: one behind the other from the front of the hold. */
    double slotZ(VehicleEntity vehicle) {
        double cursor = this.spec().frontZ();
        for (VehicleEntity v : this.plane.carried()) {
            double[] size = size(v);
            double length = size == null ? 4 : size[2], front = size == null ? 2 : size[3];
            if (v == vehicle) {
                return cursor - front;
            }
            cursor -= length + GAP;
        }
        return cursor;
    }

    /** In flight, A400M ramp fully open and a parachute: vehicles can be dropped. */
    public boolean canParadrop() {
        return this.plane.canParadrop();
    }

    /** Menu button: drive vehicle {@code index} out on the ground, or para-drop it in flight. */
    public void unloadOrDrop(int index) {
        if (this.canWork()) {
            this.unload(index, false);
        } else if (this.canParadrop() && index >= 0 && index < this.plane.carried().size()) {
            ItemStack parachute = this.plane.takeParachute();
            Entity v = this.release(index, -1.5, 3);
            if (v != null) {
                // extracted backwards out of the ramp, still facing the way the plane flies
                v.setYRot(this.plane.getYRot());
                v.setDeltaMovement(this.plane.getDeltaMovement());
                this.plane.level().addFreshEntity(new VehicleChuteEntity(this.plane.level(), v, parachute));
            }
        }
    }

    /** Server: drives vehicle {@code index} out behind the ramp, facing away from the plane. */
    public void unload(int index, boolean checked) {
        if (index < 0 || index >= this.plane.carried().size() || (checked && !this.canWork())) {
            return;
        }
        Entity v = this.release(index, 0.5, 1);
        if (v != null) {
            v.setYRot(this.plane.getYRot() + 180F);
        }
    }

    /** Server: puts vehicle {@code index} back in the world behind the ramp ({@code gap} behind its end, at height {@code y}). */
    private @Nullable Entity release(int index, double y, double gap) {
        VehicleEntity v = this.plane.carried().get(index);
        double[] size = size(v);
        double length = size == null ? 4 : size[2];
        Vector4d at = this.plane.transformPosition(this.plane.getVehicleTransform(1F), 0, y, this.spec().rampEndZ() - length / 2 - gap);
        this.releasing = true;
        try {
            v.stopRiding();
        } finally {
            this.releasing = false;
        }
        if (v.isPassenger()) {
            return null;
        }
        // its riders stay aboard and follow it
        v.moveTo(at.x, at.y, at.z, this.plane.getYRot(), 0F);
        this.plane.level().playSound(null, at.x, at.y, at.z, SoundEvents.CHAIN_BREAK, SoundSource.NEUTRAL, 1.5F, 0.6F);
        return v;
    }

    /** Server, plane destroyed: what was inside comes out where it falls. */
    public void spill() {
        while (!this.plane.carried().isEmpty() && this.release(0, 0.5, 1) != null) {
        }
    }

    private void tell(Component message) {
        for (Player p : this.plane.level().getEntitiesOfClass(Player.class, this.plane.getBoundingBox().inflate(32))) {
            p.displayClientMessage(message, true);
        }
    }

    /** Server, whenever a vehicle comes aboard or leaves: the menu's view of the hold, synced. */
    void sync() {
        ListTag list = new ListTag();
        for (VehicleEntity v : this.plane.carried()) {
            double[] size = size(v);
            CompoundTag e = new CompoundTag();
            e.putString("Name", v.getType().getDescriptionId());
            e.putString("Id", String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(v.getType())));
            e.putDouble("Front", size == null ? 2 : size[3]);
            e.putDouble("Length", size == null ? 4 : size[2]);
            list.add(e);
        }
        CompoundTag summary = new CompoundTag();
        summary.put("List", list);
        this.plane.setHoldSummary(summary);
    }

    /** Carried vehicles are saved by vanilla as the plane's passengers; only old-save NBT not yet put aboard is kept. */
    public void save(CompoundTag tag) {
        if (!this.legacy.isEmpty()) {
            tag.put("HoldVehicles", this.legacy.copy());
        }
    }

    public void load(CompoundTag tag) {
        this.legacy.clear();
        this.legacy.addAll(tag.getList("HoldVehicles", Tag.TAG_COMPOUND));
    }
}
