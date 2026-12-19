package com.nokosse.ultimaratio.client.event;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.Camera;

public interface RenderAfterParticlesCallback {
    Event<RenderAfterParticlesCallback> EVENT = EventFactory.createArrayBacked(RenderAfterParticlesCallback.class,
            listeners -> (poseStack, camera, partialTick) -> {
                for (RenderAfterParticlesCallback listener : listeners) {
                    listener.onRenderAfterParticles(poseStack, camera, partialTick);
                }
            });

    void onRenderAfterParticles(PoseStack poseStack, Camera camera, float partialTick);
}
