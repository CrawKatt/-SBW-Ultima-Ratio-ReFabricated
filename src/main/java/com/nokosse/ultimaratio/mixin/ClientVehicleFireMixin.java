package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.api.event.ClientVehicleFireEvent;
import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.nokosse.ultimaratio.client.event.ClientVehicleFireCallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SBW hands its client fire notice straight to its own handler: listeners hear it there. */
@Mixin(value = ClientEventHandler.class, remap = false)
public abstract class ClientVehicleFireMixin {
    @Inject(method = "onClientVehicleFire", at = @At("HEAD"))
    private static void ultimaratio$fireVehicleFire(ClientVehicleFireEvent event, CallbackInfo ci) {
        ClientVehicleFireCallback.EVENT.invoker().onVehicleFire(event);
    }
}
