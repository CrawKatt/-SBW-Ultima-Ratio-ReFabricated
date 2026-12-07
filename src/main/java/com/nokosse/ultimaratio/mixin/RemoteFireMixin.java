package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.network.message.send.VehicleFireMessage;
import com.nokosse.ultimaratio.event.VehicleCrew;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

/** SBW lets anyone fire any vehicle from the tactical map: not one another player is using. */
@Mixin(value = VehicleFireMessage.class, remap = false)
public abstract class RemoteFireMixin {
    @Inject(method = "handler", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$keepOutOfCrewedVehicles(Supplier<NetworkEvent.Context> context, CallbackInfo info) {
        Integer id = ((VehicleFireMessage) (Object) this).getShooterVehicleId();
        ServerPlayer player = context.get().getSender();
        if (id != null && player != null && VehicleCrew.usedByAnother(player.level().getEntity(id), player)) {
            info.cancel();
        }
    }
}
