package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.client.sound.VehicleSoundInstance;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.nokosse.ultimaratio.entity.A400mEntity;
import com.nokosse.ultimaratio.entity.RafaleEntity;
import com.nokosse.ultimaratio.init.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.nokosse.ultimaratio.UltimaRatio;

/**
 * Cockpit sounds (Rafale, A400M): in first person on board, the outside loop is muted and the cockpit loop plays instead, with a
 * soft airflow layer once the power gauge goes past green into orange (SBW AircraftHud: power > 1).
 */
@Mod.EventBusSubscriber(modid = UltimaRatio.MODID, value = Dist.CLIENT)
public final class RafaleSounds {
    private RafaleSounds() {
    }

    /** "1pp" for the sounds: first person, or aiming (zoom) with weapon 0 or 1, which switches the view inside. */
    public static boolean inCockpit(VehicleEntity rafale) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getVehicle() != rafale) {
            return false;
        }
        int weapon = rafale.getSelectedWeapon(rafale.getSeatIndex(mc.player));
        return mc.options.getCameraType().isFirstPerson() || ClientEventHandler.zoomVehicle && (weapon == 0 || weapon == 1);
    }

    /** Called client-side when the engine starts (or the jet loads with its engine running). */
    public static void start(RafaleEntity rafale) {
        var sounds = Minecraft.getInstance().getSoundManager();
        sounds.play(new Cockpit(ModSounds.RAFALE_ENGINE_INTERIOR.get(), rafale, Mode.COCKPIT));
        sounds.play(new Cockpit(ModSounds.RAFALE_AIR_INTERIOR.get(), rafale, Mode.AIR));
        sounds.play(new Cockpit(ModSounds.RAFALE_AFTERBURNER_3P.get(), rafale, Mode.AFTERBURNER_3P));
        sounds.play(new Cockpit(ModSounds.RAFALE_AFTERBURNER_3P_TOP.get(), rafale, Mode.AFTERBURNER_3P));
        sounds.play(new Cockpit(ModSounds.RAFALE_IDLE_3P.get(), rafale, Mode.IDLE_3P));
    }

    /** A400M: the cockpit loop (power above idle) and the idle one, crossfaded over 1 s. */
    public static void startA400m(VehicleEntity vehicle) {
        var sounds = Minecraft.getInstance().getSoundManager();
        sounds.play(new Cockpit(ModSounds.A400M_ENGINE_INTERIOR.get(), vehicle, Mode.LOAD));
        sounds.play(new Cockpit(ModSounds.A400M_ENGINE_IDLE_INTERIOR.get(), vehicle, Mode.IDLE));
    }

    /** A400M engine off (gauge at 0): shutdown sound in third person only. */
    public static void stopA400m(VehicleEntity vehicle) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getVehicle() != vehicle || inCockpit(vehicle)) {
            return;
        }
        mc.getSoundManager().play(new EntityBoundSoundInstance(ModSounds.A400M_ENGINE_STOP_3P.get(), SoundSource.AMBIENT,
                1F, 1F, vehicle, vehicle.getRandom().nextLong()));
    }

    /** shortcut: "idle" = gauge under 30 %, no real idle state in SBW; tune if it feels off. */
    private static final float IDLE_POWER = 0.3F;

    private enum Mode { COCKPIT, AIR, AFTERBURNER_3P, IDLE_3P, LOAD, IDLE }

    /** On board in third person, engine on and off the ground: the base loop is the 3pp idle one. */
    public static boolean idle3pActive(RafaleEntity rafale) {
        var mc = Minecraft.getInstance();
        return mc.player != null && mc.player.getVehicle() == rafale && !inCockpit(rafale)
                && rafale.engineSoundOn() && !rafale.onGround();
    }

    /** Airflow layer: soft, faded in/out over 1 s. */
    private static final float AIR_VOLUME = 0.3F;
    private static final float AIR_FADE = 0.05F;
    /** 3pp afterburner (Ctrl, not W): fade in 0.5 s, out 1 s. */
    private static final float AB_FADE_IN = 0.1F;
    private static final float AB_FADE_OUT = 0.05F;

    /** Gear is mid-travel: SBW's synced gear angle strictly between 0 (down) and 1 (up). */
    public static boolean gearMoving(RafaleEntity rafale) {
        float rot = rafale.getSynchedGearRot();
        return rot > 0F && rot < 1F;
    }

    /** Called client-side when the gear starts or stops moving (up or down): thunk, loop all along, thunk. */
    public static void gear(RafaleEntity rafale, boolean moving) {
        var sounds = Minecraft.getInstance().getSoundManager();
        sounds.play(new EntityBoundSoundInstance(ModSounds.RAFALE_GEAR_START.get(), SoundSource.AMBIENT, 1F, 1F, rafale,
                rafale.getRandom().nextLong()));
        if (moving) {
            sounds.play(new GearLoop(rafale));
        }
    }

    private static class GearLoop extends AbstractTickableSoundInstance {
        private final RafaleEntity rafale;

        GearLoop(RafaleEntity rafale) {
            super(ModSounds.RAFALE_GEAR_LOOP.get(), SoundSource.AMBIENT, rafale.getRandom());
            this.rafale = rafale;
            this.looping = true;
            this.delay = 0;
            this.x = rafale.getX();
            this.y = rafale.getY();
            this.z = rafale.getZ();
        }

        @Override
        public void tick() {
            if (this.rafale.isRemoved() || !gearMoving(this.rafale)) {
                this.stop();
                return;
            }
            this.x = this.rafale.getX();
            this.y = this.rafale.getY();
            this.z = this.rafale.getZ();
        }
    }

    /** Called client-side when the engine stops: shutdown sound for the pilot, 1pp or 3pp version. */
    public static void stop(RafaleEntity rafale) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.player.getVehicle() != rafale) {
            return;
        }
        var sound = inCockpit(rafale) ? ModSounds.RAFALE_ENGINE_STOP_INTERIOR.get() : ModSounds.RAFALE_ENGINE_STOP_3P.get();
        mc.getSoundManager().play(new EntityBoundSoundInstance(sound, SoundSource.AMBIENT, 1F, 1F, rafale,
                rafale.getRandom().nextLong()));
    }

    /** SBW broadcasts the ignition (EngineStartSound) to everyone: for the pilot in 1pp, swap it for the cockpit one. */
    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        var sound = event.getSound();
        var player = Minecraft.getInstance().player;
        if (sound == null || player == null || !sound.getLocation().equals(ModSounds.RAFALE_ENGINE_START.getId())
                || !(player.getVehicle() instanceof RafaleEntity rafale) || !inCockpit(rafale)
                || rafale.distanceToSqr(sound.getX(), sound.getY(), sound.getZ()) > 16) {
            return;
        }
        event.setSound(new EntityBoundSoundInstance(ModSounds.RAFALE_ENGINE_START_INTERIOR.get(), SoundSource.AMBIENT,
                1F, 1F, rafale, rafale.getRandom().nextLong()));
    }

    private static class Cockpit extends VehicleSoundInstance {
        private final Mode mode;
        private float fade;

        Cockpit(SoundEvent sound, VehicleEntity vehicle, Mode mode) {
            super(sound, Minecraft.getInstance(), vehicle);
            this.mode = mode;
        }

        /** Cockpit layers sit on the listener: the A400M is 45 blocks long, its seats are far from its origin. */
        @Override
        public void tick() {
            super.tick();
            var player = Minecraft.getInstance().player;
            if (player != null && (this.mode == Mode.COCKPIT || this.mode == Mode.AIR || this.mode == Mode.LOAD || this.mode == Mode.IDLE)) {
                this.x = player.getX();
                this.y = player.getY();
                this.z = player.getZ();
            }
        }

        @Override
        public boolean canStartSilent() {
            return true; // starts muted when the engine is lit from outside
        }

        @Override
        protected boolean canPlay(VehicleEntity vehicle) {
            return vehicle instanceof RafaleEntity rafale ? rafale.engineSoundOn()
                    : vehicle instanceof A400mEntity a400m ? a400m.engineSoundOn() : vehicle.engineRunning();
        }

        @Override
        protected float getPitch(VehicleEntity vehicle) {
            return 0.8F + 0.4F * Mth.clamp(Math.abs(vehicle.getPower()), 0F, 1F);
        }

        @Override
        protected float getVolume(VehicleEntity vehicle) {
            boolean cockpit = inCockpit(vehicle);
            switch (this.mode) {
                case COCKPIT:
                    return cockpit ? 1F : 0F;
                case AIR:
                    this.fade = Mth.approach(this.fade, cockpit && vehicle.getPower() > 1F ? 1F : 0F, AIR_FADE);
                    return this.fade * AIR_VOLUME;
                case LOAD:
                case IDLE:
                    boolean idle = Math.abs(vehicle.getPower()) < IDLE_POWER;
                    this.fade = Mth.approach(this.fade, cockpit && idle == (this.mode == Mode.IDLE) ? 1F : 0F, 0.05F);
                    return this.fade;
                case IDLE_3P:
                    return ((RafaleEntity) vehicle).idle3pFade;
                default: // AFTERBURNER_3P: on board in third person, Ctrl held
                    var mc = Minecraft.getInstance();
                    boolean on = mc.player != null && mc.player.getVehicle() == vehicle
                            && !inCockpit(vehicle) && vehicle.sprintInputDown() && ((RafaleEntity) vehicle).engineSoundOn();
                    this.fade = Mth.approach(this.fade, on ? 1F : 0F, on ? AB_FADE_IN : AB_FADE_OUT);
                    return this.fade;
            }
        }
    }
}
