package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.RadarScanner;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.network.ModNetwork;
import com.nokosse.ultimaratio.network.RwrMessage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Radar warning receiver, server side. Every SBW radar scan (RadarScannerMixin) that sees an aircraft or helicopter
 * lights it up: the scan only returns enemies and neutrals, after range, sector, stealth and smoke, so friends never
 * show and a radar switched off sends nothing. Every 5 ticks each crew gets the emitters lighting it up (RwrMessage).
 */
@Mod.EventBusSubscriber(modid = UltimaRatio.MODID)
public final class Rwr {
    /** Emitter kinds, by threat: the RWR scope draws the higher ones nearer its centre. */
    public static final byte UNKNOWN = 0, EARLY_WARNING = 1, AIRBORNE = 2, SAM = 3;
    /** After a single paint, an emitter stays this long; once it has painted twice, 1.5 times the gap between paints. */
    private static final int MIN_HOLD = 40, MAX_HOLD = 400;

    /** key: the scan's sourceId hash, the same for every sweep of one radar. */
    public record Emitter(int key, byte kind, float x, float z) {}

    private static final class Paint {
        byte kind;
        float x, z;
        long last;
        int hold = MIN_HOLD;
    }

    /** Lit-up aircraft (weak: a removed one goes away by itself), then their emitters by sourceId. */
    private static final Map<Entity, Map<String, Paint>> LIT = new WeakHashMap<>();
    /** Every radar transmitting, by dimension then sourceId: where it is and when it last scanned (anti-radiation missiles). */
    private static final Map<ResourceKey<Level>, Map<String, Transmitting>> TRANSMITTING = new HashMap<>();
    /** A radar that has not scanned for this long is off (or gone, or no longer loaded). */
    private static final int SILENT = 40;
    /** Anti-radiation lock: emitters heard within this range and this half angle off the nose. */
    public static final double ARM_RANGE = 2000;
    public static final float ARM_CONE = 30F;

    private record Transmitting(Vec3 at, long last) {}

    private Rwr() {
    }

    public static boolean fitted(VehicleEntity vehicle) {
        var type = vehicle.computed().getType();
        return type == VehicleType.AIRPLANE || type == VehicleType.HELICOPTER;
    }

    public static void report(ServerLevel level, RadarScanner.RadarConfig config, RadarScanner.ScanResult result) {
        String source = config.getSourceId().isEmpty() ? "player_" + config.getOwner().getId() : config.getSourceId();
        long now = level.getGameTime();
        TRANSMITTING.computeIfAbsent(level.dimension(), k -> new HashMap<>()).put(source, new Transmitting(config.getCenter(), now));
        byte kind = -1;
        List<Integer> seen = new ArrayList<>(result.getHostileIds());
        seen.addAll(result.getNeutralIds());
        for (int id : seen) {
            Entity e = level.getEntity(id);
            if (e == null || !(e.getRootVehicle() instanceof VehicleEntity aircraft) || !fitted(aircraft)
                    || source.equals("vehicle_" + aircraft.getId())) {
                continue;
            }
            if (kind < 0) {
                kind = kind(level, source);
            }
            Paint paint = LIT.computeIfAbsent(aircraft, k -> new HashMap<>()).computeIfAbsent(source, k -> new Paint());
            // a new pass of the beam (not the next tick of the same one): its gap sets how long the paint holds
            if (paint.last > 0 && now - paint.last > 5) {
                paint.hold = (int) Math.min(MAX_HOLD, Math.max(MIN_HOLD, (now - paint.last) * 3 / 2));
            }
            paint.kind = kind;
            paint.x = (float) config.getCenter().x;
            paint.z = (float) config.getCenter().z;
            paint.last = now;
        }
    }

    /** Where radar {@code source} is, if it still transmits, else null. */
    public static Vec3 emitting(ServerLevel level, String source) {
        var map = TRANSMITTING.get(level.dimension());
        Transmitting t = map == null ? null : map.get(source);
        long now = level.getGameTime();
        return t == null || now - t.last() > SILENT || now < t.last() ? null : t.at();
    }

    /**
     * The radar an anti-radiation missile launched from {@code aircraft} goes for: among those its RWR hears, the
     * nearest the nose within ARM_CONE and ARM_RANGE (RwrClient marks the same one). Null if none.
     */
    public static String armTarget(Entity aircraft) {
        var paints = LIT.get(aircraft);
        if (paints == null) {
            return null;
        }
        String best = null;
        float bestOff = ARM_CONE;
        for (var entry : paints.entrySet()) {
            Paint p = entry.getValue();
            float off = Math.abs(offNose(aircraft.getX(), aircraft.getZ(), aircraft.getYRot(), p.x, p.z));
            if (off <= bestOff && Mth.length(p.x - aircraft.getX(), p.z - aircraft.getZ()) <= ARM_RANGE) {
                best = entry.getKey();
                bestOff = off;
            }
        }
        return best;
    }

    /** Degrees from the nose (Minecraft yaw {@code yaw}) to the point x, z; positive to the right. */
    public static float offNose(double fromX, double fromZ, float yaw, double x, double z) {
        float toward = (float) (Mth.atan2(-(x - fromX), z - fromZ) * Mth.RAD_TO_DEG);
        return Mth.wrapDegrees(toward - yaw);
    }

    /** Ground radar blocks and radar trucks: early warning; aircraft: airborne; other ground vehicles: SAM. */
    private static byte kind(ServerLevel level, String source) {
        if (source.startsWith("block_")) {
            return EARLY_WARNING;
        }
        if (source.startsWith("vehicle_")) {
            try {
                if (level.getEntity(Integer.parseInt(source.substring(8))) instanceof VehicleEntity v) {
                    return fitted(v) ? AIRBORNE : v instanceof RadarVehicleEntity ? EARLY_WARNING : SAM;
                }
            } catch (NumberFormatException ignored) {
                // another mod's id scheme
            }
        }
        return UNKNOWN;
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 5 != 0) {
            return;
        }
        if (event.getServer().getTickCount() % 200 == 0) {
            for (var entry : TRANSMITTING.entrySet()) {
                ServerLevel level = event.getServer().getLevel(entry.getKey());
                long now = level == null ? Long.MAX_VALUE : level.getGameTime();
                entry.getValue().values().removeIf(t -> now - t.last() > SILENT || now < t.last());
            }
        }
        var it = LIT.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            Entity aircraft = entry.getKey();
            long now = aircraft.level().getGameTime();
            entry.getValue().values().removeIf(p -> now - p.last > p.hold || now < p.last);
            List<Emitter> emitters = new ArrayList<>();
            entry.getValue().forEach((source, p) -> emitters.add(new Emitter(source.hashCode(), p.kind, p.x, p.z)));
            // an empty list too, once: the scope and the beep stop at once
            var message = new RwrMessage(emitters);
            for (Entity passenger : aircraft.getPassengers()) {
                if (passenger instanceof ServerPlayer player) {
                    ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
                }
            }
            if (emitters.isEmpty() || aircraft.isRemoved()) {
                it.remove();
            }
        }
    }
}
