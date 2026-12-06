package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.inventory.menu.AbstractVehicleContainerMenu;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * SBW keeps a vehicle menu open only while the player can reach the entity's box (+3 blocks): an A400M's cockpit sits
 * 10 blocks ahead of it, and at speed the gap grows, so the menu shut at once. Someone aboard can always reach it.
 */
@Mixin(value = AbstractVehicleContainerMenu.class, remap = false)
public abstract class VehicleMenuStillValidMixin {
    @Inject(method = {"stillValid", "method_7597"}, at = @At("HEAD"), cancellable = true)
    private void ultimaratio$aboard(Player player, CallbackInfoReturnable<Boolean> cir) {
        VehicleEntity vehicle = ((AbstractVehicleContainerMenu) (Object) this).getVehicle();
        if (vehicle != null && vehicle.isAlive() && player.getVehicle() == vehicle) {
            cir.setReturnValue(true);
        }
    }
}
