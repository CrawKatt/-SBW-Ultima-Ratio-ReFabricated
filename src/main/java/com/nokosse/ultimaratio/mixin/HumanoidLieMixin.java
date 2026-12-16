package com.nokosse.ultimaratio.mixin;

import com.nokosse.ultimaratio.client.LieSeatClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Seat pose "Lie" (added next to SBW's Pilot/Stand/...): legs and arms straight along the body, as in a bed, instead of
 * the riding pose. LieSeatClient tips the whole model onto its back.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidLieMixin {
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftLeg;
    @Shadow @Final public ModelPart rightLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void ultimaratio$lie(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                                 float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!LieSeatClient.isLying(entity)) return;
        for (ModelPart part : new ModelPart[]{this.leftLeg, this.rightLeg, this.leftArm, this.rightArm}) {
            part.xRot = 0.0F;
            part.yRot = 0.0F;
            part.zRot = 0.0F;
        }
    }
}
