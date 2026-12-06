package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.client.event.ItemDecorationCallback;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsDecorationMixin {
    @Inject(method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V",
            at = @At("TAIL"))
    private void ultimaratio$fireDecorations(Font font, ItemStack stack, int x, int y, @Nullable String text, CallbackInfo ci) {
        if (!stack.isEmpty()) {
            ItemDecorationCallback.EVENT.invoker().renderDecorations((GuiGraphics) (Object) this, font, stack, x, y);
        }
    }
}
