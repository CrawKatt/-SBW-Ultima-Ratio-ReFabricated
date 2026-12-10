package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public interface MouseScrollCallback {
    Event<MouseScrollCallback> EVENT = EventFactory.createArrayBacked(MouseScrollCallback.class, listeners -> (deltaX, deltaY) -> {
        for (MouseScrollCallback listener : listeners) {
            if (listener.onMouseScroll(deltaX, deltaY)) {
                return true;
            }
        }
        return false;
    });

    boolean onMouseScroll(double deltaX, double deltaY);
}
