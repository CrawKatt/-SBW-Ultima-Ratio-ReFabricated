package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.resource.model.ProjectileModelReloadListener;
import com.github.mcmodderanchor.simplebedrockmodel.v1.client.renderer.BedrockModelRenderTypes;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.BakedBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BakedModelInstance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.entity.projectile.M51MissileEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import com.nokosse.ultimaratio.client.event.ArmPoseCallback;
import com.nokosse.ultimaratio.init.ModBlocks;
import fuzs.extensibleenums.api.v2.core.EnumAppender;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;

/** Client side of the M51 item: it is drawn with the missile's own model, and carried in both arms. */
public final class M51ItemClient {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("ultimaratio", "textures/bedrock/projectile/m51_missile.png");
    /** The model is 9.7 blocks long; this brings it to 0.87 and the display transforms of the item model scale it from there. */
    private static final float SCALE = 0.09F;
    /** Distance from the model's tail (its origin) to its middle, in blocks. */
    private static final float HALF_LENGTH = 4.84F;

    /**
     * Both arms straight up, the missile lying across the hands above the head. The vanilla crouch (see M51ClientEvents)
     * adds 0.4 to each arm after the pose, so this is that much short of the -3.05 wanted.
     */
    /** Added to HumanoidModel.ArmPose by META-INF/enumextensions.json (two-handed, this transform). */
    public static final HumanoidModel.ArmPose CARRY;

    static {
        EnumAppender.create(HumanoidModel.ArmPose.class, boolean.class)
                .addEnumConstant("ULTIMARATIO_M51", true)
                .applyTo(HumanoidModel.class);
        CARRY = HumanoidModel.ArmPose.valueOf("ULTIMARATIO_M51");
    }

    private static void poseCarry(HumanoidModel<?> model) {
        model.rightArm.xRot = -3.45F;
        model.leftArm.xRot = -3.45F;
        model.rightArm.yRot = 0;
        model.leftArm.yRot = 0;
        model.rightArm.zRot = 0;
        model.leftArm.zRot = 0;
    }

    private static final ResourceLocation GO12_GUI_MODEL = ResourceLocation.fromNamespaceAndPath("ultimaratio", "item/go12_gui");

    private static BlockEntityWithoutLevelRenderer renderer;
    private static BakedBedrockModel baked;
    private static BakedModelInstance instance;

    /** Draws the missile in its own coordinates (nose on -z, tail at the origin), at the pose stack's current place. */
    public static void draw(PoseStack poseStack, MultiBufferSource buffer, int light) {
        BakedBedrockModel model = ProjectileModelReloadListener.INSTANCE.getModel(M51MissileEntity.MODEL_FILE);
        if (model == null) {
            return;
        }
        if (model != baked) { // first use, or the resources were reloaded
            baked = model;
            instance = model.createInstance();
            var flare = instance.getBone("flare");
            if (flare != null) {
                flare.visible = false; // the motor plume belongs to the flying missile
            }
        }
        instance.renderToBuffer(poseStack, buffer, RenderType.entityCutout(TEXTURE),
                BedrockModelRenderTypes.polyMeshCutout(TEXTURE), light, OverlayTexture.NO_OVERLAY);
    }

    /** Built on first use: the renderer needs the client's block entity dispatcher and model set, which exist by then. */
    public static BlockEntityWithoutLevelRenderer renderer() {
        if (renderer == null) {
            renderer = new BlockEntityWithoutLevelRenderer(
                    Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()) {
                @Override
                public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                                         MultiBufferSource buffer, int light, int overlay) {
                    if (context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
                        return; // M51CarryLayer draws it there, fixed to the body instead of following the hands
                    }
                    poseStack.pushPose();
                    poseStack.translate(0.5F, 0.5F, 0.5F);
                    poseStack.scale(SCALE, SCALE, SCALE);
                    poseStack.mulPose(Axis.XP.rotationDegrees(-90)); // nose up
                    poseStack.translate(0, 0, -HALF_LENGTH);
                    poseStack.mulPose(Axis.YP.rotationDegrees(180)); // the same turn the flying missile gets
                    draw(poseStack, buffer, light);
                    poseStack.popPose();
                }
            };
        }
        return renderer;
    }

    /** In the hand: the missile carried across both arms; the GO12 folded (Go12ItemClient). */
    public static void registerItems() {
        BuiltinItemRendererRegistry.INSTANCE.register(ModBlocks.M51_ITEM, (stack, context, poseStack, buffer, light, overlay) ->
                renderer().renderByItem(stack, context, poseStack, buffer, light, overlay));
        ArmPoseCallback.GET.register((entity, hand, stack) -> stack.is(ModBlocks.M51_ITEM) ? CARRY : null);
        ArmPoseCallback.APPLY.register((pose, model, entity, arm) -> {
            if (pose == CARRY) {
                poseCarry(model);
            }
        });
        ModelLoadingPlugin.register(context -> context.addModels(GO12_GUI_MODEL));
        BuiltinItemRendererRegistry.INSTANCE.register(ModBlocks.GO12_ITEM, (stack, context, poseStack, buffer, light, overlay) -> {
            if (context == ItemDisplayContext.GUI) {
                Minecraft mc = Minecraft.getInstance();
                poseStack.pushPose();
                poseStack.translate(0.5F, 0.5F, 0.5F);
                mc.getItemRenderer().render(stack, context, false, poseStack, buffer, light, overlay,
                        mc.getModelManager().getModel(GO12_GUI_MODEL));
                poseStack.popPose();
                return;
            }
            Go12ItemClient.renderer().renderByItem(stack, context, poseStack, buffer, light, overlay);
        });
    }

    private M51ItemClient() {
    }
}
