package com.nokosse.ultimaratio.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nokosse.ultimaratio.entity.Vsr700Entity;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Voxy Server Side (client): LOD columns are requested around the local player's body, and far players closer than
 * the vanilla range are left to vanilla. While flying a drone, both are centred on the drone (the server side matches,
 * VssServerViewMixin). SRG names, remap = false: VSS is not on the compile classpath. Applied only with VSS.
 */
@Pseudo
@Mixin(targets = {
        "dev.xantha.vss.networking.client.LodRequestManager",
        "dev.xantha.vss.networking.client.FarPlayerClientRenderer$FarPlayerState"
}, remap = false)
public abstract class VssClientViewMixin {
    @WrapOperation(method = {"tick", "scanAndSend", "resumeGenerationCandidatesNearPlayer",
            "shouldPromoteNotGeneratedToGeneration", "isWithinCurrentLodWindow"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;m_146903_()I"))
    private static int ultimaratio$viewBlockX(LocalPlayer player, Operation<Integer> original) {
        Vsr700Entity vsr = Vsr700Entity.clientPiloted;
        return vsr != null ? vsr.getBlockX() : original.call(player);
    }

    @WrapOperation(method = {"tick", "scanAndSend", "resumeGenerationCandidatesNearPlayer",
            "shouldPromoteNotGeneratedToGeneration", "isWithinCurrentLodWindow"}, require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;m_146907_()I"))
    private static int ultimaratio$viewBlockZ(LocalPlayer player, Operation<Integer> original) {
        Vsr700Entity vsr = Vsr700Entity.clientPiloted;
        return vsr != null ? vsr.getBlockZ() : original.call(player);
    }

    @WrapOperation(method = "isInsideVanillaHandoffRange", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;m_20185_()D"))
    private static double ultimaratio$viewX(LocalPlayer player, Operation<Double> original) {
        Vsr700Entity vsr = Vsr700Entity.clientPiloted;
        return vsr != null ? vsr.getX() : original.call(player);
    }

    @WrapOperation(method = "isInsideVanillaHandoffRange", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;m_20189_()D"))
    private static double ultimaratio$viewZ(LocalPlayer player, Operation<Double> original) {
        Vsr700Entity vsr = Vsr700Entity.clientPiloted;
        return vsr != null ? vsr.getZ() : original.call(player);
    }
}
