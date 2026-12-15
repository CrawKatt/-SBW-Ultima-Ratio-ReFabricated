package com.nokosse.ultimaratio.client;

import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.init.ModEntities;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, value = Dist.CLIENT)
public class VabPClientEvents {
    /** Seats 0 driver, 1 gunner; 2+ are the bench seats, the cabin interior is not modelled so no first person there. */
    private static final int FIRST_BENCH_SEAT = 2;

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        var mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && mc.player != null && mc.player.getVehicle() instanceof com.nokosse.ultimaratio.entity.VbmrEntity vab
                && vab.getType() == ModEntities.VAB_P.get() && vab.getSeatIndex(mc.player) >= FIRST_BENCH_SEAT
                && mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    /** Driver model drawn lower (head stuck out of the roof); seat and first person camera are unchanged. */
    private static final float DRIVER_MODEL_DROP = 0.12F;

    private static boolean isVabDriver(LivingEntity e) {
        return e.getVehicle() instanceof com.nokosse.ultimaratio.entity.VbmrEntity vab
                && vab.getType() == ModEntities.VAB_P.get() && vab.getSeatIndex(e) == 0;
    }

    @SubscribeEvent
    public static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        if (isVabDriver(event.getEntity())) {
            event.getPoseStack().pushPose();
            event.getPoseStack().translate(0, -DRIVER_MODEL_DROP, 0);
        }
    }

    @SubscribeEvent
    public static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        if (isVabDriver(event.getEntity())) {
            event.getPoseStack().popPose();
        }
    }
}
