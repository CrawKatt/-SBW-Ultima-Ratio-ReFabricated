package com.nokosse.ultimaratio.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.client.event.RenderAfterParticlesCallback;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererParticlesMixin {
    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/particle/ParticleEngine;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;F)V",
            shift = At.Shift.AFTER))
    private void ultimaratio$afterParticles(PoseStack poseStack, float partialTick, long finishNanoTime, boolean renderBlockOutline,
                                            Camera camera, GameRenderer gameRenderer, LightTexture lightTexture,
                                            Matrix4f projectionMatrix, CallbackInfo ci) {
        RenderAfterParticlesCallback.EVENT.invoker().onRenderAfterParticles(poseStack, camera, partialTick);
    }
}
