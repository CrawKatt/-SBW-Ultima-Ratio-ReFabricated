package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.entity.projectile.FastThrowableProjectile;
import com.nokosse.ultimaratio.entity.Vsr700Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * SBW lets a projectile through its shooter's own vehicle, but a remote operator is not riding their drone: its
 * missiles and bombs would blow up on its own hull.
 */
@Mixin(value = FastThrowableProjectile.class, remap = false)
public abstract class OwnDroneHitMixin {
    @Inject(method = {"onHit", "method_7488"}, at = @At("HEAD"), cancellable = true)
    private void ultimaratio$passOwnDrone(HitResult result, CallbackInfo info) {
        if (result instanceof EntityHitResult hit && hit.getEntity() instanceof Vsr700Entity drone
                && drone == Vsr700Entity.flownBy(((FastThrowableProjectile) (Object) this).getOwner())) {
            info.cancel();
        }
    }
}
