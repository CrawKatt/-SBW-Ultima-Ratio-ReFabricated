package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.VectorToolKt;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.entity.Rwr;
import com.nokosse.ultimaratio.network.ArmTargetMessage;
import com.nokosse.ultimaratio.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Comparator;
import java.util.List;

/**
 * The AGM-88 HARM's seeker, War Thunder style: with the HARM selected, the corners of a big square ahead of the nose
 * mark its field (Rwr.ARM_FIELD either way); every ground radar transmitting in it within Rwr.ARM_RANGE gets a box,
 * white for the one picked, grey for the others. The drop key (Q) steps to the next. The pick goes to the server
 * (ArmTargetMessage), where the missile reads it at launch.
 */
@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, value = Dist.CLIENT)
public final class ArmClient {
    private static final int WHITE = 0xFFFFFFFF, GREY = 0xFF8A8A8A;
    /** Distance of the point the field square is drawn around: far enough for the nose's offset not to show. */
    private static final double FAR = 1000;

    private static List<Rwr.Ground> inField = List.of();
    private static String picked = "";

    private ArmClient() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        var minecraft = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.START || minecraft.level == null) {
            return;
        }
        VehicleEntity aircraft = RwrClient.aircraft();
        if (aircraft == null || !RwrClient.armSelected()) {
            inField = List.of();
            pick("");
            return;
        }
        inField = RwrClient.grounds().stream()
                .filter(g -> inField(aircraft, g))
                .sorted(Comparator.comparingDouble(g -> offAxis(aircraft, g)))
                .toList();
        int index = indexOf(picked);
        // Q (the drop key): next radar in the field; never drops the held item from the cockpit
        while (minecraft.options.keyDrop.consumeClick()) {
            if (!inField.isEmpty()) {
                index = (index + 1) % inField.size();
            }
        }
        pick(inField.isEmpty() ? "" : inField.get(Math.max(index, 0)).source());
    }

    private static int indexOf(String source) {
        for (int i = 0; i < inField.size(); i++) {
            if (inField.get(i).source().equals(source)) {
                return i;
            }
        }
        return -1;
    }

    private static void pick(String source) {
        if (!source.equals(picked)) {
            picked = source;
            ModNetwork.CHANNEL.sendToServer(new ArmTargetMessage(source));
        }
    }

    /** Degrees off the nose, across (yaw) and up/down (pitch). */
    private static float[] off(VehicleEntity aircraft, Rwr.Ground g) {
        double dx = g.x() - aircraft.getX(), dy = g.y() - aircraft.getY(), dz = g.z() - aircraft.getZ();
        float across = Rwr.offNose(aircraft.getX(), aircraft.getZ(), aircraft.getYRot(), g.x(), g.z());
        float pitch = (float) (-Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        return new float[]{across, Mth.wrapDegrees(pitch - aircraft.getXRot())};
    }

    private static boolean inField(VehicleEntity aircraft, Rwr.Ground g) {
        float[] off = off(aircraft, g);
        return Math.abs(off[0]) <= Rwr.ARM_FIELD && Math.abs(off[1]) <= Rwr.ARM_FIELD
                && aircraft.position().distanceToSqr(g.x(), g.y(), g.z()) <= Rwr.ARM_RANGE * Rwr.ARM_RANGE;
    }

    private static double offAxis(VehicleEntity aircraft, Rwr.Ground g) {
        float[] off = off(aircraft, g);
        return off[0] * off[0] + off[1] * off[1];
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        VehicleEntity aircraft = RwrClient.aircraft();
        if (minecraft.options.hideGui || aircraft == null || !RwrClient.armSelected()) {
            return;
        }
        float pt = event.getPartialTick();
        float yaw = aircraft.getViewYRot(pt), pitch = aircraft.getViewXRot(pt);
        Vec3 from = aircraft.getPosition(pt);
        Vec3 nose = VectorToolKt.worldToScreen(from.add(Vec3.directionFromRotation(pitch, yaw).scale(FAR)));
        Vec3 side = VectorToolKt.worldToScreen(from.add(Vec3.directionFromRotation(pitch, yaw + Rwr.ARM_FIELD).scale(FAR)));
        GuiGraphics graphics = event.getGuiGraphics();
        // one screen pixel thick whatever the GUI scale
        double scale = minecraft.getWindow().getGuiScale();
        graphics.pose().pushPose();
        graphics.pose().scale((float) (1 / scale), (float) (1 / scale), 1F);
        if (nose.z > 0 && side.z > 0) {
            int x = (int) Math.round(nose.x * scale), y = (int) Math.round(nose.y * scale);
            int half = (int) Math.round(Math.abs(side.x - nose.x) * scale), leg = Math.max(4, half / 6), t = 2;
            for (int sx = -1; sx <= 1; sx += 2) {
                for (int sy = -1; sy <= 1; sy += 2) {
                    int cx = x + sx * half, cy = y + sy * half;
                    graphics.fill(Math.min(cx, cx - sx * leg), cy - t / 2, Math.max(cx, cx - sx * leg), cy + t / 2, WHITE);
                    graphics.fill(cx - t / 2, Math.min(cy, cy - sy * leg), cx + t / 2, Math.max(cy, cy - sy * leg), WHITE);
                }
            }
        }
        for (var g : inField) {
            Vec3 point = VectorToolKt.worldToScreen(new Vec3(g.x(), g.y(), g.z()));
            if (point.z <= 0) {
                continue;
            }
            int x = (int) Math.round(point.x * scale), y = (int) Math.round(point.y * scale), half = (int) Math.round(6 * scale);
            graphics.renderOutline(x - half, y - half, 2 * half, 2 * half, g.source().equals(picked) ? WHITE : GREY);
        }
        graphics.pose().popPose();
        // the picked radar's name, over its box
        for (var g : inField) {
            Vec3 point = VectorToolKt.worldToScreen(new Vec3(g.x(), g.y(), g.z()));
            if (g.source().equals(picked) && point.z > 0) {
                graphics.drawCenteredString(minecraft.font, name(g.source()), (int) Math.round(point.x),
                        (int) Math.round(point.y) - 6 - minecraft.font.lineHeight - 2, WHITE);
            }
        }
    }

    /** What the radar is: the vehicle's name, or the radar block's. */
    private static Component name(String source) {
        var level = Minecraft.getInstance().level;
        try {
            if (source.startsWith("vehicle_")) {
                Entity e = level.getEntity(Integer.parseInt(source.substring(8)));
                return e != null ? e.getDisplayName() : Component.literal("?");
            }
            if (source.startsWith("block_")) {
                String[] xyz = source.substring(6).split("_");
                BlockPos pos = new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
                return level.getBlockState(pos).getBlock().getName();
            }
        } catch (RuntimeException ignored) {
            // another mod's id scheme
        }
        return Component.literal("?");
    }
}
