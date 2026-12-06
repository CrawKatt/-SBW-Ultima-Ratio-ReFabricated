package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.resource.model.ItemModelReloadListener;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.BedrockModelRenderTypes;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.BakedBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BakedModelInstance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.init.ModBlocks;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * The GO12 item in the hand (and on the ground, in frames): the radar with its tripod folded (go12_fold.geo.json),
 * with the deployed radar's texture. The inventory keeps the flat icon (models/item/go12_gui.json).
 */
public final class Go12ItemClient {
    private static final ResourceLocation MODEL =
            new ResourceLocation("ultimaratio", "models/bedrock/item/go12_fold.geo.json");
    private static final ResourceLocation GUI_MODEL = new ResourceLocation("ultimaratio", "item/go12_gui");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("ultimaratio", "textures/bedrock/vehicle/go12.png");
    /** Life size (the folded set is about 1.65 blocks tall), centred on its middle (13 px up); models/item/go12.json scales per view. */
    private static final float SCALE = 1F, MIDDLE = 13F / 16F;

    private static BlockEntityWithoutLevelRenderer renderer;
    private static BakedBedrockModel baked;
    private static BakedModelInstance instance;

    public static void register() {
        ModelLoadingPlugin.register(context -> context.addModels(GUI_MODEL));
        BuiltinItemRendererRegistry.INSTANCE.register(ModBlocks.GO12_ITEM, (stack, context, poseStack, buffer, light, overlay) -> {
            if (context == ItemDisplayContext.GUI) {
                Minecraft mc = Minecraft.getInstance();
                poseStack.pushPose();
                poseStack.translate(0.5F, 0.5F, 0.5F); // undo the centring ItemRenderer already did for go12.json
                mc.getItemRenderer().render(stack, context, false, poseStack, buffer, light, overlay,
                        mc.getModelManager().getModel(GUI_MODEL));
                poseStack.popPose();
                return;
            }
            renderer().renderByItem(stack, context, poseStack, buffer, light, overlay);
        });
    }

    /** Built on first use: the renderer needs the client's block entity dispatcher and model set, which exist by then. */
    public static BlockEntityWithoutLevelRenderer renderer() {
        if (renderer == null) {
            renderer = new BlockEntityWithoutLevelRenderer(
                    Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()) {
                @Override
                public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                                         MultiBufferSource buffer, int light, int overlay) {
                    BakedBedrockModel model = ItemModelReloadListener.INSTANCE.getModel(MODEL);
                    if (model == null) return;
                    if (model != baked) { // first use, or the resources were reloaded
                        baked = model;
                        instance = model.createInstance();
                    }
                    poseStack.pushPose();
                    poseStack.translate(0.5F, 0.5F, 0.5F);
                    poseStack.scale(SCALE, SCALE, SCALE);
                    poseStack.translate(0, -MIDDLE, 0);
                    instance.renderToBuffer(poseStack, buffer, RenderType.entityCutout(TEXTURE),
                            BedrockModelRenderTypes.polyMeshCutout(TEXTURE), light, OverlayTexture.NO_OVERLAY);
                    poseStack.popPose();
                }
            };
        }
        return renderer;
    }

    private Go12ItemClient() {
    }
}
