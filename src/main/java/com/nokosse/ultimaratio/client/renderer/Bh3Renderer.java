package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.atsuishio.superbwarfare.client.renderer.entity.GeoVehicleRenderer;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.entity.Bh3Entity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/**
 * SBW's vehicle renderer (reads poly_mesh, unlike the GeckoLib one SBW drones use), tilted like SBW's DroneRenderer:
 * a drone's xRot is the camera pitch, its body pitch is separate.
 */
public class Bh3Renderer extends GeoVehicleRenderer<Bh3Entity> {
    public Bh3Renderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.1F;
    }

    @Override
    public void rotateVehicleAxis(Bh3Entity entity, PoseStack poseStack, float entityYaw, float partialTicks) {
        float h = (float) entity.getRotateOffsetHeight();
        poseStack.rotateAround(Axis.YP.rotationDegrees(180 - entity.getYaw(partialTicks)), 0, h, 0);
        poseStack.rotateAround(Axis.XP.rotationDegrees(-entity.getBodyPitch(partialTicks)), 0, h, 0);
        poseStack.rotateAround(Axis.ZP.rotationDegrees(-entity.getRoll(partialTicks)), 0, h, 0);
    }

    @Override
    public void transformCustomModelPart(Bh3Entity entity, VehicleModelInstance instance, PoseStack poseStack,
                                         float entityYaw, float partialTicks) {
        super.transformCustomModelPart(entity, instance, poseStack, entityYaw, partialTicks);
        if (!entity.engineRunning()) return;
        BoneState propeller = instance.getBone("move_propeller");
        if (propeller != null && propeller.rotation != null) propeller.rotation.rotateY(spin(100F));
        BoneState tail = instance.getBone("move_tailPropeller");
        if (tail != null && tail.rotation != null) tail.rotation.rotateX(spin(25F));
    }

    private static float spin(float rate) {
        return (float) Math.toRadians((System.currentTimeMillis() % 36000000L) / 12F * rate);
    }

    /** Client only: how far the camera is from the drone (the engine sound fades out by HEARING_RANGE). */
    public static double cameraDistance(Bh3Entity entity) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(entity.position());
    }
}
