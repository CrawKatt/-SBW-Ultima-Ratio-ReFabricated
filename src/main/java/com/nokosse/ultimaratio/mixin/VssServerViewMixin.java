package com.nokosse.ultimaratio.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nokosse.ultimaratio.event.VsrRemote;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Voxy Server Side (server): LOD terrain columns and far players are sent around the player's body. While a player
 * flies a drone from a GCS, use the drone's position instead, like the chunk map does (ChunkMapMixin). Only reads of
 * the receiving player's position are redirected; the positions sent for other players stay their real ones.
 * Targets are SRG names (remap = false): VSS is not on the compile classpath. Applied only when VSS is installed.
 */
@Pseudo
@Mixin(targets = {
        "dev.xantha.vss.networking.server.VSSServerNetworking",
        "dev.xantha.vss.networking.server.request.ColumnRequestBatchHandler",
        "dev.xantha.vss.networking.server.sending.QueuedColumnSender",
        "dev.xantha.vss.networking.server.dirty.DirtyColumnBroadcaster",
        "dev.xantha.vss.networking.server.generation.ChunkGenerationService",
        "dev.xantha.vss.networking.server.generation.ChunkGenerationService$PlayerGenerationView",
        "dev.xantha.vss.networking.server.preload.ExistingColumnPreloader",
        "dev.xantha.vss.networking.server.broadcast.FarPlayerBroadcaster$PlayerSpatialIndex",
        "dev.xantha.vss.networking.server.broadcast.FarPlayerBroadcaster"
}, remap = false)
public abstract class VssServerViewMixin {
    @WrapOperation(method = {"isColumnStillRelevant", "queueColumn", "isWithinRequestDistance", "flush",
            "filterColumnsForPlayer", "isStale", "from", "submitRegionScan", "updateWindow", "flushColumns",
            "schedule", "candidates"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;m_146903_()I"))
    private static int ultimaratio$viewBlockX(ServerPlayer player, Operation<Integer> original) {
        return VsrRemote.viewEntity(player).getBlockX();
    }

    @WrapOperation(method = {"isColumnStillRelevant", "queueColumn", "isWithinRequestDistance", "flush",
            "filterColumnsForPlayer", "isStale", "from", "submitRegionScan", "updateWindow", "flushColumns",
            "schedule", "candidates"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;m_146907_()I"))
    private static int ultimaratio$viewBlockZ(ServerPlayer player, Operation<Integer> original) {
        return VsrRemote.viewEntity(player).getBlockZ();
    }

    /** horizontalDistanceSqr(target, viewer): only the second player (the viewer) moves to the drone. */
    @WrapOperation(method = "horizontalDistanceSqr", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;m_20185_()D", ordinal = 1))
    private static double ultimaratio$viewerX(ServerPlayer viewer, Operation<Double> original) {
        return VsrRemote.viewEntity(viewer).getX();
    }

    @WrapOperation(method = "horizontalDistanceSqr", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;m_20189_()D", ordinal = 1))
    private static double ultimaratio$viewerZ(ServerPlayer viewer, Operation<Double> original) {
        return VsrRemote.viewEntity(viewer).getZ();
    }
}
