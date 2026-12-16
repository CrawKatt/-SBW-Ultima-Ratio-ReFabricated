package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.client.animation.AnimationPlayType;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationContext;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationInstance;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Rafale C: SBW aircraft flight model (like the A-10), only the landing gear clips are ours. */
public class RafaleEntity extends VehicleEntity {
    /** Clip names of the landing gear, in the model's animation file; the F-35A has its own. */
    protected String gearUpAnim() {
        return "animation.rafale.gear_up";
    }

    protected String gearDownAnim() {
        return "animation.rafale.gear_down";
    }

    /** Client-only: the Eurofighter's dorsal air brake is out (clips air_brake_up / air_brake_down). */
    private boolean airBrakeOut;

    /** Client-only turbine spin angle in degrees; spins faster the faster the jet flies. */
    public float reactorSpin;
    public float reactorSpinO;
    public static final double DRY_MAX_KMH = 270;
    /** The violet cone starts to show here and reaches its first full size at DRY_MAX_KMH. */
    public static final double FADE_IN_KMH = 200;

    /** Client-only reheat stage 0..1 (0.2-0.55 partial from speed, 1 = full boost), smoothed from synced data. */
    public float afterburner;
    public float afterburnerO;
    /** Client-only, 0..2: nozzle petals opening at full reheat (yellow flame): 0..1 inner ring, then 1..2 outer ring, 1 s each. */
    public float nozzleOpen;
    public float nozzleOpenO;

    /** Client-only: gear was mid-travel last tick, to play the start/loop/end sounds. */
    private boolean gearWasMoving;

    /** Client-only, 0..1: cockpit shake while the pilot holds Ctrl (afterburner) in first person. */
    public float shake;

    /** Client-only, 0..1: how far the 3pp idle loop has replaced the outside one (fades over 1 s). */
    public float idle3pFade;

    /** Gauge value under which the engine is considered stopped (about one pixel of the power ruler). */
    private static final float ENGINE_OFF_POWER = 0.01F;

    /** Client-only: last tick's engine state, to start the cockpit sound when it lights. */
    private boolean cockpitSoundRunning;

    public RafaleEntity(EntityType<? extends RafaleEntity> type, Level level) {
        super(type, level);
    }

    /** Client-only: false once the power gauge has dropped to 0 (and before it has risen on ignition). */
    public boolean engineSoundOn() {
        return this.cockpitSoundRunning;
    }

    /** Outside loop is muted in the cockpit, where RafaleSounds plays the inside one, and when the gauge is at 0. */
    @Override
    public float getEngineSoundVolume() {
        if (this.level().isClientSide() && (!this.cockpitSoundRunning
                || com.nokosse.ultimaratio.client.RafaleSounds.inCockpit(this))) {
            return 0F;
        }
        return super.getEngineSoundVolume() * (this.level().isClientSide() ? 1F - this.idle3pFade : 1F);
    }

    @Override
    public void baseTick() {
        super.baseTick();
        if (!this.level().isClientSide) {
            return;
        }

        this.idle3pFade = Mth.approach(this.idle3pFade,
                com.nokosse.ultimaratio.client.RafaleSounds.idle3pActive(this) ? 1F : 0F, 0.05F);

        // SBW's power only decays towards 0 (engineRunning() stays true for ages): the engine sounds count as "off" once
        // the gauge reads 0. Hysteresis so the sounds do not flicker around the threshold.
        float power = Math.abs(this.getPower());
        boolean running = this.cockpitSoundRunning ? power > ENGINE_OFF_POWER : power > ENGINE_OFF_POWER * 2;
        this.shake = Mth.approach(this.shake,
                com.nokosse.ultimaratio.client.RafaleSounds.inCockpit(this) && this.getPower() > 1F && running
                        ? 1F : 0F, 0.1F);

        if (running && !this.cockpitSoundRunning) {
            com.nokosse.ultimaratio.client.RafaleSounds.start(this);
        } else if (!running && this.cockpitSoundRunning) {
            com.nokosse.ultimaratio.client.RafaleSounds.stop(this);
        }
        this.cockpitSoundRunning = running;

        this.reactorSpinO = this.reactorSpin;
        this.reactorSpin = (this.reactorSpin + 10F + 60F * (float) this.getDeltaMovement().length()) % 360F;

        // Reheat stage 0..1, only while accelerating (forward key). Forward + sprint = full reheat at any speed.
        // Otherwise a violet cone fading in from FADE_IN_KMH, then partial reheat past the dry top speed, growing with speed (absoluteSpeed is blocks/tick * 72 = km/h).
        double kmh = this.getAbsoluteSpeed() * 72;
        boolean throttle = this.forwardInputDown();
        float target = !throttle ? 0F
                : this.sprintInputDown() ? 1F
                : kmh <= DRY_MAX_KMH ? 0.2F * (float) Mth.clamp((kmh - FADE_IN_KMH) / (DRY_MAX_KMH - FADE_IN_KMH), 0, 1)
                : 0.2F + 0.35F * (float) Mth.clamp((kmh - DRY_MAX_KMH) / 330.0, 0, 1);
        this.afterburnerO = this.afterburner;
        // eased both ways (Z / Ctrl pressed or released): 10 % of the gap per tick, ~1.5 s to settle
        this.afterburner += (target - this.afterburner) * 0.1F;
        this.nozzleOpenO = this.nozzleOpen;
        this.nozzleOpen = Mth.approach(this.nozzleOpen, target == 1F ? 2F : 0F, 1F / 20F);

        float gearRot = this.getSynchedGearRot();
        boolean gearMoving = com.nokosse.ultimaratio.client.RafaleSounds.gearMoving(this);
        if (gearMoving != this.gearWasMoving) {
            this.gearWasMoving = gearMoving;
            com.nokosse.ultimaratio.client.RafaleSounds.gear(this, gearMoving);
        }
        boolean up = this.getGearUp();
        boolean gearUp = (up && gearRot > 0 && gearRot < 1) || gearRot == 1f;
        boolean gearDown = (!up && gearRot > 0 && gearRot < 1) || gearRot == 0f;

        VehicleAnimationInstance<?> anim = this.getAnim();
        VehicleAnimationContext<?> ctx = anim == null ? null : anim.getContext();
        if (ctx == null) {
            return;
        }
        if (gearUp && !this.getWasGearUp()) {
            ctx.stopAnimation(this.gearDownAnim(), 0);
            ctx.playAnimation(this.gearUpAnim(), AnimationPlayType.PLAY_ONCE_HOLD, 0);
            this.setWasGearUp(true);
        } else if (gearDown && this.getWasGearUp()) {
            ctx.stopAnimation(this.gearUpAnim(), 0);
            ctx.playAnimation(this.gearDownAnim(), AnimationPlayType.PLAY_ONCE_HOLD, 0);
            this.setWasGearUp(false);
        }

        // Eurofighter air brake: out while the pilot holds the brake key (Shift), stowed when released (only if it was out).
        boolean brake = this.downInputDown() && this.getType() == com.nokosse.ultimaratio.init.ModEntities.EUROFIGHTER.get();
        if (brake != this.airBrakeOut) {
            this.airBrakeOut = brake;
            ctx.stopAnimation(brake ? "animation.rafale.air_brake_down" : "animation.rafale.air_brake_up", 0);
            ctx.playAnimation(brake ? "animation.rafale.air_brake_up" : "animation.rafale.air_brake_down", AnimationPlayType.PLAY_ONCE_HOLD, 0);
        }
    }
}
