package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.mojang.math.Axis;
import com.nokosse.ultimaratio.UltimaRatio;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A passenger on a seat with "Pose": "Lie" (a stretcher, VBMR SAN) is drawn lying on his back. The seat position is
 * his feet; the model, straightened by HumanoidLieMixin, is tipped backwards about them, so the head goes opposite to
 * the way the seat faces (its Orientation).
 */
@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, value = Dist.CLIENT)
public class LieSeatClient {
    public static boolean isLying(LivingEntity entity) {
        if (!(entity.getVehicle() instanceof VehicleEntity vehicle)) return false;
        int index = vehicle.getSeatIndex(entity);
        var seats = vehicle.computed().seats();
        return index >= 0 && index < seats.size() && "Lie".equals(seats.get(index).pose);
    }

    @SubscribeEvent
    public static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        if (!isLying(entity)) return;
        // same body yaw as LivingEntityRenderer; +90 deg about the body's right-hand axis lays the head behind the feet, face up
        float yaw = Mth.rotLerp(event.getPartialTick(), entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
        var pose = event.getPoseStack();
        pose.pushPose();
        pose.mulPose(Axis.of(new org.joml.Vector3f(-Mth.cos(yaw), 0.0F, -Mth.sin(yaw))).rotationDegrees(90.0F));
    }

    @SubscribeEvent
    public static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        if (isLying(event.getEntity())) {
            event.getPoseStack().popPose();
        }
    }
}
