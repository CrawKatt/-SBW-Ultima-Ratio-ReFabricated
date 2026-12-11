package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.event.GunEventHandler;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The reload right after a vehicle weapon switched to an empty ammo takes what AmmoSwitchMarkMixin noted. */
@Mixin(value = GunEventHandler.class, remap = false)
public abstract class AmmoSwitchReloadMixin {
    @Unique
    private static final String QUICK = "UrQuickLoad";

    @Inject(method = "startReload", at = @At("TAIL"))
    private void ultimaratio$quickReload(Entity shooter, GunData data, CallbackInfo info) {
        if (data.data().contains(QUICK)) {
            int ticks = data.data().getInt(QUICK);
            data.data().remove(QUICK);
            // SBW finishes a reload when its timer reaches 1, and empty reloads start 2 above the time
            data.reload.setTime(Math.min(data.reload.time(), ticks + 2));
        }
    }
}
