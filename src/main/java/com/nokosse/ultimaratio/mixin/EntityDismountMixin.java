package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.event.custom.EntityDismountCallback;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityDismountMixin {
    @Shadow
    @Nullable
    private Entity vehicle;

    @Inject(method = "removeVehicle", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$fireDismount(CallbackInfo ci) {
        if (this.vehicle != null && !EntityDismountCallback.EVENT.invoker().allowDismount((Entity) (Object) this, this.vehicle)) {
            ci.cancel();
        }
    }
}
