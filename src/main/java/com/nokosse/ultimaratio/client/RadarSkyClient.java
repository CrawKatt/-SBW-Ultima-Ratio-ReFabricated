package com.nokosse.ultimaratio.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.block.entity.Gf300BlockEntity;
import com.nokosse.ultimaratio.entity.RadarSky;
import com.nokosse.ultimaratio.entity.RadarVehicleEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Client only, for information: the sky cone (RadarSky) of one ground radar drawn in the world, its rays green where
 * they get through and red where a block stops them. Switched on from the radar's screen; it goes when the radar is
 * broken or the truck removed.
 */
@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, value = Dist.CLIENT)
public final class RadarSkyClient {
    private static BlockPos block;
    private static int truck = -1;

    private RadarSkyClient() {
    }

    public static boolean shown(BlockPos pos) {
        return pos.equals(block);
    }

    public static boolean shown(RadarVehicleEntity vehicle) {
        return vehicle.getId() == truck;
    }

    public static void toggle(BlockPos pos) {
        block = shown(pos) ? null : pos;
        truck = -1;
    }

    public static void toggle(RadarVehicleEntity vehicle) {
        truck = shown(vehicle) ? -1 : vehicle.getId();
        block = null;
    }

    /** The shown radar's cone origin, or null (and the view goes) once the radar is gone. */
    private static Vec3 origin() {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            block = null;
            truck = -1;
            return null;
        }
        if (block != null) {
            if (level.getBlockEntity(block) instanceof Gf300BlockEntity radar) return radar.scanCenter();
            block = null;
        }
        if (truck >= 0) {
            if (level.getEntity(truck) instanceof RadarVehicleEntity vehicle && vehicle.isAlive()) return vehicle.skyOrigin();
            truck = -1;
        }
        return null;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Vec3 origin = origin();
        if (origin == null) return;
        var level = Minecraft.getInstance().level;
        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(origin.x - camera.x, origin.y - camera.y, origin.z - camera.z);
        Matrix4f matrix = pose.last().pose();
        Matrix3f normal = pose.last().normal();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        var rays = RadarSky.RAYS;
        for (int i = 0; i < rays.size(); i++) {
            Vec3 dir = rays.get(i), end = dir.scale(RadarSky.LENGTH);
            int color = RadarSky.open(level, origin, dir) ? 0xFF40FF60 : 0xFFFF4040;
            line(lines, matrix, normal, Vec3.ZERO, end, color);
            // the rings' rims, between neighbours of one ring (rays 1-8, 9-16)
            if (i > 0) {
                int next = (i - 1) % 8 == 7 ? i - 7 : i + 1;
                line(lines, matrix, normal, end, rays.get(next).scale(RadarSky.LENGTH), 0xC0FFFFFF);
            }
        }
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static void line(VertexConsumer lines, Matrix4f matrix, Matrix3f normal, Vec3 a, Vec3 b, int argb) {
        Vec3 n = b.subtract(a).normalize();
        int r = argb >> 16 & 0xFF, g = argb >> 8 & 0xFF, bl = argb & 0xFF, al = argb >>> 24;
        lines.vertex(matrix, (float) a.x, (float) a.y, (float) a.z).color(r, g, bl, al)
                .normal(normal, (float) n.x, (float) n.y, (float) n.z).endVertex();
        lines.vertex(matrix, (float) b.x, (float) b.y, (float) b.z).color(r, g, bl, al)
                .normal(normal, (float) n.x, (float) n.y, (float) n.z).endVertex();
    }
}
