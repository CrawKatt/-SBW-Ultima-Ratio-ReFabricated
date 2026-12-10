package com.nokosse.ultimaratio.init;

import com.atsuishio.superbwarfare.api.event.RegisterContainersEvent;
import com.atsuishio.superbwarfare.api.event.SuperbWarfareEvents;
import net.minecraft.world.entity.EntityType;

/** Every vehicle of the addon also gets its crate in SBW's own creative tab. */
public class ModContainers {
    public static void register() {
        SuperbWarfareEvents.register(RegisterContainersEvent.class, ModContainers::onRegisterContainers);
    }

    private static void onRegisterContainers(RegisterContainersEvent event) {
        for (var vehicle : ModEntities.VEHICLES) {
            EntityType<?> type = vehicle;
            event.add(type);
        }
    }
}
