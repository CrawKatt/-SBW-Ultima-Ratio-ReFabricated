package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.network.PayloadContext;
import com.atsuishio.superbwarfare.network.message.send.VehicleFireMessage;
import com.nokosse.ultimaratio.event.VehicleCrew;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** SBW lets anyone fire any vehicle from the tactical map: not one another player is using. */
@Mixin(value = VehicleFireMessage.class, remap = false)
public abstract class RemoteFireMixin {
    @Inject(method = "handler", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$keepOutOfCrewedVehicles(PayloadContext context, CallbackInfo info) {
        Integer id = ((VehicleFireMessage) (Object) this).getShooterVehicleId();
        if (id != null && context.getPlayer() instanceof ServerPlayer player && VehicleCrew.usedByAnother(player.level().getEntity(id), player)) {
            info.cancel();
        }
    }
}
