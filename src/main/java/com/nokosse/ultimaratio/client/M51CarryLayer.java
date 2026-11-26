package com.nokosse.ultimaratio.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.init.ModBlocks;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.client.resources.PlayerSkin;

/**
 * The M51 a player carries, drawn across the raised hands. It is fixed to the model, not to the hands: the hands sway
 * with the arm animation (idle bob, swing) and the missile must stay still.
 */
public class M51CarryLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** The model is 9.7 blocks long: 2.1 blocks across the shoulders, 0.44 thick between the hands. */
    private static final float SCALE = 0.22F;
    /** Where the missile's middle sits, in the player model's own pixels (y down, -z forward): on the hands, over the head. */
    private static final float HEIGHT = 8.5F, FORWARD = 1F;
    /** Distance from the missile model's tail (its origin) to its middle, in blocks. */
    private static final float HALF_LENGTH = 4.84F;

    public M51CarryLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!player.getMainHandItem().is(ModBlocks.M51_ITEM.get()) && !player.getOffhandItem().is(ModBlocks.M51_ITEM.get())) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0, -HEIGHT / 16, -FORWARD / 16);
        poseStack.scale(-1, -1, 1); // the renderer flipped the model upright for itself; the missile is not flipped
        poseStack.scale(SCALE, SCALE, SCALE);
        poseStack.mulPose(Axis.YP.rotationDegrees(90)); // nose across the shoulders
        poseStack.translate(0, 0, HALF_LENGTH);
        M51ItemClient.draw(poseStack, buffer, light);
        poseStack.popPose();
    }

    @EventBusSubscriber(modid = UltimaRatio.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Register {
        @SubscribeEvent
        public static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new M51CarryLayer(renderer));
                }
            }
        }
    }
}
