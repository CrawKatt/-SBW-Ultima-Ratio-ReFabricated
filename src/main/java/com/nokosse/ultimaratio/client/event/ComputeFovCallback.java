package com.nokosse.ultimaratio.client.event;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public interface ComputeFovCallback {
    Event<ComputeFovCallback> EVENT = EventFactory.createArrayBacked(ComputeFovCallback.class, listeners -> context -> {
        for (ComputeFovCallback listener : listeners) {
            listener.onComputeFov(context);
        }
    });

    void onComputeFov(ClientEventHandler.FovContext context);
}
