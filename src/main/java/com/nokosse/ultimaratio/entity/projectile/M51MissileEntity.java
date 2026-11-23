package com.nokosse.ultimaratio.entity.projectile;

import com.atsuishio.superbwarfare.client.particle.CustomCloudOption;
import com.nokosse.ultimaratio.entity.TriomphantEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * M51: the submarine-launched ballistic missile. It reuses the HADES model and flight; only the launch differs. Fired
 * from under water it is ejected cold, at a steady speed and with its motor off, up through the water; it keeps coasting
 * a few blocks into the air and only then ignites (the base missile's ignition, from its tick 8 on). Fired from the
 * surface it flies like a HADES. Its warhead is ten times the Kalibr's, with a crater and a mushroom cloud.
 */
public class M51MissileEntity extends HadesMissileEntity {
    public static final ResourceLocation MODEL_FILE =
            new ResourceLocation("ultimaratio", "models/bedrock/projectile/m51_missile.geo.json");
    private static final double EJECTION_SPEED = 1.0;
    /** The base missile's tick counter is held here: its ignition sound is at tick 8 and nothing can hit before tick 10. */
    private static final int HELD_TICK = 8;
    /** Ticks of free flight above the surface before the motor lights (about 8 blocks at EJECTION_SPEED). */
    private static final int COAST_TICKS = 8;

    /** Big smoke puffs per tick behind the flying missile. */
    private static final int SMOKE_PER_TICK = 6;

    /** The M51 climbs to this altitude, whatever the range, before it comes down on its target. */
    private static final double APEX = 1000;
    private static final double CRUISE_SPEED = 6;
    /** Mach 2 (686 m/s = 34 blocks a tick) is reached on the way down, after a hard acceleration from the apex. */
    private static final double DIVE_SPEED = 34;
    private static final double ACCELERATION = 0.08;
    private static final double DIVE_ACCELERATION = 0.9;

    private Vec3 ejection;
    private double startY, startDistance, speed;
    private boolean launchedUnderwater;
    private boolean ejecting;
    private boolean hatchOpened;
    private boolean ignited;
    private int coasted;

    public M51MissileEntity(EntityType<? extends M51MissileEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected ResourceLocation modelFile() {
        return MODEL_FILE;
    }

    /** The M51 warhead (see M51Blast): the numbers are the weapon's own, in triomphant.json. */
    @Override
    public void causeExplode(Vec3 vec3) {
        if (!this.getExploded() && this.level() instanceof ServerLevel level) {
            this.setExploded(true);
            M51Blast.detonate(level, vec3, this, this.getOwner(), this.getExplosionDamageValue(), this.getExplosionRadiusValue());
        }
        if (this.discardAfterExplode()) {
            this.discard();
        }
    }

    /** While ejecting, water is no wall: the base ray would hit the surface and blow the missile up on the boat. */
    @Override
    public boolean canPassThroughFluid() {
        return this.ejecting;
    }

    @Override
    public void tick() {
        if (this.level().isClientSide) {
            if (!this.hatchOpened) { // not tickCount: the cold ejection holds that counter
                this.hatchOpened = true;
                this.openHatchOfLauncher();
            }
            this.smokeTrail();
        }
        boolean wet = this.level().getFluidState(BlockPos.containing(this.position())).is(FluidTags.WATER);
        if (this.ejection == null) {
            Vec3 motion = this.getDeltaMovement();
            this.ejection = (motion.lengthSqr() > 1.0E-6 ? motion : this.getLookAngle()).normalize().scale(EJECTION_SPEED);
            this.launchedUnderwater = wet;
        }
        this.ejecting = this.launchedUnderwater && !this.ignited;
        if (!this.ejecting) {
            Vec3 bell = this.bellVelocity();
            if (bell != null) { // the base flight's guidance is replaced; its hit detection and explosion are kept
                this.setDeltaMovement(bell);
                this.faceMotion();
            }
            super.tick();
            if (bell != null) {
                this.setDeltaMovement(bell);
                this.faceMotion();
            }
            return;
        }

        if (!wet) {
            this.coasted++;
        }
        this.ignited = this.coasted >= COAST_TICKS;
        this.setDeltaMovement(this.ejection);
        super.tick();
        this.setDeltaMovement(this.ejection); // the base flight's gravity and drag are not wanted yet
        // held at HELD_TICK; on the last coasting tick one lower, so the next tick is tick 8: ignition sound and smoke
        this.tickCount = this.ignited ? HELD_TICK - 1 : HELD_TICK;
    }

    /** Client: the submarine this missile came out of opens the hatch it left by. */
    private void openHatchOfLauncher() {
        TriomphantEntity nearest = null;
        for (TriomphantEntity boat : this.level().getEntitiesOfClass(TriomphantEntity.class, this.getBoundingBox().inflate(40))) {
            if (nearest == null || boat.distanceToSqr(this) < nearest.distanceToSqr(this)) {
                nearest = boat;
            }
        }
        if (nearest != null) {
            nearest.openHatchAt(this.position());
        }
    }

    /** Client: a thick, heavy column of smoke left behind the missile once the motor is lit. */
    private void smokeTrail() {
        if (this.launchedUnderwater && !this.ignited) {
            return; // still being ejected cold
        }
        Vec3 back = this.getDeltaMovement().lengthSqr() > 1.0E-4 ? this.getDeltaMovement().normalize().scale(-1) : this.getLookAngle().scale(-1);
        for (int i = 0; i < SMOKE_PER_TICK; i++) {
            Vec3 at = this.position().add(back.scale(1.5 + this.random.nextDouble() * 4)).add(
                    (this.random.nextDouble() - 0.5) * 2, (this.random.nextDouble() - 0.5) * 2, (this.random.nextDouble() - 0.5) * 2);
            float grey = 0.55F + this.random.nextFloat() * 0.3F;
            this.level().addAlwaysVisibleParticle(new CustomCloudOption(grey, grey, grey, 200 + this.random.nextInt(120), 14 + this.random.nextFloat() * 8, 0, true, true),
                    true, at.x, at.y, at.z, back.x * 0.05, back.y * 0.05 + 0.01, back.z * 0.05);
        }
    }

    /**
     * A bell, not the Kalibr's climb-cruise-dive: the path in the vertical plane to the target is the straight line
     * from launch to target plus a lift of sin(pi s)^0.5 (s = share of the ground distance covered), which peaks at APEX
     * halfway. The root makes both ends near vertical: it leaves the sea straight up and falls on the target almost
     * straight down. Each tick the missile heads for the point of the path a few ticks ahead, so it also recovers from
     * being pushed off it. Server only; null (base flight) with no target.
     */
    private Vec3 bellVelocity() {
        Vec3 target = this.getTargetPos();
        if (target == null || !(this.level() instanceof ServerLevel)) {
            return null;
        }
        Vec3 here = this.position();
        double toX = target.x - here.x, toZ = target.z - here.z;
        double remaining = Math.sqrt(toX * toX + toZ * toZ);
        if (this.startDistance == 0) {
            this.startY = here.y;
            this.startDistance = Math.max(remaining, 1);
            this.speed = Math.max(this.getDeltaMovement().length(), 1);
        }
        boolean diving = remaining < this.startDistance * 0.5; // past the apex: it falls and accelerates hard
        this.speed = diving ? Math.min(this.speed + DIVE_ACCELERATION, DIVE_SPEED) : Math.min(this.speed + ACCELERATION, CRUISE_SPEED);

        double ahead = Math.min(Math.max(this.speed * 4, 20), remaining);
        double s = 1 - (remaining - ahead) / this.startDistance;
        Vec3 aim;
        if (remaining - ahead <= 1) {
            aim = target;
        } else {
            double base = this.startY + (target.y - this.startY) * s;
            double lift = Math.max(APEX - (this.startY + target.y) / 2, 200);
            double height = base + lift * Math.sqrt(Math.sin(Math.PI * Math.min(s, 1)));
            aim = new Vec3(here.x + toX / remaining * ahead, height, here.z + toZ / remaining * ahead);
        }
        return aim.subtract(here).normalize().scale(this.speed);
    }

    /** Turns the missile to where it is going (the renderer and the base flight read the look angle). */
    private void faceMotion() {
        Vec3 v = this.getDeltaMovement();
        float yaw = (float) (Math.atan2(-v.x, v.z) * 180 / Math.PI);
        float pitch = (float) (-Math.atan2(v.y, v.horizontalDistance()) * 180 / Math.PI);
        this.setYRot(yaw);
        this.setXRot(pitch);
    }
}
