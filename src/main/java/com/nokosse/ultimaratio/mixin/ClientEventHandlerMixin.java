package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.nokosse.ultimaratio.client.event.ComputeCameraAnglesCallback;
import com.nokosse.ultimaratio.client.event.ComputeFovCallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientEventHandler.class, remap = false)
public abstract class ClientEventHandlerMixin {
    @Inject(method = "onFovUpdate", at = @At("RETURN"))
    private static void ultimaratio$fireFov(ClientEventHandler.FovContext context, CallbackInfo ci) {
        ComputeFovCallback.EVENT.invoker().onComputeFov(context);
    }

    @Inject(method = "computeCameraAngles", at = @At("RETURN"))
    private static void ultimaratio$fireCameraAngles(ClientEventHandler.CameraAnglesContext context, CallbackInfo ci) {
        ComputeCameraAnglesCallback.EVENT.invoker().onComputeCameraAngles(context);
    }
}
