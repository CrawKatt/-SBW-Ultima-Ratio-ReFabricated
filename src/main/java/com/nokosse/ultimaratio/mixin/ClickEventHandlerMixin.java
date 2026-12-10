package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.event.ClickEventHandler;
import com.nokosse.ultimaratio.client.event.MouseButtonCallback;
import com.nokosse.ultimaratio.client.event.MouseScrollCallback;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ClickEventHandler.class, remap = false)
public abstract class ClickEventHandlerMixin {
    @Inject(method = "onMouseScrolling", at = @At("HEAD"), cancellable = true)
    private static void ultimaratio$fireScroll(double deltaX, double deltaY, CallbackInfoReturnable<Boolean> cir) {
        if (MouseScrollCallback.EVENT.invoker().onMouseScroll(deltaX, deltaY)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "onButtonPressed", at = @At("HEAD"), cancellable = true)
    private static void ultimaratio$fireButtonPre(int button, int action, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        MouseButtonCallback.Context event = new MouseButtonCallback.Context(button, action, modifiers, false);
        MouseButtonCallback.PRE.invoker().onMouseButton(event);
        if (event.isCanceled()) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "onButtonPressed", at = @At("RETURN"), cancellable = true)
    private static void ultimaratio$fireButtonPost(int button, int action, int modifiers, CallbackInfoReturnable<Boolean> cir) {
        MouseButtonCallback.Context event = new MouseButtonCallback.Context(button, action, modifiers, cir.getReturnValue());
        MouseButtonCallback.POST.invoker().onMouseButton(event);
        if (event.isCanceled() != cir.getReturnValue()) {
            cir.setReturnValue(event.isCanceled());
        }
    }
}
