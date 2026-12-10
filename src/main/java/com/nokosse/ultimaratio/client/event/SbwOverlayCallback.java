package com.nokosse.ultimaratio.client.event;

import com.atsuishio.superbwarfare.client.overlay.CommonOverlay;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;

public interface SbwOverlayCallback {
    Event<SbwOverlayCallback> PRE = EventFactory.createArrayBacked(SbwOverlayCallback.class, listeners -> (overlay, graphics, deltaTracker) -> {
        for (SbwOverlayCallback listener : listeners) {
            listener.onRenderOverlay(overlay, graphics, deltaTracker);
        }
    });

    void onRenderOverlay(CommonOverlay overlay, GuiGraphics graphics, DeltaTracker deltaTracker);
}
