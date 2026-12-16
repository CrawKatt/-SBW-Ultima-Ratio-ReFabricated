package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.tools.RadarScanner;
import com.nokosse.ultimaratio.network.FighterRadarContactsMessage;
import com.nokosse.ultimaratio.network.ModNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * What a ground radar (vehicle or block) holds, for the scope of whoever works it: each track lives one antenna turn, so
 * it stays on the picture until the sector comes back over it. Server thread only.
 */
public final class RadarTracks {
    private final Map<Integer, FighterRadar.Contact> contacts = new HashMap<>();

    public void add(ServerLevel level, RadarScanner.ScanResult result) {
        long now = level.getGameTime();
        result.getHostileIds().forEach(id -> put(level, id, FighterRadar.HOSTILE, now));
        result.getNeutralIds().forEach(id -> put(level, id, FighterRadar.NEUTRAL, now));
    }

    private void put(ServerLevel level, int id, byte kind, long now) {
        Entity e = level.getEntity(id);
        if (e != null) {
            this.contacts.put(id, FighterRadar.Contact.of(e, kind, now));
        }
    }

    /** SBW yaw (RadarScanner: 0 north, clockwise) from {@code from} to {@code to}: where a locked radar points. */
    public static double scanYaw(Vec3 from, Vec3 to) {
        return Math.toDegrees(Math.atan2(to.x - from.x, -(to.z - from.z)));
    }

    /** The target a ground radar locks: alive, and within {@code range} of {@code center}; else null. */
    public static Entity lockable(ServerLevel level, int id, Vec3 center, double range) {
        Entity e = id < 0 ? null : level.getEntity(id);
        return e != null && e.isAlive() && e.position().distanceToSqr(center) <= range * range ? e : null;
    }

    /** Whether this radar holds a track on {@code id}: a lock goes only on what the scope shows (RadarLockMessage). */
    public boolean holds(int id) {
        return this.contacts.containsKey(id);
    }

    public void clear() {
        this.contacts.clear();
    }

    /** Every 5 ticks: forgets what the last {@code turnTicks} did not see again, sends the rest to {@code viewers}. */
    public void send(ServerLevel level, int turnTicks, Collection<ServerPlayer> viewers) {
        long now = level.getGameTime();
        if (now % 5 != 0) {
            return;
        }
        this.contacts.values().removeIf(c -> now - c.seen() > turnTicks + 10 || now < c.seen()
                || level.getEntity(c.id()) == null);
        var message = new FighterRadarContactsMessage(new ArrayList<>(this.contacts.values()));
        for (ServerPlayer viewer : viewers) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), message);
        }
    }
}
