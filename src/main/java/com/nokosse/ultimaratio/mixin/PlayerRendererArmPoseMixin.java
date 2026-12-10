package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.client.event.ArmPoseCallback;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererArmPoseMixin {
    @Inject(method = "getArmPose", cancellable = true, at = @At(value = "FIELD", opcode = Opcodes.GETSTATIC,
            target = "Lnet/minecraft/client/model/HumanoidModel$ArmPose;ITEM:Lnet/minecraft/client/model/HumanoidModel$ArmPose;"))
    private static void ultimaratio$itemArmPose(AbstractClientPlayer player, InteractionHand hand,
                                                CallbackInfoReturnable<HumanoidModel.ArmPose> cir) {
        HumanoidModel.ArmPose pose = ArmPoseCallback.GET.invoker().getArmPose(player, hand, player.getItemInHand(hand));
        if (pose != null) {
            cir.setReturnValue(pose);
        }
    }
}
