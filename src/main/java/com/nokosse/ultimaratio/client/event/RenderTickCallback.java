package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public interface RenderTickCallback {
    Event<RenderTickCallback> START = EventFactory.createArrayBacked(RenderTickCallback.class, listeners -> partialTick -> {
        for (RenderTickCallback listener : listeners) {
            listener.onRenderTick(partialTick);
        }
    });

    void onRenderTick(float partialTick);
}
