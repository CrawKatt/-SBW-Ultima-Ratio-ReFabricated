package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.api.event.ClientVehicleFireEvent;
import com.atsuishio.superbwarfare.api.event.SuperbWarfareEvents;
import com.nokosse.ultimaratio.entity.ThundartEntity;

public class ThundartClientEvents {
    public static void register() {
        SuperbWarfareEvents.register(ClientVehicleFireEvent.class, ThundartClientEvents::onVehicleFire);
    }

    private static void onVehicleFire(ClientVehicleFireEvent event) {
        if (!(event.getVehicle() instanceof ThundartEntity thundart)) {
            return;
        }
        thundart.playClientShot(event.getIndex());
    }
}
