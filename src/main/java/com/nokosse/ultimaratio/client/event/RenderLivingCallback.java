package com.nokosse.ultimaratio.client.event;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

public interface RenderLivingCallback {
    Event<Pre> PRE = EventFactory.createArrayBacked(Pre.class, listeners -> (entity, renderer, poseStack, partialTick) -> {
        for (Pre listener : listeners) {
            if (listener.onRenderLiving(entity, renderer, poseStack, partialTick)) {
                return true;
            }
        }
        return false;
    });

    Event<Post> POST = EventFactory.createArrayBacked(Post.class, listeners -> (entity, renderer, poseStack, partialTick) -> {
        for (Post listener : listeners) {
            listener.onRenderLiving(entity, renderer, poseStack, partialTick);
        }
    });

    interface Pre {
        boolean onRenderLiving(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, PoseStack poseStack, float partialTick);
    }

    interface Post {
        void onRenderLiving(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, PoseStack poseStack, float partialTick);
    }
}
