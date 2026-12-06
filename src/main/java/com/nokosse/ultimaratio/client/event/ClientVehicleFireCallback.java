package com.nokosse.ultimaratio.client.event;

import com.atsuishio.superbwarfare.api.event.ClientVehicleFireEvent;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

/** SBW's client vehicle fire notice, as its own client handler receives it. */
public interface ClientVehicleFireCallback {
    Event<ClientVehicleFireCallback> EVENT = EventFactory.createArrayBacked(ClientVehicleFireCallback.class, listeners -> event -> {
        for (ClientVehicleFireCallback listener : listeners) {
            listener.onVehicleFire(event);
        }
    });

    void onVehicleFire(ClientVehicleFireEvent event);
}
