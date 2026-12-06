package com.nokosse.ultimaratio.init;

import com.atsuishio.superbwarfare.api.event.RegisterContainersEvent;
import com.atsuishio.superbwarfare.event.custom.RegisterContainersCallback;
import net.minecraft.world.entity.EntityType;

/** Every vehicle of the addon also gets its crate in SBW's own creative tab. */
public class ModContainers {
    public static void register() {
        RegisterContainersCallback.EVENT.register(ModContainers::onRegisterContainers);
    }

    private static void onRegisterContainers(RegisterContainersEvent event) {
        for (var vehicle : ModEntities.VEHICLES) {
            EntityType<?> type = vehicle;
            event.add(type);
        }
    }
}
