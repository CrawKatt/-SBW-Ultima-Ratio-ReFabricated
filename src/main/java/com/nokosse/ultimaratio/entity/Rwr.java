package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.RadarScanner;
import com.atsuishio.superbwarfare.tools.SeekTool;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.network.ModNetwork;
import com.nokosse.ultimaratio.network.RwrMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
    /** Anti-radiation missile: ground emitters it can be aimed at, within this range of the aircraft. */
    public static final double ARM_RANGE = 2000;
    /** Anti-radiation missile: half angle of its seeker's field, either side of the nose, across and up/down. */
    public static final float ARM_FIELD = 20F;
    /** The ground emitter each player has picked for their next anti-radiation missile (ArmTargetMessage). */
    private static final Map<java.util.UUID, String> ARM_CHOICE = new HashMap<>();

    /** A radar on the ground that transmits: what an anti-radiation missile can be aimed at. */
    public record Ground(String source, Component name, float x, float y, float z) {}

    private record Transmitting(Vec3 at, long last) {}

    private Rwr() {
    }

    /** Airplanes and helicopters, except the AS350 Ecureuil (a utility helicopter with no RWR). */
    public static boolean fitted(VehicleEntity vehicle) {
        if (vehicle instanceof As350Entity) {
            return false;
        }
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
     * Where ground radar {@code source} is, if it transmits: a radar block, or a vehicle on the ground (an aircraft
     * parked with its radar on counts, one in the air does not). Null otherwise.
     */
    /** What the radar is, named on the server: past the client's tracking range the vehicle is not there to name. */
    private static Component groundName(ServerLevel level, String source) {
        try {
            if (source.startsWith("vehicle_")) {
                Entity e = level.getEntity(Integer.parseInt(source.substring(8)));
                if (e != null) {
                    return e.getDisplayName();
                }
            } else if (source.startsWith("block_")) {
                String[] xyz = source.substring(6).split("_");
                return level.getBlockState(new BlockPos(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]),
                        Integer.parseInt(xyz[2]))).getBlock().getName();
            }
        } catch (RuntimeException ignored) {
            // another mod's id scheme
        }
        return Component.literal("?");
    }

    public static Vec3 groundEmitter(ServerLevel level, String source) {
        Vec3 at = emitting(level, source);
        if (at == null || source.startsWith("block_")) {
            return at;
        }
        if (!source.startsWith("vehicle_")) {
            return null;
        }
        try {
            if (!(level.getEntity(Integer.parseInt(source.substring(8))) instanceof VehicleEntity v) || !v.isAlive()) {
                return null;
            }
            var type = v.computed().getType();
            boolean flies = type == VehicleType.AIRPLANE || type == VehicleType.HELICOPTER;
            return flies && !SeekTool.ON_GROUND_HEIGHT.test(v, 2.0) ? null : v.getBoundingBox().getCenter();
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Logout (VsrRemote.onLogout): the player's anti-radiation choice goes. */
    public static void forget(java.util.UUID player) {
        ARM_CHOICE.remove(player);
    }

    public static void chooseArmTarget(ServerPlayer player, String source) {
        if (source.isEmpty()) {
            ARM_CHOICE.remove(player.getUUID());
        } else {
            ARM_CHOICE.put(player.getUUID(), source);
        }
    }

    /** The ground emitter {@code shooter} has picked, if it still transmits within reach; null otherwise. */
    public static String armTarget(ServerLevel level, Entity shooter) {
        String source = shooter == null ? null : ARM_CHOICE.get(shooter.getUUID());
        Vec3 at = source == null ? null : groundEmitter(level, source);
        // a little slack: the choice was made on the client a few ticks ago
        return at != null && at.distanceTo(shooter.position()) <= ARM_RANGE + 100 ? source : null;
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
            long now = entry.getKey().level().getGameTime();
            entry.getValue().values().removeIf(p -> now - p.last > p.hold || now < p.last);
            if (entry.getValue().isEmpty() || entry.getKey().isRemoved()) {
                it.remove();
            }
        }
        // every crew gets its emitters, an empty list too (the scope and the beep stop), and the transmitting vehicles
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!(player.getRootVehicle() instanceof VehicleEntity aircraft) || !fitted(aircraft)) {
                continue;
            }
            // the RWR follows the aircraft's radar switch: radar off, RWR off (nothing sent, so no scope, beep or HARM targets)
            if (aircraft instanceof RadarCarrier radar && radar.ultimaratio$hasRadar() && !radar.ultimaratio$radarOn() && !radar.ultimaratio$radarWarming()) {
                ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RwrMessage(List.of(), List.of()));
                continue;
            }
            List<Emitter> emitters = new ArrayList<>();
            var paints = LIT.get(aircraft);
            if (paints != null) {
                paints.forEach((source, p) -> emitters.add(new Emitter(source.hashCode(), p.kind, p.x, p.z)));
            }
            List<Ground> grounds = new ArrayList<>();
            var map = TRANSMITTING.get(player.level().dimension());
            if (map != null) {
                for (String source : map.keySet()) {
                    Vec3 at = groundEmitter(player.serverLevel(), source);
                    if (at != null && at.distanceToSqr(player.position()) < ARM_RANGE * ARM_RANGE) {
                        grounds.add(new Ground(source, groundName(player.serverLevel(), source), (float) at.x, (float) at.y, (float) at.z));
                    }
                }
            }
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new RwrMessage(emitters, grounds));
        }
    }
}
