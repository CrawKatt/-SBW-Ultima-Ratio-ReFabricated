package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleMotionUtils;
import com.nokosse.ultimaratio.entity.A400mEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A vehicle para-dropped from the A400M appears inside the plane's bounding box, so SBW's supportEntities stood the
 * plane on it: setOnGround(true) on the plane, and SBW's engine lowers the gear of any plane on the ground. A vehicle
 * still in the air never holds up an A400M.
 */
@Mixin(value = VehicleMotionUtils.class, remap = false)
public abstract class DroppedVehicleSupportMixin {
    @Inject(method = "handleEntityObbCollision", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$noAirborneSupport(VehicleEntity vehicle, Entity entity, CallbackInfo ci) {
        if (entity instanceof A400mEntity && !vehicle.onGround()) {
            ci.cancel();
        }
    }
}
