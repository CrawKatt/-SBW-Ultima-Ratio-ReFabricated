package com.nokosse.ultimaratio.client.renderer;

import com.atsuishio.superbwarfare.client.model.curio.ParachuteModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.entity.AirdropCrateEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.NotNull;

/** Vanilla chest, with SBW's parachute canopy over it once it has opened (drawn like SBW does for mobs). */
public class AirdropCrateRenderer extends EntityRenderer<AirdropCrateEntity> {
    private static final ResourceLocation CANOPY = new ResourceLocation("superbwarfare", "textures/curio/parachute.png");
    private final ParachuteModel canopy;

    public AirdropCrateRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.canopy = new ParachuteModel(context.bakeLayer(ParachuteModel.Companion.getLAYER_LOCATION()));
        this.shadowRadius = 0.5F;
    }

    @Override
    public void render(@NotNull AirdropCrateEntity crate, float yaw, float partialTicks, @NotNull PoseStack pose,
                       @NotNull MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.pushPose();
        pose.translate(-0.5, 0, -0.5);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.CHEST.defaultBlockState(), pose, buffer, light,
                OverlayTexture.NO_OVERLAY);
        pose.popPose();
        if (!crate.isLanded() && crate.tickCount + partialTicks >= AirdropCrateEntity.CANOPY_OPENS) {
            // SBW's mob transform (half scale, flipped, 1.5 up) sits it on a 1.8 block body; the chest is half as tall
            pose.translate(0, -0.5, 0);
            pose.scale(0.5F, 0.5F, 0.5F);
            pose.mulPose(Axis.XP.rotationDegrees(180));
            pose.translate(0, -1.5, 0);
            this.canopy.renderToBuffer(pose, buffer.getBuffer(RenderType.armorCutoutNoCull(CANOPY)), light,
                    OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
        }
        pose.popPose();
        super.render(crate, yaw, partialTicks, pose, buffer, light);
    }

    @Override
    public @NotNull ResourceLocation getTextureLocation(@NotNull AirdropCrateEntity crate) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
