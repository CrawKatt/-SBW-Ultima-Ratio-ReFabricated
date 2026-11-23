package com.nokosse.ultimaratio.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nokosse.ultimaratio.event.VsrRemote;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Distant Players (server): which far players a player sees is decided by distance and line of sight from their
 * body. While flying a drone, measure both from the drone. The check is shared by the two players of a pair, so the
 * other one may also be sent the operator's body (at its real place) when the drone is near them; that is harmless.
 * SRG names, remap = false: Distant Players / OneWhoLibs are not on the compile classpath. Applied only with them.
 */
@Pseudo
@Mixin(targets = {
        "com.onewhohears.distant_players.common.core.DPServerManager",
        "com.onewhohears.onewholibs.common.core.DistantVisibleManager$VisibleData"
}, remap = false)
public abstract class DistantPlayersViewMixin {
    @Unique
    private static Entity ultimaratio$view(Entity e) {
        return e instanceof ServerPlayer player ? VsrRemote.viewEntity(player) : e;
    }

    @WrapOperation(method = "basicCheck", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;m_20280_(Lnet/minecraft/world/entity/Entity;)D"))
    private static double ultimaratio$viewDistance(Entity a, Entity b, Operation<Double> original) {
        return original.call(ultimaratio$view(a), ultimaratio$view(b));
    }

    @WrapOperation(method = "calcPositions", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;m_146892_()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 ultimaratio$viewEye(Entity e, Operation<Vec3> original) {
        return original.call(ultimaratio$view(e));
    }
}
