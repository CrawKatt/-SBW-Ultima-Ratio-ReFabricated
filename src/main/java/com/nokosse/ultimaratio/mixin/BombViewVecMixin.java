package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleVecUtils;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * SBW 0.8.9.2: the "Bomb" view direction is the raw vector to the impact point; getPlayerLookAtEntityOnVehicle
 * scales it into an entity search box, huge when the impact is far. Unit vector, as SBW 0.8.10. The method's
 * other vectorTo is already normalized, so normalizing both changes nothing there.
 */
@Mixin(value = VehicleVecUtils.class, remap = false)
public abstract class BombViewVecMixin {
    @Redirect(
            method = "getViewVec",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;vectorTo(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;", remap = true)
    )
    private static Vec3 ultimaratio$unitBombView(Vec3 from, Vec3 to) {
        return from.vectorTo(to).normalize();
    }
}
