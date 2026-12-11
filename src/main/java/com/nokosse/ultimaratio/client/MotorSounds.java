package com.nokosse.ultimaratio.client;

import net.minecraft.util.Mth;
import com.nokosse.ultimaratio.init.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** Client: deploy / fold one-shots and the turning radar antennas (start, loop, stop). */
public final class MotorSounds {
    private static final Map<Entity, WeakReference<SoundInstance>> MOVES = new WeakHashMap<>();

    private MotorSounds() {
    }

    /** One-shot cut to the animation (tools/mica_sounds.py); a reversed move cuts the previous one off. */
    public static void move(Entity entity, SoundEvent sound) {
        var sounds = Minecraft.getInstance().getSoundManager();
        var previous = MOVES.get(entity);
        if (previous != null && previous.get() != null) {
            sounds.stop(previous.get());
        }
        var instance = new EntityBoundSoundInstance(sound, SoundSource.NEUTRAL, 2.0F, 1.0F, entity,
                entity.level().getRandom().nextLong());
        MOVES.put(entity, new WeakReference<>(instance));
        sounds.play(instance);
    }

    /** Call when the antenna starts or stops turning; {@code turning} ends the loop. */
    public static void antenna(boolean on, Supplier<Vec3> pos, float volume, float pitch, BooleanSupplier turning) {
        var sounds = Minecraft.getInstance().getSoundManager();
        Vec3 at = pos.get();
        var thunk = on ? ModSounds.RADAR_MOTOR_START.get() : ModSounds.RADAR_MOTOR_STOP.get();
        sounds.play(new SimpleSoundInstance(thunk, SoundSource.NEUTRAL, volume, pitch, RandomSource.create(),
                at.x, at.y, at.z));
        if (on) {
            sounds.play(new Loop(pos, volume, pitch, turning));
        }
    }

    private static class Loop extends AbstractTickableSoundInstance {
        private final Supplier<Vec3> pos;
        private final BooleanSupplier turning;

        Loop(Supplier<Vec3> pos, float volume, float pitch, BooleanSupplier turning) {
            super(ModSounds.RADAR_MOTOR_LOOP.get(), SoundSource.NEUTRAL, RandomSource.create());
            this.pos = pos;
            this.turning = turning;
            this.volume = volume;
            this.pitch = pitch;
            this.looping = true;
            this.delay = 0;
            this.move();
        }

        private void move() {
            Vec3 at = this.pos.get();
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
        }

        @Override
        public void tick() {
            if (!this.turning.getAsBoolean()) {
                this.stop();
                return;
            }
            this.move();
        }
    }

    /**
     * A radar antenna's motor, the way FCP drives its turret traverse: fed the antenna's turn each tick, its loop's
     * volume and pitch follow the speed (a slow slew pitches down), with the start and stop thunks when it starts or
     * stops moving.
     */
    public static final class Antenna {
        private final Supplier<Vec3> pos;
        private final float volume, pitch;
        private final BooleanSupplier alive;
        /** Degrees a tick at full speed. */
        private float nominal;
        private float speed;
        private boolean moving;

        public Antenna(Supplier<Vec3> pos, float volume, float pitch, BooleanSupplier alive) {
            this.pos = pos;
            this.volume = volume;
            this.pitch = pitch;
            this.alive = alive;
        }

        /** {@code turn}: degrees turned this tick; {@code nominal}: degrees a tick when spinning. */
        public void tick(float turn, float nominal) {
            this.nominal = Math.max(nominal, 0.01F);
            // short smoothing, like FCP: the raw speed flickers
            this.speed += (Math.abs(turn) - this.speed) * 0.5F;
            boolean now = this.speed > this.nominal * 0.05F;
            if (now == this.moving) {
                return;
            }
            this.moving = now;
            var sounds = Minecraft.getInstance().getSoundManager();
            Vec3 at = this.pos.get();
            sounds.play(new SimpleSoundInstance(now ? ModSounds.RADAR_MOTOR_START.get() : ModSounds.RADAR_MOTOR_STOP.get(),
                    SoundSource.NEUTRAL, this.volume, this.pitch, RandomSource.create(), at.x, at.y, at.z));
            if (now) {
                sounds.play(new SpeedLoop(this));
            }
        }

        private float share() {
            return Mth.clamp(this.speed / this.nominal, 0F, 1F);
        }
    }

    private static final class SpeedLoop extends Loop {
        private final Antenna antenna;

        SpeedLoop(Antenna antenna) {
            super(antenna.pos, antenna.volume, antenna.pitch, () -> antenna.moving && antenna.alive.getAsBoolean());
            this.antenna = antenna;
            this.follow();
        }

        @Override
        public void tick() {
            super.tick();
            this.follow();
        }

        private void follow() {
            float share = this.antenna.share();
            this.volume = this.antenna.volume * (0.4F + 0.6F * share);
            this.pitch = this.antenna.pitch * (0.6F + 0.4F * share);
        }
    }
}
