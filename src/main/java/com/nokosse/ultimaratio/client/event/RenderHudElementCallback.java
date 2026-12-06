package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

/** Before a vanilla HUD element is drawn: true skips it. The hotbar goes through SBW's RenderGuiOverlayCallback. */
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
        /** Hearts, armor, food and air: vanilla draws them together. */
        PLAYER_HEALTH,
        MOUNT_HEALTH,
        JUMP_BAR,
        EXPERIENCE_BAR,
        ITEM_NAME
    }
}
