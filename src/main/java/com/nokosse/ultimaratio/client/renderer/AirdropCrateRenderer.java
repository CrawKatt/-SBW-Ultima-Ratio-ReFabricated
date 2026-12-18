package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.curio.ParachuteModel;
import com.atsuishio.superbwarfare.resource.model.ProjectileModelReloadListener;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BakedModelInstance;
import com.atsuishio.superbwarfare.client.renderer.special.OBBRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Quaterniond;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.entity.AirdropCrateEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;

/** The airdrop crate model (Blockbench, 2 blocks wide, drawn at its own size), with SBW's parachute canopy over it once it has opened (drawn like SBW does for mobs). */
public class AirdropCrateRenderer extends EntityRenderer<AirdropCrateEntity> {
    private static final ResourceLocation CANOPY = new ResourceLocation("superbwarfare", "textures/curio/parachute.png");
    private static final ResourceLocation MODEL = new ResourceLocation("ultimaratio", "models/bedrock/projectile/airdrop_crate.geo.json");
    private static final ResourceLocation TEXTURE = new ResourceLocation("ultimaratio", "textures/bedrock/projectile/airdrop_crate.png");
    /** Canopy scale, and the crate's height: the riser ends (21.5 px up the flipped model, its origin 1.5 above where it
     * is placed, as in VehicleChuteRenderer) land on its top. */
    private static final float CANOPY_SCALE = 1.5F, CRATE_TOP = 37F / 16F;
    private static final double HALF_HEIGHT = 37 / 32D;
    private final ParachuteModel canopy;
    private BakedModelInstance crate;

    public AirdropCrateRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.canopy = new ParachuteModel(context.bakeLayer(ParachuteModel.Companion.getLAYER_LOCATION()));
        this.shadowRadius = 1F;
    }

    @Override
    public void render(@NotNull AirdropCrateEntity entity, float yaw, float partialTicks, @NotNull PoseStack pose,
                       @NotNull MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (this.crate == null) {
            var baked = ProjectileModelReloadListener.INSTANCE.getModel(MODEL);
            if (baked != null) this.crate = baked.createInstance();
        }
        if (this.crate != null) {
            this.crate.renderToBuffer(pose, buffer.getBuffer(RenderType.entityCutout(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        }
        if (this.entityRenderDispatcher.shouldRenderHitBoxes()) {
            // the real hitbox: a box turned with the crate (the vanilla one around it can only be axis-aligned)
            OBBRenderer.INSTANCE.renderOBB(pose, buffer.getBuffer(RenderType.lines()), 0, HALF_HEIGHT, 0,
                    new Quaterniond().rotateY(0), 1, HALF_HEIGHT, 1, 0F, 1F, 0F, 1F);
        }
        if (!entity.isLanded() && entity.tickCount + partialTicks >= AirdropCrateEntity.CANOPY_OPENS) {
            pose.translate(0, CRATE_TOP - (1.5F + 21.5F / 16F) * CANOPY_SCALE, 0);
            pose.scale(CANOPY_SCALE, CANOPY_SCALE, CANOPY_SCALE);
            pose.mulPose(Axis.XP.rotationDegrees(180));
            pose.translate(0, -1.5, 0);
            this.canopy.renderToBuffer(pose, buffer.getBuffer(RenderType.armorCutoutNoCull(CANOPY)), light,
                    OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        }
        pose.popPose();
        super.render(entity, yaw, partialTicks, pose, buffer, light);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull AirdropCrateEntity entity) {
        return TEXTURE;
    }
}
