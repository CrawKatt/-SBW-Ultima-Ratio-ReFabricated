package com.nokosse.ultimaratio.client.renderer;

import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.BakedBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BoneState;
import com.atsuishio.superbwarfare.resource.model.BlockModelReloadListener;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.block.Gf300Block;
import com.nokosse.ultimaratio.block.entity.Gf300BlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Draws the GF300, the GM400 and the Giraffe 1X. The turning bone must be "rolling": SBW's block baker keeps only that and move_* bones. */
public class Gf300BlockEntityRenderer implements BlockEntityRenderer<Gf300BlockEntity> {
    private final ResourceLocation TEXTURE, MODEL;

    public Gf300BlockEntityRenderer(String name) {
        this.TEXTURE = ResourceLocation.fromNamespaceAndPath(UltimaRatio.MODID, "textures/bedrock/block/" + name + ".png");
        this.MODEL = ResourceLocation.fromNamespaceAndPath(UltimaRatio.MODID, "models/bedrock/block/" + name + ".geo.json");
    }

    @Override
    public void render(Gf300BlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
        BlockState state = be.getBlockState();
        if (be.getLevel() == null || !Gf300Block.isController(state)) return;

        BakedBedrockModel model = BlockModelReloadListener.INSTANCE.getModel(MODEL);
        if (model == null) return;
        if (be.modelInstance == null || be.modelInstance.baseModel() != model) be.modelInstance = model.createInstance();
        var instance = be.modelInstance;

        boolean powered = state.getValue(Gf300Block.POWERED);
        instance.resetPose();
        BoneState rolling = instance.getBone("rolling");
        if (rolling != null && powered) {
            rolling.rotation.mul(Axis.YN.rotationDegrees((be.getTick() + partialTick) * be.degreesPerTick()));
        }

        // Giraffe 1X console: two screens on the same spot (geo screen1 / screen5), one shown at a time
        BoneState off = instance.getBone("move_screen_off"), on = instance.getBone("move_screen_on");
        if (off != null) off.visible = !powered;
        if (on != null) on.visible = powered;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(180f - state.getValue(Gf300Block.FACING).toYRot()));
        // the model's origin is at the middle of the template's footprint (GF300: between the 3rd and 4th cell of
        // the length, while the controller is the 4th)
        Gf300Block radar = (Gf300Block) state.getBlock();
        poseStack.translate(radar.sizeX / 2.0 - (radar.ctrlX + 0.5), 0.0, radar.sizeZ / 2.0 - (radar.ctrlZ + 0.5));

        instance.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityTranslucent(TEXTURE)), packedLight, packedOverlay);
        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    /** Le modele depasse largement la case du controleur : sans ca il disparait des que celle-ci quitte l'ecran. */
    @Override
    public AABB getRenderBoundingBox(Gf300BlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(8);
    }
}
