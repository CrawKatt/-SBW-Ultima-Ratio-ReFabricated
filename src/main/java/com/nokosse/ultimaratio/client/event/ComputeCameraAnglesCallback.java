package com.nokosse.ultimaratio.client.event;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public interface ComputeCameraAnglesCallback {
    Event<ComputeCameraAnglesCallback> EVENT = EventFactory.createArrayBacked(ComputeCameraAnglesCallback.class, listeners -> context -> {
        for (ComputeCameraAnglesCallback listener : listeners) {
            listener.onComputeCameraAngles(context);
        }
    });

    void onComputeCameraAngles(ClientEventHandler.CameraAnglesContext context);
}
