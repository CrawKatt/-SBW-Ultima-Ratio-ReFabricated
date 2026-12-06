package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.api.event.ClientVehicleFireEvent;
import com.nokosse.ultimaratio.client.event.ClientVehicleFireCallback;
import com.nokosse.ultimaratio.entity.ThundartEntity;

public class ThundartClientEvents {
    public static void register() {
        ClientVehicleFireCallback.EVENT.register(ThundartClientEvents::onVehicleFire);
    }

    private static void onVehicleFire(ClientVehicleFireEvent event) {
        if (!(event.getVehicle() instanceof ThundartEntity thundart)) {
            return;
        }
        thundart.playClientShot(event.getIndex());
    }
}
