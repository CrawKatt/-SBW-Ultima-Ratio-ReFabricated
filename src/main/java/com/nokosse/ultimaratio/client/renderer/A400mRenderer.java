package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.atsuishio.superbwarfare.client.renderer.entity.GeoVehicleRenderer;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.entity.A400mEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;


/** The vehicles in the hold draw themselves: they ride the plane. SBW's Ac130hRenderer surfaces, plus ailerons and the A400M's counter-rotating propellers. */
public class A400mRenderer extends GeoVehicleRenderer<A400mEntity> {
    public A400mRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void transformCustomModelPart(A400mEntity entity, VehicleModelInstance instance, PoseStack poseStack,
                                         float entityYaw, float partialTicks) {
        super.transformCustomModelPart(entity, instance, poseStack, entityYaw, partialTicks);
        if (entity.isWreck()) {
            return;
        }

        float left = Mth.lerp(partialTicks, entity.getFlap2LRotO(), entity.getFlap2LRot());
        float right = Mth.lerp(partialTicks, entity.getFlap2RRotO(), entity.getFlap2RRot());
        // flap2 = pitch +- roll (SBW engine): elevators and inboard flaps take the pitch half, the ailerons the roll half.
        this.rotateX(instance, "move_tailWingHL", (left + right) / 2);
        this.rotateX(instance, "move_tailWingHR", (left + right) / 2);
        this.rotateX(instance, "move_flapL", (left + right) / 2);
        this.rotateX(instance, "move_flapR", (left + right) / 2);
        this.rotateX(instance, "move_aileronL", (left - right) / 2);
        this.rotateX(instance, "move_aileronR", (right - left) / 2);

        BoneState rudder = instance.getBone("move_tailWingV");
        if (rudder != null && rudder.rotation != null) {
            float yaw = Mth.clamp(Mth.lerp(partialTicks, entity.getFlap3RotO(), entity.getFlap3Rot()), -20F, 20F);
            rudder.rotation.set(rudder.definition().bindRotation());
            rudder.rotation.rotateY(yaw * Mth.DEG_TO_RAD);
        }

        // "Down between engines": each wing's pair turns in opposite directions, mirrored left/right (1, 4 vs 2, 3).
        float spin = Mth.lerp(partialTicks, entity.getPropellerRotO(), entity.getPropellerRot());
        this.spin(instance, "move_prop1", spin);
        this.spin(instance, "move_prop2", -spin);
        this.spin(instance, "move_prop3", -spin);
        this.spin(instance, "move_prop4", spin);
    }

    private void spin(VehicleModelInstance instance, String name, float radians) {
        BoneState bone = instance.getBone(name);
        if (bone != null && bone.rotation != null) {
            bone.rotation.set(bone.definition().bindRotation());
            bone.rotation.rotateZ(radians);
        }
    }

    private void rotateX(VehicleModelInstance instance, String name, float degrees) {
        BoneState bone = instance.getBone(name);
        if (bone != null && bone.rotation != null) {
            bone.rotation.set(bone.definition().bindRotation());
            bone.rotation.rotateX(degrees * Mth.DEG_TO_RAD);
        }
    }
}
