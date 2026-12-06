package com.nokosse.ultimaratio.client.event;

import com.atsuishio.superbwarfare.client.overlay.CommonOverlay;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.gui.GuiGraphics;

/** Just before SBW draws one of its HUD overlays. */
public interface SbwOverlayCallback {
    Event<SbwOverlayCallback> PRE = EventFactory.createArrayBacked(SbwOverlayCallback.class, listeners -> (overlay, graphics, partialTick) -> {
        for (SbwOverlayCallback listener : listeners) {
            listener.onRenderOverlay(overlay, graphics, partialTick);
        }
    });

    void onRenderOverlay(CommonOverlay overlay, GuiGraphics graphics, float partialTick);
}
