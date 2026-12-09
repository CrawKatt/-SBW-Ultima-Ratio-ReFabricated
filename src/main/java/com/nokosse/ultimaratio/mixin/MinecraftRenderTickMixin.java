package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.client.event.RenderTickCallback;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftRenderTickMixin {
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;render(FJZ)V"))
    private void ultimaratio$fireRenderTickStart(boolean renderLevel, CallbackInfo ci) {
        RenderTickCallback.START.invoker().onRenderTick(((Minecraft) (Object) this).getFrameTime());
    }
}
