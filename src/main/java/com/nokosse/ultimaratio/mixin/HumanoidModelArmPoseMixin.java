package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.client.event.ArmPoseCallback;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class HumanoidModelArmPoseMixin {
    @Inject(method = "poseRightArm", at = @At("TAIL"))
    private void ultimaratio$applyRightArmPose(LivingEntity entity, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        ArmPoseCallback.APPLY.invoker().applyArmPose(model.rightArmPose, model, entity, HumanoidArm.RIGHT);
    }

    @Inject(method = "poseLeftArm", at = @At("TAIL"))
    private void ultimaratio$applyLeftArmPose(LivingEntity entity, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        ArmPoseCallback.APPLY.invoker().applyArmPose(model.leftArmPose, model, entity, HumanoidArm.LEFT);
    }
}
