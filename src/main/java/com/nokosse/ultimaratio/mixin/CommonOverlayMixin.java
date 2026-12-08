package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.client.overlay.CommonOverlay;
import com.atsuishio.superbwarfare.client.overlay.VehicleHudOverlay;
import com.atsuishio.superbwarfare.client.overlay.VehicleMainWeaponHudOverlay;
import com.nokosse.ultimaratio.client.event.SbwOverlayCallback;
import com.nokosse.ultimaratio.entity.LoganSwarmEntity;
import com.nokosse.ultimaratio.entity.Vsr700Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * While flying a VSR700 only two SBW overlays are drawn: the one that hosts the third-person helicopter HUD and
 * lock frames (VehicleMainWeaponHudOverlay) and the status one (VehicleHudOverlay: energy and health bottom
 * left, weapons bottom right). No crosshair, ammo bar, team or warning overlays.
 * In the VCMR (Logan swarm) the weapon HUD is the camera operator's only: the driver gets none.
 */
@Mixin(value = CommonOverlay.class, remap = false)
public abstract class CommonOverlayMixin {
    @Inject(method = {"render(Lnet/minecraft/client/gui/GuiGraphics;F)V", "render(Lnet/minecraft/class_332;F)V"}, at = @At("HEAD"))
    private void ultimaratio$firePre(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        SbwOverlayCallback.PRE.invoker().onRenderOverlay((CommonOverlay) (Object) this, graphics, partialTick);
    }

    @Inject(method = {"render(Lnet/minecraft/client/gui/GuiGraphics;F)V", "render(Lnet/minecraft/class_332;F)V"}, at = @At("HEAD"), cancellable = true)
    private void ultimaratio$onlyHelicopterHud(GuiGraphics graphics, float partialTick, CallbackInfo ci) {
        if (Vsr700Entity.clientPiloted != null
                && !((Object) this instanceof VehicleMainWeaponHudOverlay)
                && !((Object) this instanceof VehicleHudOverlay)) {
            ci.cancel();
        }
        var player = Minecraft.getInstance().player;
        if ((Object) this instanceof VehicleMainWeaponHudOverlay && player != null
                && player.getVehicle() instanceof LoganSwarmEntity vcmr && vcmr.getSeatIndex(player) != 1) {
            ci.cancel();
        }
    }
}
