package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.nokosse.ultimaratio.entity.HoldVehicleEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A vehicle in the carrier hold does not drive, fly or collide: the plane places it every tick (positionRider). Its own
 * collision passes saw the plane around it as an obstacle (SBW skips only riders and the vehicle's own passengers):
 * supportEntities pushed the plane out of the vehicle's boxes (it would not move) and crush/move dealt strike damage.
 */
@Mixin(value = VehicleEntity.class, remap = false)
public abstract class CarriedVehicleMixin {
    @Inject(method = {"travel", "preventStacking", "supportEntities", "crushEntities", "collideBlocks", "moveOnDragonTeeth",
            "move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V",
            "m_6478_(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"},
            at = @At("HEAD"), cancellable = true, require = 7)
    private void ultimaratio$parked(CallbackInfo ci) {
        if (((VehicleEntity) (Object) this).getVehicle() instanceof HoldVehicleEntity) {
            ci.cancel();
        }
    }
}
