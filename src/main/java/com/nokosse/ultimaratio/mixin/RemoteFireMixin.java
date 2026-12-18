package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.network.PayloadContext;
import com.atsuishio.superbwarfare.network.message.send.VehicleFireMessage;
import com.atsuishio.superbwarfare.tools.SeekTool;
import com.nokosse.ultimaratio.event.VehicleCrew;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * SBW fires whatever vehicle id the tactical map names, checked only by its client: the server keeps it to the
 * friendly vehicles the map lets one select (SeekTool.IS_FRIENDLY, SBW's own rule), and not one another player is using.
 */
@Mixin(value = VehicleFireMessage.class, remap = false)
public abstract class RemoteFireMixin {
    @Inject(method = "handler", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$keepOutOfCrewedVehicles(PayloadContext context, CallbackInfo info) {
        Integer id = ((VehicleFireMessage) (Object) this).getShooterVehicleId();
        ServerPlayer player = context.getPlayer() instanceof ServerPlayer sender ? sender : null;
        Entity vehicle = id == null || player == null ? null : player.level().getEntity(id);
        if (vehicle != null && vehicle != player.getVehicle()
                && (VehicleCrew.usedByAnother(vehicle, player) || !SeekTool.IS_FRIENDLY.test(player, vehicle))) {
            info.cancel();
        }
    }
}
