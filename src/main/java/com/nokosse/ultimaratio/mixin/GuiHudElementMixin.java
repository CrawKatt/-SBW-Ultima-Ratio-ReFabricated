package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.client.event.RenderHudElementCallback;
import com.nokosse.ultimaratio.client.event.RenderHudElementCallback.Element;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiHudElementMixin {
    @Unique
    private static void ultimaratio$fire(Element element, CallbackInfo ci) {
        if (RenderHudElementCallback.EVENT.invoker().onRenderHudElement(element)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderItemHotbar", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$hotbar(CallbackInfo ci) {
        ultimaratio$fire(Element.HOTBAR, ci);
    }

    @Inject(method = "renderPlayerHealth", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$playerHealth(CallbackInfo ci) {
        ultimaratio$fire(Element.PLAYER_HEALTH, ci);
    }

    @Inject(method = "renderVehicleHealth", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$vehicleHealth(CallbackInfo ci) {
        ultimaratio$fire(Element.VEHICLE_HEALTH, ci);
    }

    @Inject(method = "renderJumpMeter", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$jumpMeter(CallbackInfo ci) {
        ultimaratio$fire(Element.JUMP_METER, ci);
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$experienceBar(CallbackInfo ci) {
        ultimaratio$fire(Element.EXPERIENCE_BAR, ci);
    }

    @Inject(method = "renderExperienceLevel", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$experienceLevel(CallbackInfo ci) {
        ultimaratio$fire(Element.EXPERIENCE_LEVEL, ci);
    }

    @Inject(method = "renderSelectedItemName", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$selectedItemName(CallbackInfo ci) {
        ultimaratio$fire(Element.SELECTED_ITEM_NAME, ci);
    }
}
