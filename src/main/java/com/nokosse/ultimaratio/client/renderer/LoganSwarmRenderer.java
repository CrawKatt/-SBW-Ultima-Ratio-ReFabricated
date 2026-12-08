package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.entity.LoganSwarmEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Logan swarm: wheels and steering wheel like the Logan, the Giraffe 1X spins while the radar is on, and the camera
 * follows the passenger weapon station. The camera bones keep the static yaw the model gives them, so SBW's
 * passengerWeaponStationYaw/Pitch (which overwrite the rotation) are done here on top of it.
 */
public class LoganSwarmRenderer extends TruckRenderer<LoganSwarmEntity> {
    public LoganSwarmRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void transformCustomModelPart(LoganSwarmEntity entity, VehicleModelInstance instance, PoseStack poseStack,
                                         float entityYaw, float partialTicks) {
        super.transformCustomModelPart(entity, instance, poseStack, entityYaw, partialTicks);
        this.driveTruck(entity, instance, partialTicks, 1F, 1F);

        BoneState radar = instance.getBone("radar");
        if (radar != null && radar.rotation != null) {
            radar.rotation.set(radar.definition().bindRotation());
            radar.rotation.rotateY(entity.getRadarDishYawRad(partialTicks));
        }

        BoneState yawBone = instance.getBone("move_cam_right_left");
        BoneState pitchBone = instance.getBone("move_cap_up_down");
        if (yawBone == null || yawBone.rotation == null || pitchBone == null || pitchBone.rotation == null) {
            return;
        }
        // same angles as SBW's passengerWeaponStationYaw / Pitch
        float yaw = Mth.lerp(partialTicks, entity.getGunYRotO(), entity.getGunYRot()) * Mth.DEG_TO_RAD;
        float pitch = Mth.clamp(-Mth.lerp(partialTicks, entity.getGunXRotO(), entity.getGunXRot()),
                entity.getPassengerWeaponMinPitch(), entity.getPassengerWeaponMaxPitch()) * Mth.DEG_TO_RAD;
        Quaternionf bind = new Quaternionf(yawBone.definition().bindRotation());
        yawBone.rotation.set(bind).rotateY(yaw);
        // pitch about the vehicle's sideways axis, seen from inside the turned yaw bone
        Vector3f side = new Quaternionf(bind).conjugate().transform(new Vector3f(1, 0, 0));
        pitchBone.rotation.set(pitchBone.definition().bindRotation()).rotateAxis(pitch, side);
    }
}
