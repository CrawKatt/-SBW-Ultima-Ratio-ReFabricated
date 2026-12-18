package com.nokosse.ultimaratio.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.client.event.RenderLivingCallback;
import com.nokosse.ultimaratio.init.ModBlocks;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public class M51ClientEvents {
    public static void register() {
        RenderLivingCallback.PRE.register(M51ClientEvents::drawCrouched);
    }

    /**
     * Whoever carries an M51 is drawn crouching under it. Only the model is told: the player is not sneaking, so no
     * slowdown, no flying down in creative, and the server knows nothing of it.
     */
    private static boolean drawCrouched(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, PoseStack poseStack, float partialTick) {
        if (entity instanceof Player player && renderer.getModel() instanceof HumanoidModel<?> model
                && (player.getMainHandItem().is(ModBlocks.M51_ITEM) || player.getOffhandItem().is(ModBlocks.M51_ITEM))) {
            model.crouching = true;
        }
        return false;
    }
}
