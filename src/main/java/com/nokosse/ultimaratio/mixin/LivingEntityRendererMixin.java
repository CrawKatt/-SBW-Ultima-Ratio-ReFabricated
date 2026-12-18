package com.nokosse.ultimaratio.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.client.event.RenderLivingCallback;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    private static final String RENDER =
            "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V";

    @Inject(method = RENDER, at = @At("HEAD"), cancellable = true)
    private void ultimaratio$firePre(LivingEntity entity, float yaw, float partialTick, PoseStack poseStack,
                                     MultiBufferSource buffer, int light, CallbackInfo ci) {
        if (RenderLivingCallback.PRE.invoker().onRenderLiving(entity, (LivingEntityRenderer<?, ?>) (Object) this, poseStack, partialTick)) {
            ci.cancel();
        }
    }

    @Inject(method = RENDER, at = @At("TAIL"))
    private void ultimaratio$firePost(LivingEntity entity, float yaw, float partialTick, PoseStack poseStack,
                                      MultiBufferSource buffer, int light, CallbackInfo ci) {
        RenderLivingCallback.POST.invoker().onRenderLiving(entity, (LivingEntityRenderer<?, ?>) (Object) this, poseStack, partialTick);
    }
}
