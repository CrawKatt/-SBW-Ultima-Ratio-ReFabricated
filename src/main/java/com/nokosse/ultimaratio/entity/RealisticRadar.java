package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.entity.projectile.MissileProjectile;
import com.atsuishio.superbwarfare.entity.projectile.SwarmDroneEntity;
import com.atsuishio.superbwarfare.entity.vehicle.DroneEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.RadarScanner;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.function.Predicate;

/**
 * realisticRadar config: what each radar kind sees. Off, every radar sees everything (SBW's scan as is).
 * Airborne = elytra flight, or off the ground with 2 free blocks below (passengers count as their vehicle).
 */
public enum RealisticRadar {
    /** GM400, GF300: aircraft, missiles and big flying mobs (ghast, wither, dragon). */
    AIR_LARGE,
    /** Giraffe 1X (GM60): the same, plus small flyers (drones, bats, phantoms, elytra players). */
    AIR_ALL,
    /** GO12: everything on the ground or the water, nothing airborne. */
    GROUND;

    public boolean sees(Entity e) {
        Entity t = e.getRootVehicle();
        boolean air = airborne(t);
        return switch (this) {
            case GROUND -> !air;
            case AIR_ALL -> air;
            case AIR_LARGE -> air && large(t);
        };
    }

    /** SBW's scan result with only what this radar kind sees (unchanged when realisticRadar is off). */
    public RadarScanner.ScanResult filter(ServerLevel level, RadarScanner.ScanResult r) {
        if (!UltimaRatioConfig.REALISTIC_RADAR.get()) return r;
        Predicate<Integer> keep = id -> {
            Entity e = level.getEntity(id);
            return e != null && sees(e);
        };
        return new RadarScanner.ScanResult(r.getDim(),
                r.getHostileIds().stream().filter(keep).toList(),
                r.getNeutralIds().stream().filter(keep).toList(),
                r.getPlayerInfos().stream().filter(p -> keep.test(p.getEntityId())).toList());
    }

    static boolean airborne(Entity e) {
        if (e instanceof MissileProjectile) return true;
        if (e instanceof LivingEntity l && l.isFallFlying()) return true;
        if (e.onGround() || e.isInWater()) return false;
        // a jump or a step down is not flight
        return e.level().noCollision(e, e.getBoundingBox().expandTowards(0, -2, 0));
    }

    static boolean large(Entity e) {
        if (e instanceof DroneEntity || e instanceof SwarmDroneEntity) return false;
        if (e instanceof VehicleEntity || e instanceof MissileProjectile) return true;
        return Math.max(e.getBbWidth(), e.getBbHeight()) >= 2.0F;
    }
}
