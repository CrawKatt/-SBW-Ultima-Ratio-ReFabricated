package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.client.animation.AnimationPlayType;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationContext;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationInstance;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleVecUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Le Triomphant: a ballistic missile submarine. On the surface it is SBW's ship engine, untouched. Shift floods the
 * ballast and dives, Space blows it and rises; once dived the boat is trimmed neutral and holds its depth.
 */
public class TriomphantEntity extends VehicleEntity {
    /** Water over the keel beyond which the boat is dived. Surfaced, SBW floats it at Gravity / Buoyancy = 5 blocks. */
    private static final double DIVED_DEPTH = 5.25;
    private static final double DIVE_RATE = 0.08;
    /** 1 block per tick = 72 km/h. The engine is tuned to reach more than these, this caps it exactly. */
    private static final double CRUISE_SPEED = 30 / 72.0;
    private static final double BOOST_SPEED = 50 / 72.0;
    /** The propeller hub, in vehicle coordinates: just behind the stern (model pivot z = -30.1) and 2.75 above the keel. */
    private static final double PROPELLER_Z = -31.4;
    private static final double PROPELLER_Y = 2.75;
    /** Hatches trap1..trap16, in vehicle coordinates: {x, z}. A missile leaves from under the hatch nearest to it. */
    private static final double[][] HATCHES = {
            {-0.97, 7.66}, {0.97, 7.66}, {0.97, 2.35}, {0.97, 4.1}, {-0.97, 2.35}, {-0.97, 4.1}, {-0.97, 5.91}, {0.97, -7.65},
            {0.97, 5.91}, {-0.97, -5.9}, {0.97, -5.9}, {0.97, -11.21}, {0.97, -9.46}, {-0.97, -11.21}, {-0.97, -9.46}, {-0.97, -7.65}};
    /** A hatch stays open this long after its missile leaves, then closes. */
    private static final int HATCH_OPEN_TICKS = 80;
    private final int[] hatchTimer = new int[HATCHES.length];
    private double diveSpeed;
    private double speedCap = CRUISE_SPEED;

    public TriomphantEntity(EntityType<? extends TriomphantEntity> type, Level level) {
        super(type, level);
    }

    private static String hatchAnimation(int hatch) {
        return "animation.trap" + (hatch + 1) + ".open";
    }

    /** Client side: a missile has just left its tube at this world position. Its hatch opens (see HATCH_OPEN_TICKS). */
    public void openHatchAt(Vec3 pos) {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double dx = pos.x - this.getX(), dz = pos.z - this.getZ();
        double x = dx * Mth.cos(yaw) + dz * Mth.sin(yaw), z = -dx * Mth.sin(yaw) + dz * Mth.cos(yaw);
        int nearest = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < HATCHES.length; i++) {
            double distance = Math.pow(x - HATCHES[i][0], 2) + Math.pow(z - HATCHES[i][1], 2);
            if (distance < best) {
                best = distance;
                nearest = i;
            }
        }
        VehicleAnimationInstance<?> anim = this.getAnim();
        VehicleAnimationContext<?> context = anim == null ? null : anim.getContext();
        if (context != null) {
            context.playAnimation(hatchAnimation(nearest), AnimationPlayType.PLAY_ONCE_HOLD, 0);
            this.hatchTimer[nearest] = HATCH_OPEN_TICKS;
        }
    }

    @Override
    public void baseTick() {
        super.baseTick();
        if (this.level().isClientSide) {
            for (int i = 0; i < this.hatchTimer.length; i++) {
                if (this.hatchTimer[i] > 0 && --this.hatchTimer[i] == 0) {
                    VehicleAnimationInstance<?> anim = this.getAnim();
                    if (anim != null && anim.getContext() != null) {
                        anim.getContext().stopAnimation(hatchAnimation(i), 5);
                    }
                }
            }
        }
    }

    @Override
    public void travel() {
        super.travel();
        if (this.leftInputDown() || this.rightInputDown()) {
            // SBW's ship engine bleeds 2 % of the power every tick the helm is turned, which pins it near 17 % and the
            // boat near 2 km/h; give it back so the boat turns at speed
            this.setPower(Math.min(this.getPower() / 0.98F, 1.3F));
        }
        for (Entity passenger : this.getPassengers()) {
            passenger.setAirSupply(passenger.getMaxAirSupply()); // the crew breathes the boat's air
        }

        // Ctrl boosts: the cap eases between the two speeds so letting go of it brakes over a few seconds, not at once
        this.speedCap += ((this.sprintInputDown() ? BOOST_SPEED : CRUISE_SPEED) - this.speedCap) * 0.02;
        Vec3 motion = this.getDeltaMovement();
        double horizontal = motion.horizontalDistance();
        if (horizontal > this.speedCap) {
            double scale = this.speedCap / horizontal;
            this.setDeltaMovement(motion.x * scale, motion.y, motion.z * scale);
        }

        if (this.level().isClientSide) {
            this.propellerBubbles();
        }

        boolean dived = VehicleVecUtils.getSubmergedHeight(this) > DIVED_DEPTH;
        boolean crewed = this.getFirstPassenger() != null && this.getEnergy() > 0;
        double target = !crewed ? 0 : this.downInputDown() ? -DIVE_RATE : this.upInputDown() && dived ? DIVE_RATE : 0;
        if (!dived && target == 0) {
            this.diveSpeed = 0; // surfaced: the ship engine's buoyancy carries the boat
            return;
        }
        this.diveSpeed += (target - this.diveSpeed) * 0.04;
        motion = this.getDeltaMovement();
        // replaces the engine's buoyancy; baseTick takes gravity off again before it moves the boat. No pitch: the boat
        // dives and rises level, like a ballast-trimmed submarine does
        this.setDeltaMovement(motion.x, this.diveSpeed + this.computed().getGravity(), motion.z);
    }

    /** A wake of bubbles behind the propeller, thicker with the throttle. Only while the hub is under water. */
    private void propellerBubbles() {
        double power = this.getPower();
        if (Math.abs(power) < 0.05) {
            return;
        }
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        double bowX = -Mth.sin(yaw), bowZ = Mth.cos(yaw);
        double hubX = this.getX() + bowX * PROPELLER_Z, hubY = this.getY() + PROPELLER_Y, hubZ = this.getZ() + bowZ * PROPELLER_Z;
        if (!this.level().getFluidState(BlockPos.containing(hubX, hubY, hubZ)).is(FluidTags.WATER)) {
            return;
        }
        double jet = -Math.signum(power) * (0.5 + 0.8 * Math.abs(power)); // the particle keeps a fifth of it
        int count = 1 + (int) (Math.abs(power) * 5);
        for (int i = 0; i < count; i++) {
            float angle = this.random.nextFloat() * Mth.TWO_PI;
            double radius = Math.sqrt(this.random.nextDouble()) * 1.3; // the rotor is 1.5 blocks across
            double side = Mth.cos(angle) * radius;
            this.level().addParticle(ParticleTypes.BUBBLE,
                    hubX + Mth.cos(yaw) * side, hubY + Mth.sin(angle) * radius, hubZ + Mth.sin(yaw) * side,
                    bowX * jet, 0.15, bowZ * jet);
        }
    }
}
