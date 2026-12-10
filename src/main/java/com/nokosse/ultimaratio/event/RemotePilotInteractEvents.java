package com.nokosse.ultimaratio.event;

import com.nokosse.ultimaratio.entity.Vsr700Entity;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;

/**
 * While a player flies a drone from a GCS, their body does nothing in the world: no item use, no block or entity
 * interaction, no mining and no attack (the clicks fly the drone). Clicks that reach the server anyway stop here.
 */
public final class RemotePilotInteractEvents {
    private RemotePilotInteractEvents() {
    }

    private static boolean flying(Player player) {
        return player == Vsr700Entity.clientPilot
                || player instanceof ServerPlayer serverPlayer && VsrRemote.flying(serverPlayer) != null;
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                flying(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseItemCallback.EVENT.register((player, level, hand) -> flying(player)
                ? InteractionResultHolder.fail(player.getItemInHand(hand))
                : InteractionResultHolder.pass(player.getItemInHand(hand)));
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
                flying(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                flying(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                flying(player) ? InteractionResult.FAIL : InteractionResult.PASS);
    }
}
