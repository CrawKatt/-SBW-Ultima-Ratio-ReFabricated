package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.inventory.menu.AbstractVehicleContainerMenu;
import net.minecraft.world.entity.Entity;
import com.atsuishio.superbwarfare.block.entity.FuMO25BlockEntity;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.RadarScanner;
import com.nokosse.ultimaratio.init.ModGameRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.Comparator;

/**
 * Truck-mounted radar: a 150 degree sector, one turn every 5 s, range set per vehicle. It scans while the vehicle
 * deploys it and energy lasts, at twice the FuMO-25's energy cost.
 */
final class MobileRadar {
    private static final double SWEEP_ANGLE = 150.0;

    private static final int OPERATOR_SEAT = 1;
    private static final TicketType<ChunkPos> RADAR_TICKET =
            TicketType.create("ultimaratio_radar", Comparator.comparingLong(ChunkPos::toLong), 60);

    private final ForgeConfigSpec.DoubleValue range;
    private final int cycleTicks;
    private final int energyCost;
    private final RealisticRadar kind;
    private final RadarTracks tracks = new RadarTracks();
    private boolean active;

    /** Whether the scan holds a track on {@code id} (RadarTracks.holds). */
    public boolean holds(int id) {
        return tracks.holds(id);
    }

    /** Air-defence truck radar (SAMP/T NG, Arabel): one turn every 5 s, twice the FuMO-25's cost, GM400/GF300 filter. */
    MobileRadar(ForgeConfigSpec.DoubleValue range) {
        this(range, 100, FuMO25BlockEntity.DEFAULT_ENERGY_COST * 2, RealisticRadar.AIR_LARGE);
    }

    /** A radar with a block's figures (Gf300Block: turn time, energy per tick, realisticRadar kind). */
    MobileRadar(ForgeConfigSpec.DoubleValue range, int cycleTicks, int energyCost, RealisticRadar kind) {
        this.range = range;
        this.cycleTicks = cycleTicks;
        this.energyCost = energyCost;
        this.kind = kind;
    }

    boolean isActive() {
        return active;
    }

    double range() {
        return this.range.get();
    }

    int cycleTicks() {
        return this.cycleTicks;
    }

    /** Scans only while {@code deployed}; {@link #isActive()} turns false once energy runs out. */
    void tick(VehicleEntity vehicle, boolean deployed, Player fallback) {
        if (!(vehicle.level() instanceof ServerLevel level)) return;
        if (!deployed || vehicle.isWreck()) {
            active = false;
            tracks.clear();
        } else if (!drain(vehicle)) {
            tracks.clear();
        } else {
            // recipient of the scan: operator seat, then driver, then whoever switched the radar on
            Player player = vehicle.getNthEntity(OPERATOR_SEAT) instanceof Player p ? p
                    : vehicle.getNthEntity(0) instanceof Player d ? d : fallback;
            // only while someone gets its scan: a radar left on by a player gone offline does not hold chunks forever
            if (player != null && vehicle.tickCount % 5 == 0 && level.getGameRules().getBoolean(ModGameRules.RADAR_CHUNK_LOADING)) {
                ChunkPos here = vehicle.chunkPosition();
                level.getChunkSource().addRegionTicket(RADAR_TICKET, here, 3, here);
            }
            if (player != null) scan(vehicle, level, player);
        }
        // the scope of everyone aboard (RadarScopeClient)
        // and of whoever has its inventory open (the picture on its left)
        tracks.send(level, cycleTicks, level.players().stream().filter(p -> p.getVehicle() == vehicle
                || p.containerMenu instanceof AbstractVehicleContainerMenu menu && menu.getVehicle() == vehicle).toList());
    }

    private boolean drain(VehicleEntity vehicle) {
        int cost = this.energyCost;
        active = vehicle.getEnergy() >= (active ? cost : FuMO25BlockEntity.DEFAULT_MIN_ENERGY);
        if (active) vehicle.consumeEnergy(cost);
        return active;
    }

    private void scan(VehicleEntity vehicle, ServerLevel level, Player player) {
        double range = this.range.get();
        Vec3 center = vehicle.position().add(0, 3.5, 0);
        Entity locked = vehicle instanceof RadarVehicleEntity truck ? truck.lockedEntity() : null;
        double yRot = locked != null ? RadarTracks.scanYaw(center, locked.position())
                : (vehicle.tickCount % cycleTicks) * (360.0 / cycleTicks);
        scan(level, player, center, range, Math.min(128.0, range), yRot, "vehicle_" + vehicle.getId(), kind,
                tracks);
    }

    /** One sweep step of SBW's radar scan (150 degree sector) for {@code player}, vehicles then living things. */
    static void scan(ServerLevel level, Player player, Vec3 center, double range, double livingRange, double yRot,
                     String sourceId) {
        scan(level, player, center, range, livingRange, yRot, sourceId, null);
    }

    /** {@code kind} null: no realisticRadar filter (truck radars). */
    static void scan(ServerLevel level, Player player, Vec3 center, double range, double livingRange, double yRot,
                     String sourceId, RealisticRadar kind) {
        scan(level, player, center, range, livingRange, yRot, sourceId, kind, null);
    }

    /** {@code tracks}: also keeps what it saw for the radar's scope (null: none). */
    static void scan(ServerLevel level, Player player, Vec3 center, double range, double livingRange, double yRot,
                     String sourceId, RealisticRadar kind, RadarTracks tracks) {
        var vehicles = new RadarScanner.RadarConfig(player, center, range, SWEEP_ANGLE, yRot, 0.0,
                RadarScanner.SearchType.VEHICLES, null, null, true, true, sourceId, true);
        RadarScanner.INSTANCE.sendRadarConfig(vehicles, level);
        var seen = filter(kind, level, RadarScanner.INSTANCE.scan(level, vehicles));
        seen.sendToClients(player, level, vehicles.getShareWithTeammates());
        if (tracks != null) tracks.add(level, seen);

        var living = new RadarScanner.RadarConfig(player, center, livingRange, SWEEP_ANGLE, yRot, 0.0,
                RadarScanner.SearchType.LIVING, null, null, true, true, sourceId, true);
        seen = filter(kind, level, RadarScanner.INSTANCE.scan(level, living));
        seen.sendToClients(player, level, living.getShareWithTeammates());
        if (tracks != null) tracks.add(level, seen);
    }

    private static RadarScanner.ScanResult filter(RealisticRadar kind, ServerLevel level, RadarScanner.ScanResult r) {
        return kind == null ? r : kind.filter(level, r);
    }
}
