package com.nokosse.ultimaratio.event.custom;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.world.entity.Entity;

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
