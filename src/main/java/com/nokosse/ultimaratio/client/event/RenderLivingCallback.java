package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;

/** Around {@link LivingEntityRenderer#render}: PRE at its start (true skips the entity), POST once it is drawn. */
public interface RenderLivingCallback {
    Event<Pre> PRE = EventFactory.createArrayBacked(Pre.class, listeners -> (entity, renderer) -> {
        for (Pre listener : listeners) {
            if (listener.onRenderLiving(entity, renderer)) {
                return true;
            }
        }
        return false;
    });

    Event<Post> POST = EventFactory.createArrayBacked(Post.class, listeners -> (entity, renderer) -> {
        for (Post listener : listeners) {
            listener.onRenderLiving(entity, renderer);
        }
    });

    interface Pre {
        boolean onRenderLiving(LivingEntity entity, LivingEntityRenderer<?, ?> renderer);
    }

    interface Post {
        void onRenderLiving(LivingEntity entity, LivingEntityRenderer<?, ?> renderer);
    }
}
