package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.InteractionHand;

/** Attack, use or pick block about to act on the world: cancelling stops it, with or without the hand swing. */
public interface InteractionKeyCallback {
    Event<InteractionKeyCallback> EVENT = EventFactory.createArrayBacked(InteractionKeyCallback.class, listeners -> event -> {
        for (InteractionKeyCallback listener : listeners) {
            listener.onInteractionKey(event);
        }
    });

    void onInteractionKey(Context event);

    final class Context {
        private final KeyMapping key;
        private final InteractionHand hand;
        private boolean canceled;
        private boolean swingHand = true;

        public Context(KeyMapping key, InteractionHand hand) {
            this.key = key;
            this.hand = hand;
        }

        public KeyMapping getKeyMapping() {
            return key;
        }

        public InteractionHand getHand() {
            return hand;
        }

        public boolean isCanceled() {
            return canceled;
        }

        public void setCanceled(boolean canceled) {
            this.canceled = canceled;
        }

        public boolean shouldSwingHand() {
            return swingHand;
        }

        public void setSwingHand(boolean swingHand) {
            this.swingHand = swingHand;
        }
    }

    static Context fire(KeyMapping key, InteractionHand hand) {
        Context event = new Context(key, hand);
        EVENT.invoker().onInteractionKey(event);
        return event;
    }
}
