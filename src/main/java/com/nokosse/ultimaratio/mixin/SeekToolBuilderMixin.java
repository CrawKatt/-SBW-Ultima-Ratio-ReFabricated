package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.tools.SeekTool;
import com.nokosse.ultimaratio.entity.Vsr700Entity;
import kotlin.sequences.Sequence;
import kotlin.sequences.SequencesKt;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;

/**
 * A seeker built by a VSR700 operator searches from the drone (range, angle and line of sight are measured from
 * it, not from the operator's body, which may be hundreds of blocks away) and never picks the drone itself as a
 * target. Everything else is SBW's own filtering.
 */
@Mixin(value = SeekTool.Builder.class, remap = false)
public abstract class SeekToolBuilderMixin {
    @Shadow
    @Final
    private List<Predicate<Entity>> filters;

    @Shadow
    @Final
    @Mutable
    private Entity entity;

    @Shadow
    private boolean canGuidedByRadarFlag;

    /** A fighter pilot's radar also lets the seekers pick the neutral targets it holds beyond view. */
    @Inject(method = "entitySource", at = @At("RETURN"), cancellable = true, remap = false)
    private void ultimaratio$addRadarNeutrals(CallbackInfoReturnable<Sequence<Entity>> cir) {
        if (this.canGuidedByRadarFlag && this.entity.level().isClientSide) {
            cir.setReturnValue(SequencesKt.plus(cir.getReturnValue(),
                    (Iterable<Entity>) com.nokosse.ultimaratio.client.FighterRadarClient.neutralTargets()));
        }
    }

    @Inject(method = {"<init>(Lnet/minecraft/world/entity/Entity;Z)V", "<init>(Lnet/minecraft/class_1297;Z)V"}, at = @At("RETURN"))
    private void ultimaratio$searchFromDrone(Entity entity, boolean excludeSelf, CallbackInfo ci) {
        Vsr700Entity drone = Vsr700Entity.flownBy(entity);
        if (drone != null) {
            this.entity = drone; // the filter added by the constructor still excludes the operator's body
            this.filters.add(target -> target != drone);
        }
    }
}
