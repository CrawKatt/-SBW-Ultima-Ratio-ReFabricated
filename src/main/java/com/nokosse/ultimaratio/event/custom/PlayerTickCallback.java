package com.nokosse.ultimaratio.event.custom;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.world.entity.player.Player;

/** End of {@link Player#tick()}, on both sides. */
public interface PlayerTickCallback {
    Event<PlayerTickCallback> END = EventFactory.createArrayBacked(PlayerTickCallback.class, listeners -> player -> {
        for (PlayerTickCallback listener : listeners) {
            listener.onPlayerTick(player);
        }
    });

    void onPlayerTick(Player player);
}
