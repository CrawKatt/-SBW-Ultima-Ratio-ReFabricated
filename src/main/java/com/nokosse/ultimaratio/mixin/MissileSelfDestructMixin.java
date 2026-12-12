package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.entity.projectile.MissileProjectile;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every SBW guided missile (and other addons' built on it) blows itself up after missileSelfDestructSeconds. */
@Mixin(value = MissileProjectile.class, remap = false)
public abstract class MissileSelfDestructMixin {
    @Inject(method = {"tick", "method_5773"}, at = @At("HEAD"), cancellable = true)
    private void ultimaratio$selfDestruct(CallbackInfo info) {
        MissileProjectile missile = (MissileProjectile) (Object) this;
        int seconds = UltimaRatioConfig.MISSILE_SELF_DESTRUCT_SECONDS.get();
        if (seconds > 0 && !missile.level().isClientSide && missile.isAlive() && missile.tickCount > seconds * 20) {
            missile.discard();
            missile.causeExplode(missile.position());
            info.cancel();
        }
    }
}
