package com.nokosse.ultimaratio.client;

import com.nokosse.ultimaratio.init.ModEntities;
import net.minecraft.client.CameraType;
import com.atsuishio.superbwarfare.client.screens.AbstractVehicleContainerScreen;
import com.nokosse.ultimaratio.entity.VabSanEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.Optional;
import net.minecraft.world.entity.LivingEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.nokosse.ultimaratio.client.event.RenderLivingCallback;
import com.nokosse.ultimaratio.mixin.ContainerScreenAccessor;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;

public class VabPClientEvents {
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> onClientTick());
        RenderLivingCallback.PRE.register(VabPClientEvents::onRenderPre);
        RenderLivingCallback.POST.register(VabPClientEvents::onRenderPost);
        ScreenEvents.AFTER_INIT.register((client, opened, width, height) ->
                ScreenEvents.afterRender(opened).register(VabPClientEvents::onScreenRender));
    }

    /** Seats 0 driver, 1 gunner; 2+ are the bench seats, the cabin interior is not modelled so no first person there. */
    private static final int FIRST_BENCH_SEAT = 2;

    private static void onClientTick() {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof com.nokosse.ultimaratio.entity.VbmrEntity vab
                && isVab(vab) && vab.getSeatIndex(mc.player) >= FIRST_BENCH_SEAT
                && mc.options.getCameraType().isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    /** Driver model drawn lower (head stuck out of the roof); seat and first person camera are unchanged. */
    private static final float DRIVER_MODEL_DROP = 0.12F;

    private static boolean isVab(com.nokosse.ultimaratio.entity.VbmrEntity vab) {
        return vab.getType() == ModEntities.VAB_P || vab.getType() == ModEntities.VAB_SAN;
    }

    private static boolean isVabDriver(LivingEntity e) {
        return e.getVehicle() instanceof com.nokosse.ultimaratio.entity.VbmrEntity vab
                && isVab(vab) && vab.getSeatIndex(e) == 0;
    }

    private static boolean onRenderPre(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, PoseStack poseStack, float partialTick) {
        if (isVabDriver(entity)) {
            poseStack.pushPose();
            poseStack.translate(0, -DRIVER_MODEL_DROP, 0);
        }
        return false;
    }

    private static void onRenderPost(LivingEntity entity, LivingEntityRenderer<?, ?> renderer, PoseStack poseStack, float partialTick) {
        if (isVabDriver(entity)) {
            poseStack.popPose();
        }
    }

    /** VAB-SAN trunk screen: a small "i" box left of the inventory, its tooltip explains the medical kit rule. */
    private static void onScreenRender(Screen opened, GuiGraphics g, int mouseX, int mouseY, float tickDelta) {
        if (!(opened instanceof AbstractVehicleContainerScreen<?> screen) || !(screen.getMenu().getVehicle() instanceof VabSanEntity)) {
            return;
        }
        int x = ((ContainerScreenAccessor) screen).ultimaratio$leftPos() - 16;
        int y = ((ContainerScreenAccessor) screen).ultimaratio$topPos() + 4;
        var font = Minecraft.getInstance().font;
        boolean hover = mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 12;
        g.fill(x, y, x + 12, y + 12, 0xFF000000);
        g.fill(x + 1, y + 1, x + 11, y + 11, hover ? 0xFF5577DD : 0xFF3355AA);
        g.drawCenteredString(font, "i", x + 6, y + 2, 0xFFFFFF);
        if (hover) {
            g.renderTooltip(font, java.util.List.of(
                    Component.translatable("gui.ultimaratio.vab_san.info.title").withStyle(net.minecraft.ChatFormatting.AQUA),
                    Component.translatable("gui.ultimaratio.vab_san.info.1"),
                    Component.translatable("gui.ultimaratio.vab_san.info.2").withStyle(net.minecraft.ChatFormatting.GRAY)),
                    Optional.empty(), mouseX, mouseY);
        }
    }
}
