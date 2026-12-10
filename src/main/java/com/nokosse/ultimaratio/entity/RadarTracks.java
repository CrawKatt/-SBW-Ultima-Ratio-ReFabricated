package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.tools.RadarScanner;
import com.nokosse.ultimaratio.network.FighterRadarContactsMessage;
import com.nokosse.ultimaratio.network.ModNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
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
            this.contacts.put(id, new FighterRadar.Contact(id, kind, (float) e.getX(), (float) e.getY(), (float) e.getZ(), now));
        }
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
