package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.event.custom.ComputeCameraAnglesCallback;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.entity.RafaleEntity;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** Very small first-person camera tremble while the Rafale is on afterburner (Ctrl). */
public final class RafaleCameraShake {
    /** Degrees at full shake. */
    private static final float PITCH = 0.08F;
    private static final float YAW = 0.06F;
    private static final float ROLL = 0.10F;

    private RafaleCameraShake() {
    }

    /** After SBW's own handler reads the angles, so the tremble never ends up in its aiming state; after VsrClientEvents too. */
    public static void register() {
        ResourceLocation afterSbw = new ResourceLocation(UltimaRatio.MODID, "after_sbw");
        ComputeCameraAnglesCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, afterSbw);
        ComputeCameraAnglesCallback.EVENT.register(afterSbw, RafaleCameraShake::onCameraAngles);
    }

    private static void onCameraAngles(ComputeCameraAnglesCallback.Event event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !(mc.player.getVehicle() instanceof RafaleEntity rafale)
                || rafale.shake <= 0.001F) {
            return;
        }
        double t = (mc.level.getGameTime() + event.getPartialTick()) / 20.0;
        float k = rafale.shake;
        event.setPitch(event.getPitch() + k * PITCH * (float) (Math.sin(t * 2 * Math.PI * 17) + Math.sin(t * 2 * Math.PI * 11.3)) * 0.5F);
        event.setYaw(event.getYaw() + k * YAW * (float) (Math.sin(t * 2 * Math.PI * 13.7) + Math.sin(t * 2 * Math.PI * 19.1)) * 0.5F);
        event.setRoll(event.getRoll() + k * ROLL * (float) (Math.sin(t * 2 * Math.PI * 15.3) + Math.sin(t * 2 * Math.PI * 9.7)) * 0.5F);
    }
}
