package com.nokosse.ultimaratio.inventory;

import com.nokosse.ultimaratio.entity.HoldVehicleEntity;

/** A vehicle menu with the vehicle hold panel (LOAD / unload rows, see VehicleHold). Row buttons are BUTTON_UNLOAD + row. */
public interface HoldMenu {
    /** BUTTON_UNLOAD + i drives hold vehicle i out (or drops it); the hold checks i. */
    int BUTTON_UNLOAD = 2;

    HoldVehicleEntity carrier();
}
