package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.tools.SeekTool;
import com.atsuishio.superbwarfare.client.ClientSyncedEntityHandler;
import com.nokosse.ultimaratio.entity.MambaEntity;
import com.nokosse.ultimaratio.entity.RadarCarrier;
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
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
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

    /**
     * A fighter pilot's radar also lets the seekers pick the neutral targets it holds beyond view; a MAMBA or VL MICA
     * gunner picks anything SBW syncs beyond view (aircraft, missiles) out to the battery's range.
     */
    @Inject(method = "entitySource", at = @At("RETURN"), cancellable = true, remap = false)
    private void ultimaratio$addRadarNeutrals(CallbackInfoReturnable<Sequence<Entity>> cir) {
        if (this.canGuidedByRadarFlag && this.entity.level().isClientSide) {
            List<Entity> extra = new ArrayList<>(com.nokosse.ultimaratio.client.FighterRadarClient.neutralTargets());
            if (this.entity.getVehicle() instanceof MambaEntity battery && battery.canAutoFire()) {
                double range = battery.autoRange();
                for (Entity e : ClientSyncedEntityHandler.getSyncedWorldRenderEntities(this.entity.level())) {
                    if (e != battery && this.entity.level().getEntity(e.getId()) == null
                            && e.distanceToSqr(battery) <= range * range) {
                        extra.add(e);
                    }
                }
            }
            cir.setReturnValue(SequencesKt.plus(cir.getReturnValue(), (Iterable<Entity>) extra));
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

    /**
     * A jet's radar off or still warming up: its radar-guided seekers fall back to what is in sight (no lock or SBW
     * target frame beyond view). The shooter is the pilot, or the vehicle itself.
     */
    private boolean ultimaratio$radarDown() {
        Entity carrier = this.entity instanceof RadarCarrier ? this.entity : this.entity.getVehicle();
        return carrier instanceof RadarCarrier radar && radar.ultimaratio$hasRadar() && !radar.ultimaratio$radarOn();
    }

    @ModifyVariable(method = "withinRangeSeekWeapon", at = @At("HEAD"), ordinal = 1, argsOnly = true, remap = false)
    private boolean ultimaratio$rangeRadar(boolean canGuidedByRadar) {
        return canGuidedByRadar && !this.ultimaratio$radarDown();
    }

    @ModifyVariable(method = "buildSeekWeapon", at = @At("HEAD"), argsOnly = true, remap = false)
    private boolean ultimaratio$buildRadar(boolean canGuidedByRadar) {
        return canGuidedByRadar && !this.ultimaratio$radarDown();
    }
}
