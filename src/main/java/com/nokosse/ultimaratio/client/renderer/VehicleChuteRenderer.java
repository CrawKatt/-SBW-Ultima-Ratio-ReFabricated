package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.curio.ParachuteModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.entity.VehicleChuteEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.NotNull;

/** A cluster of three SBW canopies over the para-dropped vehicle, like a heavy-drop platform's. */
public class VehicleChuteRenderer extends EntityRenderer<VehicleChuteEntity> {
    private static final ResourceLocation CANOPY = new ResourceLocation("superbwarfare", "textures/curio/parachute.png");
    /** Canopy scale (SBW draws it at 0.5 over a player); gap between the risers' ends and the vehicle roof. */
    private static final float SCALE = 2.5F, GAP = 0.2F;
    /** SBW's model: its lowest point (riser ends) is 21.5 px above its origin once flipped, and its origin sits
     * 1.5 model units above where it is placed (the mob transform's translate). */
    private static final float LOWEST = 21.5F / 16F, MOB_LIFT = 1.5F;
    private final ParachuteModel canopy;

    public VehicleChuteRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.canopy = new ParachuteModel(context.bakeLayer(ParachuteModel.Companion.getLAYER_LOCATION()));
    }

    @Override
    public boolean shouldRender(@NotNull VehicleChuteEntity chute, @NotNull net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return true; // small entity box under big canopies: never cull them away
    }

    @Override
    public void render(@NotNull VehicleChuteEntity chute, float yaw, float partialTicks, @NotNull PoseStack pose,
                       @NotNull MultiBufferSource buffer, int light) {
        Entity v = chute.vehicle();
        if (v == null || chute.isLanded() || chute.tickCount + partialTicks < VehicleChuteEntity.CANOPY_OPENS) {
            return;
        }
        // hang on the vehicle as the client sees it, not on our own (lagging) position
        double dx = Mth.lerp(partialTicks, v.xo, v.getX()) - Mth.lerp(partialTicks, chute.xo, chute.getX());
        double dy = Mth.lerp(partialTicks, v.yo, v.getY()) + v.getBbHeight() - Mth.lerp(partialTicks, chute.yo, chute.getY());
        double dz = Mth.lerp(partialTicks, v.zo, v.getZ()) - Mth.lerp(partialTicks, chute.zo, chute.getZ());
        // opening: the canopies grow over the first second
        float open = Mth.clamp((chute.tickCount + partialTicks - VehicleChuteEntity.CANOPY_OPENS) / 20F, 0.2F, 1F);
        float s = SCALE * open;
        for (int i = -1; i <= 1; i++) {
            pose.pushPose();
            pose.translate(dx, dy, dz);
            pose.mulPose(Axis.YP.rotationDegrees(-v.getViewYRot(partialTicks)));
            pose.mulPose(Axis.ZP.rotationDegrees(i * 22F)); // the three spread out from the riser point
            // same transform as AirdropCrateRenderer, scaled, placed so the riser ends hang GAP above the roof
            pose.translate(0, GAP - (MOB_LIFT + LOWEST) * s, 0);
            pose.scale(s, s, s);
            pose.mulPose(Axis.XP.rotationDegrees(180));
            pose.translate(0, -1.5, 0);
            this.canopy.renderToBuffer(pose, buffer.getBuffer(RenderType.armorCutoutNoCull(CANOPY)), light,
                    OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
            pose.popPose();
        }
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull VehicleChuteEntity chute) {
        return CANOPY;
    }
}
