package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.data.vehicle.subdata.EngineType;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.projectile.AerialBombEntity;
import com.atsuishio.superbwarfare.entity.projectile.FastThrowableProjectile;
import com.atsuishio.superbwarfare.entity.projectile.MissileProjectile;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.ProjectileCalculator;
import com.atsuishio.superbwarfare.tools.RadarScanner;
import com.atsuishio.superbwarfare.tools.SeekTool;
import com.atsuishio.superbwarfare.tools.ServerSyncedEntityHandler;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import com.nokosse.ultimaratio.network.FighterRadarContactsMessage;
import com.nokosse.ultimaratio.network.ModNetwork;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Fighter nose radar, server side: an SBW radar (RadarScanner, so stealth, smoke, tactical map and SAMP/T behave as usual)
 * whose narrow beam sweeps left and right inside a cone ahead of the jet.
 */
public final class FighterRadar {
    public static final double RANGE = 2000;
    /** Switch-on to transmitting: 10 s of warm-up and self test. */
    public static final int WARMUP = 200;
    /** Half angle of the swept cone, and half width of the beam, in degrees. */
    public static final float CONE = 30F, BEAM = 4F;
    /** AESA (Rafale, F-35A, Eurofighter): no moving antenna, the whole cone is scanned every tick; 30 deg is where its edges reach the corners of the square scope (asin(half width / radius)). */
    public static final float AESA_CONE = 30F;
    private static final int AESA_TTL = 10;
    /** Degrees the beam travels per tick: one way across the cone in 0.5 s. */
    private static final float SWEEP_SPEED = 6F;
    /** A contact lives until the beam has had the time to come back (a full left-right-left cycle). */
    private static final int TTL = (int) (4 * CONE / SWEEP_SPEED) + 10;
    public static final byte HOSTILE = 0, NEUTRAL = 1, FRIENDLY = 2;
    /** The pilot's own weapons in flight; IMPACT follows its BOMB in the list and has its id. */
    public static final byte MISSILE = 3, BOMB = 4, IMPACT = 5;

    /** {@code type}: registry id of what carries the track (its vehicle, not the pilot), so the scope can name it unloaded. */
    public record Contact(int id, byte kind, float x, float y, float z, long seen, int type) {
        public static Contact of(Entity e, byte kind, long now) {
            return new Contact(e.getId(), kind, (float) e.getX(), (float) e.getY(), (float) e.getZ(), now,
                    BuiltInRegistries.ENTITY_TYPE.getId(e.getRootVehicle().getType()));
        }
    }

    private final Map<Integer, Contact> contacts = new HashMap<>();

    /** Beam angle off the nose, in degrees (positive = right), shared by server and display. */
    public static float beamOffset(double time) {
        float phase = (float) ((time * SWEEP_SPEED) % (4 * CONE));
        return Math.abs(phase - 2 * CONE) - CONE;
    }

    public static boolean aesa(VehicleEntity jet) {
        return jet instanceof RafaleEntity;
    }

    public static float cone(VehicleEntity jet) {
        return aesa(jet) ? AESA_CONE : CONE;
    }

    /** Centre and half width of what the radar scans right now, off the nose (degrees). */
    public static float beamOffset(VehicleEntity jet, double time) {
        return aesa(jet) ? 0F : beamOffset(time);
    }

    public static float beamHalf(VehicleEntity jet) {
        return aesa(jet) ? AESA_CONE : BEAM;
    }

    public void clear() {
        this.contacts.clear();
    }

    /**
     * Who carries it: the Rafale, F-35A and A400M (its weather and ground-mapping radar), and (config) every modern jet
     * of SBW and other mods. The MQ-9 does not.
     */
    public static boolean fitted(VehicleEntity vehicle) {
        if (vehicle instanceof RafaleEntity || vehicle instanceof A400mEntity) {
            return true;
        }
        var type = ForgeRegistries.ENTITY_TYPES.getKey(vehicle.getType());
        if (type == null || type.getNamespace().equals(UltimaRatio.MODID)
                || !UltimaRatioConfig.RADAR_ON_NON_UR_JETS.get()) {
            return false;
        }
        var data = vehicle.computed();
        // WW2 planes (SBW's Ju-87, KV-16) use the old aircraft HUD
        return data.getType() == VehicleType.AIRPLANE && data.getEngineType() == EngineType.AIRCRAFT
                && !"@OldAircraft".equals(data.getHudType());
    }

    /** {@code scanning} is the radar switch; the screen's own-weapon symbols come through either way. */
    public void tick(VehicleEntity jet, ServerPlayer pilot, boolean scanning) {
        ServerLevel level = pilot.serverLevel();
        long now = level.getGameTime();
        if (scanning) {
            sweep(level, jet, pilot, now);
        } else {
            this.contacts.clear();
        }
        // SBW's client forgets a radar ID after 1 s: resend the tracks held, so they stay lockable between sweeps
        if (now % 5 == 0) {
            List<Contact> held = new ArrayList<>(this.contacts.values());
            new RadarScanner.ScanResult(level.dimension().location(), ids(held, HOSTILE), ids(held, NEUTRAL), List.of())
                    .sendToClients(pilot, level, true);
            addOwnWeapons(level, pilot, held, now);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> pilot), new FighterRadarContactsMessage(held));
        }
    }

    private void sweep(ServerLevel level, VehicleEntity jet, ServerPlayer pilot, long now) {
        float heading = jet.getYRot() + beamOffset(jet, now);
        float half = beamHalf(jet);
        float cone = cone(jet);
        // RadarScanner's yaw 0 is north, Minecraft's is south
        var config = new RadarScanner.RadarConfig(pilot, jet.position(), RANGE, 2 * half, heading + 180F, 0,
                RadarScanner.SearchType.VEHICLES, null, null, true, false, "vehicle_" + jet.getId(), true);
        RadarScanner.INSTANCE.sendRadarConfig(config, level);

        var result = RadarScanner.INSTANCE.scan(level, config);
        Vec3 nose = jet.getViewVector(1F);
        for (int id : result.getHostileIds()) {
            paint(level, jet, nose, cone, id, HOSTILE, now);
        }
        for (int id : result.getNeutralIds()) {
            paint(level, jet, nose, cone, id, NEUTRAL, now);
        }
        // SBW radars only report enemies and neutrals; the jet's IFF shows friends too
        for (var entry : ServerSyncedEntityHandler.getEntries(level.dimension().location())) {
            Entity e = level.getEntity(entry.getEntityId());
            if (e instanceof VehicleEntity v && v != jet && !v.isWreck() && SeekTool.IS_FRIENDLY.test(pilot, v)
                    && entry.getPos().distanceToSqr(jet.position()) <= RANGE * RANGE
                    && Math.abs(Mth.wrapDegrees((float) (Mth.atan2(v.getZ() - jet.getZ(), v.getX() - jet.getX())
                    * Mth.RAD_TO_DEG) - 90F - heading)) <= half) {
                paint(level, jet, nose, cone, v.getId(), FRIENDLY, now);
            }
        }

        this.contacts.values().removeIf(c -> now - c.seen() > (aesa(jet) ? AESA_TTL : TTL) || now < c.seen() || level.getEntity(c.id()) == null);
    }

    /** Own missiles and bombs show wherever they are (datalink), each bomb with the point where it will land. */
    private static void addOwnWeapons(ServerLevel level, ServerPlayer pilot, List<Contact> out, long now) {
        for (var p : level.getEntities(EntityTypeTest.forClass(FastThrowableProjectile.class), p -> p.getOwner() == pilot)) {
            if (p instanceof MissileProjectile) {
                out.add(Contact.of(p, MISSILE, now));
            } else if (p instanceof AerialBombEntity) {
                Vec3 motion = p.getDeltaMovement();
                Vec3 hit = ProjectileCalculator.calculatePreciseImpactPoint(level, p.position(), motion, motion.length(),
                        -p.getCustomGravity());
                out.add(Contact.of(p, BOMB, now));
                out.add(new Contact(p.getId(), IMPACT, (float) hit.x, (float) hit.y, (float) hit.z, now, -1));
            }
        }
    }

    /**
     * The beam is flat in SBW's scan; the cone also limits how far above or below the nose a target can be. Air to air
     * only: what is on the ground or the water is lost in the clutter.
     */
    private void paint(ServerLevel level, VehicleEntity jet, Vec3 nose, float cone, int id, byte kind, long now) {
        Entity e = level.getEntity(id);
        if ((e instanceof VehicleEntity || e instanceof MissileProjectile) && RealisticRadar.airborne(e)
                && e.position().subtract(jet.position()).normalize().dot(nose) >= Mth.cos(cone * Mth.DEG_TO_RAD)) {
            this.contacts.put(id, Contact.of(e, kind, now));
        }
    }

    private static List<Integer> ids(List<Contact> contacts, byte kind) {
        return contacts.stream().filter(c -> c.kind() == kind).map(Contact::id).toList();
    }
}
