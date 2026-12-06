package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.entity.KeraxEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Renault Logan: wheels roll and the steering wheel turns. Unlike the Kerax its root is not turned 180°, so both signs are +1. */
public class LoganRenderer extends TruckRenderer<KeraxEntity> {
    public LoganRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void transformCustomModelPart(KeraxEntity entity, VehicleModelInstance instance, PoseStack poseStack,
                                         float entityYaw, float partialTicks) {
        super.transformCustomModelPart(entity, instance, poseStack, entityYaw, partialTicks);
        this.driveTruck(entity, instance, partialTicks, 1F, 1F);
    }
}
