package com.nokosse.ultimaratio.client;

import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.init.ModEntities;
import net.minecraft.client.CameraType;
import com.atsuishio.superbwarfare.client.screens.AbstractVehicleContainerScreen;
import com.nokosse.ultimaratio.entity.VabSanEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.Optional;
import net.minecraftforge.client.event.ScreenEvent;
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
                && isVab(vab) && vab.getSeatIndex(mc.player) >= FIRST_BENCH_SEAT
                && mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    /** Driver model drawn lower (head stuck out of the roof); seat and first person camera are unchanged. */
    private static final float DRIVER_MODEL_DROP = 0.12F;

    private static boolean isVab(com.nokosse.ultimaratio.entity.VbmrEntity vab) {
        return vab.getType() == ModEntities.VAB_P.get() || vab.getType() == ModEntities.VAB_SAN.get();
    }

    private static boolean isVabDriver(LivingEntity e) {
        return e.getVehicle() instanceof com.nokosse.ultimaratio.entity.VbmrEntity vab
                && isVab(vab) && vab.getSeatIndex(e) == 0;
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

    /** VAB-SAN trunk screen: a small "i" box left of the inventory, its tooltip explains the medical kit rule. */
    @SubscribeEvent
    public static void onScreenRender(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractVehicleContainerScreen<?> screen) || !(screen.getMenu().getVehicle() instanceof VabSanEntity)) {
            return;
        }
        int x = screen.getGuiLeft() - 16;
        int y = screen.getGuiTop() + 4;
        var g = event.getGuiGraphics();
        var font = Minecraft.getInstance().font;
        boolean hover = event.getMouseX() >= x && event.getMouseX() < x + 12 && event.getMouseY() >= y && event.getMouseY() < y + 12;
        g.fill(x, y, x + 12, y + 12, 0xFF000000);
        g.fill(x + 1, y + 1, x + 11, y + 11, hover ? 0xFF5577DD : 0xFF3355AA);
        g.drawCenteredString(font, "i", x + 6, y + 2, 0xFFFFFF);
        if (hover) {
            g.renderTooltip(font, java.util.List.of(
                    Component.translatable("gui.ultimaratio.vab_san.info.title").withStyle(net.minecraft.ChatFormatting.AQUA),
                    Component.translatable("gui.ultimaratio.vab_san.info.1"),
                    Component.translatable("gui.ultimaratio.vab_san.info.2").withStyle(net.minecraft.ChatFormatting.GRAY)),
                    Optional.empty(), event.getMouseX(), event.getMouseY());
        }
    }
}
