package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.entity.VehicleModelInstance;
import com.atsuishio.superbwarfare.client.renderer.entity.GeoVehicleRenderer;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.entity.Go12Entity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** The GO12 on its tripod: the antenna (move_rolling) turns while the radar runs. */
public class Go12Renderer extends GeoVehicleRenderer<Go12Entity> {
    public Go12Renderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void transformCustomModelPart(Go12Entity entity, VehicleModelInstance instance, PoseStack poseStack,
                                         float entityYaw, float partialTicks) {
        super.transformCustomModelPart(entity, instance, poseStack, entityYaw, partialTicks);
        BoneState antenna = instance.getBone("move_rolling");
        if (antenna != null && antenna.rotation != null && entity.isRunning()) {
            antenna.rotation.rotateY((float) Math.toRadians(-360.0 * (entity.tickCount + partialTicks) / Go12Entity.CYCLE_TICKS));
        }
    }
}
