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

    @Inject(method = "renderPlayerHealth", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$playerHealth(CallbackInfo ci) {
        ultimaratio$fire(Element.PLAYER_HEALTH, ci);
    }

    @Inject(method = "renderVehicleHealth", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$mountHealth(CallbackInfo ci) {
        ultimaratio$fire(Element.MOUNT_HEALTH, ci);
    }

    @Inject(method = "renderJumpMeter", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$jumpBar(CallbackInfo ci) {
        ultimaratio$fire(Element.JUMP_BAR, ci);
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$experienceBar(CallbackInfo ci) {
        ultimaratio$fire(Element.EXPERIENCE_BAR, ci);
    }

    @Inject(method = "renderSelectedItemName", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$itemName(CallbackInfo ci) {
        ultimaratio$fire(Element.ITEM_NAME, ci);
    }
}
