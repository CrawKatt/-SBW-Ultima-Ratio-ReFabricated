package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public interface RenderHudElementCallback {
    Event<RenderHudElementCallback> EVENT = EventFactory.createArrayBacked(RenderHudElementCallback.class, listeners -> element -> {
        for (RenderHudElementCallback listener : listeners) {
            if (listener.onRenderHudElement(element)) {
                return true;
            }
        }
        return false;
    });

    boolean onRenderHudElement(Element element);

    enum Element {
        HOTBAR,
        PLAYER_HEALTH,
        VEHICLE_HEALTH,
        JUMP_METER,
        EXPERIENCE_BAR,
        EXPERIENCE_LEVEL,
        SELECTED_ITEM_NAME
    }
}
