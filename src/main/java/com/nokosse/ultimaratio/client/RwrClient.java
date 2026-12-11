package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.entity.Rwr;
import com.nokosse.ultimaratio.init.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Radar warning receiver, client side: the beep once a second while a radar that is not a friend sees the aircraft, and
 * the RWR scope (Hoggit's DCS RWR): bearing only, no range; the graver the threat, the nearer the centre; a diamond on
 * the primary threat, an arc over a new one, a hat over an airborne one. Drawn by FighterRadarClient on its screen.
 */
@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, value = Dist.CLIENT)
public final class RwrClient {
    private static final String[] SYMBOLS = {"U", "EW", "AI", "SAM"};
    /** Ring of each kind, as a share of the scope's radius (Rwr kinds: unknown, early warning, airborne, SAM). */
    private static final float[] RINGS = {0.8F, 0.8F, 0.55F, 0.35F};
    /** An emitter is "new" this long after it first lit the aircraft up. */
    private static final int NEW_TICKS = 60;

    private static List<Rwr.Emitter> emitters = List.of();
    private static long receivedAt;
    /** Game time each emitter (by key) was first seen; forgotten once it is gone. */
    private static final Map<Integer, Long> firstSeen = new HashMap<>();
    private static long nextBeep;

    private RwrClient() {
    }

    public static void setEmitters(List<Rwr.Emitter> list) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        emitters = list;
        receivedAt = now;
        firstSeen.keySet().removeIf(key -> list.stream().noneMatch(e -> e.key() == key));
        list.forEach(e -> firstSeen.putIfAbsent(e.key(), now));
    }

    /** The aircraft or helicopter this client rides, any seat, or null. */
    public static VehicleEntity aircraft() {
        var player = Minecraft.getInstance().player;
        return player != null && player.getRootVehicle() instanceof VehicleEntity v && Rwr.fitted(v) ? v : null;
    }

    /** What the server last sent, unless it went quiet (the player got out, changed dimension). */
    private static List<Rwr.Emitter> live() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getGameTime() - receivedAt <= 20 && aircraft() != null ? emitters : List.of();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        var minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || minecraft.level == null || minecraft.isPaused()) {
            return;
        }
        long now = minecraft.level.getGameTime();
        if (live().isEmpty()) {
            // the first paint beeps at once
            nextBeep = now;
        } else if (now >= nextBeep) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.RWR_APPEAR_ON_RADAR.get(), 1F));
            nextBeep = now + 20;
        }
    }

    /** The scope, {@code SIZE} px square, nose up; {@code yaw} is the aircraft's Minecraft yaw. */
    static void draw(int size, Vec3 at, float yaw, long now) {
        float mid = size / 2F, radius = mid - 6 * FighterRadarClient.UI, ui = FighterRadarClient.UI;
        List<Rwr.Emitter> list = live();

        // primary threat: the gravest kind, then the nearest
        Rwr.Emitter primary = null;
        for (var e : list) {
            if (primary == null || e.kind() > primary.kind()
                    || e.kind() == primary.kind() && distance(at, e) < distance(at, primary)) {
                primary = e;
            }
        }

        // AGM-88 selected: the radar it would go for (Rwr.armTarget's choice), boxed
        boolean arm = armSelected();
        Rwr.Emitter armed = null;
        float armOff = Rwr.ARM_CONE;
        for (var e : arm ? list : List.<Rwr.Emitter>of()) {
            float off = Math.abs(Rwr.offNose(at.x, at.z, yaw, e.x(), e.z()));
            if (off <= armOff && distance(at, e) <= Rwr.ARM_RANGE) {
                armed = e;
                armOff = off;
            }
        }

        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int dim = 0x90000000 | FighterRadarClient.GREEN & 0xFFFFFF;
        circle(buffer, mid, mid, radius, dim);
        circle(buffer, mid, mid, radius * 0.45F, dim);
        // a tick every 30 degrees on the outer ring
        for (int deg = 0; deg < 360; deg += 30) {
            float s = Mth.sin(deg * Mth.DEG_TO_RAD), c = Mth.cos(deg * Mth.DEG_TO_RAD), in = deg % 90 == 0 ? 6 * ui : 3 * ui;
            FighterRadarClient.line(buffer, mid + (radius - in) * s, mid - (radius - in) * c, mid + radius * s, mid - radius * c, dim);
        }
        // own aircraft: a small cross in the centre
        FighterRadarClient.line(buffer, mid - 3 * ui, mid, mid + 3 * ui, mid, FighterRadarClient.GREEN);
        FighterRadarClient.line(buffer, mid, mid - 3 * ui, mid, mid + 2 * ui, FighterRadarClient.GREEN);
        for (var e : list) {
            float x = x(e, at, yaw, mid, radius), y = y(e, at, yaw, mid, radius);
            float r = 10 * ui;
            if (e == primary) {
                FighterRadarClient.diamond(buffer, x, y, r * 1.2F, FighterRadarClient.GREEN);
            }
            if (now - firstSeen.getOrDefault(e.key(), now) < NEW_TICKS) {
                arc(buffer, x, y, r, FighterRadarClient.GREEN);
            }
            if (e == armed) {
                float b = r * 1.5F;
                FighterRadarClient.line(buffer, x - b, y - b, x + b, y - b, FighterRadarClient.GREEN);
                FighterRadarClient.line(buffer, x + b, y - b, x + b, y + b, FighterRadarClient.GREEN);
                FighterRadarClient.line(buffer, x + b, y + b, x - b, y + b, FighterRadarClient.GREEN);
                FighterRadarClient.line(buffer, x - b, y + b, x - b, y - b, FighterRadarClient.GREEN);
            }
            if (e.kind() == Rwr.AIRBORNE) {
                // the "hat" of an airborne emitter
                FighterRadarClient.line(buffer, x - 3 * ui, y - 5.5F * ui, x, y - 8 * ui, FighterRadarClient.GREEN);
                FighterRadarClient.line(buffer, x, y - 8 * ui, x + 3 * ui, y - 5.5F * ui, FighterRadarClient.GREEN);
            }
        }
        FighterRadarClient.frame(buffer);
        BufferUploader.drawWithShader(buffer.end());

        var font = Minecraft.getInstance().font;
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        FogRenderer.setupNoFog();
        float scale = 0.9F * ui;
        for (var e : list) {
            String symbol = SYMBOLS[Mth.clamp(e.kind(), 0, SYMBOLS.length - 1)];
            float x = x(e, at, yaw, mid, radius) - font.width(symbol) * scale / 2;
            float y = y(e, at, yaw, mid, radius) - (font.lineHeight - 1) * scale / 2;
            FighterRadarClient.text(buffers, symbol, x, y, scale);
        }
        FighterRadarClient.text(buffers, arm ? (armed != null ? "RWR  ARM LOCK" : "RWR  ARM") : "RWR", 6 * ui, 6 * ui, 1.2F * ui);
        buffers.endBatch();
    }

    /** The weapon this client has selected in its aircraft fires the AGM-88. */
    private static boolean armSelected() {
        VehicleEntity aircraft = aircraft();
        var gun = aircraft == null ? null : aircraft.getGunData(Minecraft.getInstance().player);
        return gun != null && "ultimaratio:agm_88".equals(gun.compute(true).projectile().getItemId());
    }

    private static double distance(Vec3 at, Rwr.Emitter e) {
        return Mth.length(e.x() - at.x, e.z() - at.z);
    }

    /** Bearing off the nose in radians, positive to the right. */
    private static float bearing(Rwr.Emitter e, Vec3 at, float yaw) {
        return Rwr.offNose(at.x, at.z, yaw, e.x(), e.z()) * Mth.DEG_TO_RAD;
    }

    private static float x(Rwr.Emitter e, Vec3 at, float yaw, float mid, float radius) {
        return mid + RINGS[Mth.clamp(e.kind(), 0, RINGS.length - 1)] * radius * Mth.sin(bearing(e, at, yaw));
    }

    private static float y(Rwr.Emitter e, Vec3 at, float yaw, float mid, float radius) {
        return mid - RINGS[Mth.clamp(e.kind(), 0, RINGS.length - 1)] * radius * Mth.cos(bearing(e, at, yaw));
    }

    private static void circle(BufferBuilder buffer, float x, float y, float r, int argb) {
        for (int deg = 0; deg < 360; deg += 5) {
            float a = deg * Mth.DEG_TO_RAD, b = (deg + 5) * Mth.DEG_TO_RAD;
            FighterRadarClient.line(buffer, x + r * Mth.sin(a), y - r * Mth.cos(a), x + r * Mth.sin(b), y - r * Mth.cos(b), argb);
        }
    }

    /** Upper half circle: Hoggit's "new threat" mark. */
    private static void arc(BufferBuilder buffer, float x, float y, float r, int argb) {
        for (int deg = -90; deg < 90; deg += 10) {
            float a = deg * Mth.DEG_TO_RAD, b = (deg + 10) * Mth.DEG_TO_RAD;
            FighterRadarClient.line(buffer, x + r * Mth.sin(a), y - r * Mth.cos(a), x + r * Mth.sin(b), y - r * Mth.cos(b), argb);
        }
    }
}
