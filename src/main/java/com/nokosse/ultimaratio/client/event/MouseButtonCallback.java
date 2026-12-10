package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public interface MouseButtonCallback {
    Event<MouseButtonCallback> PRE = create();
    Event<MouseButtonCallback> POST = create();

    private static Event<MouseButtonCallback> create() {
        return EventFactory.createArrayBacked(MouseButtonCallback.class, listeners -> event -> {
            for (MouseButtonCallback listener : listeners) {
                listener.onMouseButton(event);
            }
        });
    }

    void onMouseButton(Context event);

    final class Context {
        private final int button;
        private final int action;
        private final int modifiers;
        private boolean canceled;

        public Context(int button, int action, int modifiers, boolean canceled) {
            this.button = button;
            this.action = action;
            this.modifiers = modifiers;
            this.canceled = canceled;
        }

        public int getButton() {
            return button;
        }

        public int getAction() {
            return action;
        }

        public int getModifiers() {
            return modifiers;
        }

        public boolean isCanceled() {
            return canceled;
        }

        public void setCanceled(boolean canceled) {
            this.canceled = canceled;
        }
    }
}
