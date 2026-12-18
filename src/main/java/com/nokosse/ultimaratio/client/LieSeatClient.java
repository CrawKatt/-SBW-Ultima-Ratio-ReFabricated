package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.client.event.RenderLivingCallback;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

/**
 * A passenger on a seat with "Pose": "Lie" (a stretcher, VBMR SAN) is drawn lying on his back. The seat position is
 * his feet; the model, straightened by HumanoidLieMixin, is tipped backwards about them, so the head goes opposite to
 * the way the seat faces (its Orientation).
 */
public class LieSeatClient {
    public static void register() {
        RenderLivingCallback.PRE.register(LieSeatClient::onRenderPre);
        RenderLivingCallback.POST.register(LieSeatClient::onRenderPost);
    }

    public static boolean isLying(LivingEntity entity) {
        if (!(entity.getVehicle() instanceof VehicleEntity vehicle)) return false;
        int index = vehicle.getSeatIndex(entity);
        var seats = vehicle.computed().seats();
        return index >= 0 && index < seats.size() && "Lie".equals(seats.get(index).pose);
    }

    private static boolean onRenderPre(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, PoseStack pose, float partialTick) {
        if (!isLying(entity)) return false;
        // same body yaw as LivingEntityRenderer; +90 deg about the body's right-hand axis lays the head behind the feet, face up
        float yaw = Mth.rotLerp(partialTick, entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
        pose.pushPose();
        pose.mulPose(Axis.of(new org.joml.Vector3f(-Mth.cos(yaw), 0.0F, -Mth.sin(yaw))).rotationDegrees(90.0F));
        return false;
    }

    private static void onRenderPost(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, PoseStack pose, float partialTick) {
        if (isLying(entity)) {
            pose.popPose();
        }
    }
}
