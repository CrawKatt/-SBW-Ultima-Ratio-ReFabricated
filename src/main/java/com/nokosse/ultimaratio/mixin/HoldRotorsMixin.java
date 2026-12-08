package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.atsuishio.superbwarfare.client.renderer.entity.GeoVehicleRenderer;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.entity.HoldVehicleEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A helicopter carried in the A400M hold is drawn without its rotors (the moving ones, SBW's move_propeller and
 * move_tailPropeller bones): hidden after the renderer has posed the model, shown again once it is drawn, since a
 * model instance may be shared with the real helicopters.
 */
@Mixin(value = GeoVehicleRenderer.class, remap = false)
public abstract class HoldRotorsMixin {
    @Unique
    private static final String[] ultimaratio$ROTORS = {"move_propeller", "move_tailPropeller"};
    @Unique
    private VehicleModelInstance ultimaratio$hidden;

    @Inject(method = "transformCustomModelPart", at = @At("TAIL"))
    private void ultimaratio$hideRotors(VehicleEntity entity, VehicleModelInstance instance, PoseStack poseStack,
                                        float entityYaw, float partialTicks, CallbackInfo ci) {
        if (entity.getVehicle() instanceof HoldVehicleEntity) {
            ultimaratio$show(instance, false);
            this.ultimaratio$hidden = instance;
        }
    }

    @Inject(method = {"render(Lcom/atsuishio/superbwarfare/entity/vehicle/base/VehicleEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            "render(Lcom/atsuishio/superbwarfare/entity/vehicle/base/VehicleEntity;FFLnet/minecraft/class_4587;Lnet/minecraft/class_4597;I)V"},
            at = @At("RETURN"))
    private void ultimaratio$restoreRotors(CallbackInfo ci) {
        if (this.ultimaratio$hidden != null) {
            ultimaratio$show(this.ultimaratio$hidden, true);
            this.ultimaratio$hidden = null;
        }
    }

    @Unique
    private static void ultimaratio$show(VehicleModelInstance instance, boolean visible) {
        for (String name : ultimaratio$ROTORS) {
            BoneState bone = instance.getBone(name);
            if (bone != null) {
                bone.visible = visible;
            }
        }
    }
}
