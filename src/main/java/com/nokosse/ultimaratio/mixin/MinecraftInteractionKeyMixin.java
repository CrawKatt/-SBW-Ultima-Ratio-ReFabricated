package com.nokosse.ultimaratio.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.nokosse.ultimaratio.client.event.InteractionKeyCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftInteractionKeyMixin {
    @Shadow
    @Final
    public Options options;

    @Shadow
    @Nullable
    public LocalPlayer player;

    @Shadow
    @Nullable
    public HitResult hitResult;

    @Inject(method = "startAttack", cancellable = true,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/HitResult;getType()Lnet/minecraft/world/phys/HitResult$Type;"))
    private void ultimaratio$attackKey(CallbackInfoReturnable<Boolean> cir) {
        InteractionKeyCallback.Context event = InteractionKeyCallback.fire(options.keyAttack, InteractionHand.MAIN_HAND);
        if (event.isCanceled()) {
            if (event.shouldSwingHand()) {
                player.swing(InteractionHand.MAIN_HAND);
            }
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", cancellable = true,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;continueDestroyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private void ultimaratio$holdAttackKey(boolean leftClick, CallbackInfo ci) {
        InteractionKeyCallback.Context event = InteractionKeyCallback.fire(options.keyAttack, InteractionHand.MAIN_HAND);
        if (event.isCanceled()) {
            if (event.shouldSwingHand()) {
                player.swing(InteractionHand.MAIN_HAND);
            }
            ci.cancel();
        }
    }

    @Inject(method = "startUseItem", cancellable = true,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"))
    private void ultimaratio$useKey(CallbackInfo ci, @Local InteractionHand hand) {
        InteractionKeyCallback.Context event = InteractionKeyCallback.fire(options.keyUse, hand);
        if (event.isCanceled()) {
            if (event.shouldSwingHand()) {
                player.swing(hand);
            }
            ci.cancel();
        }
    }

    @Inject(method = "pickBlock", at = @At("HEAD"), cancellable = true)
    private void ultimaratio$pickBlockKey(CallbackInfo ci) {
        if (hitResult != null && hitResult.getType() != HitResult.Type.MISS
                && InteractionKeyCallback.fire(options.keyPickItem, InteractionHand.MAIN_HAND).isCanceled()) {
            ci.cancel();
        }
    }
}
