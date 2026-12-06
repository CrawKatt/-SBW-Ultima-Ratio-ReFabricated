package com.nokosse.ultimaratio.event.custom;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.world.entity.Entity;

/** A passenger about to leave its vehicle, on both sides: false keeps it seated. */
public interface EntityDismountCallback {
    Event<EntityDismountCallback> EVENT = EventFactory.createArrayBacked(EntityDismountCallback.class, listeners -> (passenger, vehicle) -> {
        for (EntityDismountCallback listener : listeners) {
            if (!listener.allowDismount(passenger, vehicle)) {
                return false;
            }
        }
        return true;
    });

    boolean allowDismount(Entity passenger, Entity vehicle);
}
