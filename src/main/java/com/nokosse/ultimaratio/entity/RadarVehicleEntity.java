package com.nokosse.ultimaratio.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import com.atsuishio.superbwarfare.block.entity.FuMO25BlockEntity;
import com.atsuishio.superbwarfare.client.animation.AnimationPlayType;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationContext;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationInstance;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.github.mcmodderanchor.simplebedrockmodel.v1.common.animation.BedrockAnimation;
import com.nokosse.ultimaratio.client.MotorSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeConfigSpec;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.UUID;

/**
 * A radar truck of the SAMP/T battery (ARABEL, NG) or the VCMR: the button under its inventory deploys the radar (it
 * then scans through {@link MobileRadar}) or folds it. It needs energy to deploy and folds by itself once the energy runs out.
 */
public abstract class RadarVehicleEntity extends VehicleEntity {
    public static final EntityDataAccessor<Boolean> DEPLOYED =
            SynchedEntityData.defineId(RadarVehicleEntity.class, EntityDataSerializers.BOOLEAN);
    /** Entity id the radar is locked on (it stops turning and follows it), -1: none. Not saved: ids change on reload. */
    public static final EntityDataAccessor<Integer> LOCK_TARGET =
            SynchedEntityData.defineId(RadarVehicleEntity.class, EntityDataSerializers.INT);
    /** Where the locked target is (server, every tick): the antenna follows it past the client's render distance. */
    public static final EntityDataAccessor<Vector3f> LOCK_POS =
            SynchedEntityData.defineId(RadarVehicleEntity.class, EntityDataSerializers.VECTOR3);

    private final MobileRadar mobileRadar;
    private final String deployAnim;
    private final String foldAnim;
    /** Length of the deploy clip: the dish only starts turning once it is up. */
    private final int deployAnimTicks;
    /** Whoever switched the radar on (saved): the scan goes to them when nobody sits in the truck. */
    private UUID radarActivator;
    /** Server: ticks since deployed; the radar only transmits once the deploy clip is over. Not saved: a reload replays it. */
    private int deployedTicks;
    private boolean clientDeployed;
    private int clientDeployStartTick = -1;
    /** Client: the antenna's turn (degrees, rotateY), this tick and last; it slews toward a locked target at its turning speed. */
    private float dishDeg, dishDegO;
    private MotorSounds.Antenna dishSound;

    protected RadarVehicleEntity(EntityType<? extends RadarVehicleEntity> type, Level level, ForgeConfigSpec.DoubleValue range,
                                 String deployAnim, String foldAnim, int deployAnimTicks) {
        this(type, level, new MobileRadar(range), deployAnim, foldAnim, deployAnimTicks);
    }

    RadarVehicleEntity(EntityType<? extends RadarVehicleEntity> type, Level level, MobileRadar radar,
                       String deployAnim, String foldAnim, int deployAnimTicks) {
        super(type, level);
        this.mobileRadar = radar;
        this.deployAnim = deployAnim;
        this.foldAnim = foldAnim;
        this.deployAnimTicks = deployAnimTicks;
    }

    public boolean isRadarDeployed() {
        return this.entityData.get(DEPLOYED);
    }

    public void setRadarDeployed(boolean deployed) {
        this.entityData.set(DEPLOYED, deployed);
    }

    /** Picture range and antenna turn time, for the scope. */
    public double radarRange() {
        return this.mobileRadar.range();
    }

    public int radarCycleTicks() {
        return this.mobileRadar.cycleTicks();
    }

    /** The radar button under the inventory (FighterRadarToggleMessage): on = deployed, off = folded. Needs energy to deploy. */
    public void toggleRadar(Player player) {
        if (this.isWreck() || this.getLocked()) {
            return;
        }
        boolean deploy = !this.isRadarDeployed();
        // switched on by anyone (who then runs it), off only by that player's team, as a MAMBA's auto fire
        if (!deploy && !OwnerTeam.canControl(this.level(), this.radarActivator, player)) {
            player.displayClientMessage(Component.translatable("tips.ultimaratio.auto.other_team")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (deploy && this.getEnergy() < FuMO25BlockEntity.DEFAULT_MIN_ENERGY) {
            player.displayClientMessage(Component.translatable("tips.ultimaratio.radar.no_energy")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        if (deploy && !this.hasSky()) {
            player.displayClientMessage(Component.translatable("tips.ultimaratio.radar.no_sky")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        this.setRadarDeployed(deploy);
        this.radarActivator = deploy ? player.getUUID() : null;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DEPLOYED, false);
        this.entityData.define(LOCK_TARGET, -1);
        this.entityData.define(LOCK_POS, new Vector3f());
    }

    public int lockTarget() {
        return this.entityData.get(LOCK_TARGET);
    }

    /** Lock on {@code id} (RadarLockMessage) if the radar is up and the target in range; -1 unlocks. */
    public void lock(int id) {
        // a client may name any entity id: only one the scope shows, or the lock would reveal what the radar never saw
        if (id >= 0 && (!this.isRadarDeployed() || !(this.level() instanceof ServerLevel level) || !this.mobileRadar.holds(id)
                || RadarTracks.lockable(level, id, this.position(), this.radarRange()) == null)) {
            return;
        }
        this.entityData.set(LOCK_TARGET, id);
    }

    /** Open sky above the antenna (RadarSky). */
    private boolean hasSky() {
        return RadarSky.clear(this.level(), this.skyOrigin());
    }

    /** Where the sky cone starts: the antenna, where MobileRadar scans from. */
    public Vec3 skyOrigin() {
        return this.position().add(0, 3.5, 0);
    }

    /** Server: the locked target, while it is alive and in range; the lock drops otherwise. */
    @Nullable
    Entity lockedEntity() {
        if (this.lockTarget() < 0 || !(this.level() instanceof ServerLevel level)) {
            return null;
        }
        Entity e = this.isRadarDeployed() ? RadarTracks.lockable(level, this.lockTarget(), this.position(), this.radarRange()) : null;
        if (e == null) {
            this.entityData.set(LOCK_TARGET, -1);
        } else {
            this.entityData.set(LOCK_POS, e.position().toVector3f());
        }
        return e;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("RadarDeployed", this.isRadarDeployed());
        if (this.radarActivator != null) {
            compound.putUUID("RadarActivator", this.radarActivator);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (compound.contains("RadarDeployed")) {
            this.setRadarDeployed(compound.getBoolean("RadarDeployed"));
        }
        this.radarActivator = compound.hasUUID("RadarActivator") ? compound.getUUID("RadarActivator") : null;
    }

    @Override
    public void baseTick() {
        super.baseTick();
        if (!this.level().isClientSide) {
            Player activator = this.radarActivator == null ? null : this.level().getPlayerByUUID(this.radarActivator);
            this.deployedTicks = this.isRadarDeployed() ? this.deployedTicks + 1 : 0;
            // covered over (driven under a roof, buried): it folds
            if (this.isRadarDeployed() && this.tickCount % 20 == 0 && !this.hasSky()) {
                this.setRadarDeployed(false);
                if (activator != null) {
                    activator.displayClientMessage(Component.translatable("tips.ultimaratio.radar.no_sky")
                            .withStyle(ChatFormatting.RED), true);
                }
            }
            if (!this.isRadarDeployed() || this.deployedTicks > this.deployAnimTicks) {
                this.mobileRadar.tick(this, this.isRadarDeployed(), activator);
                if (this.isRadarDeployed() && !this.mobileRadar.isActive()) {
                    this.setRadarDeployed(false);
                }
            }
        } else {
            this.tickDeployAnimation();
            this.tickDishSound();
        }
    }

    /** Plays over the deploy clip (tools/mica_sounds.py). Null: nothing moves, silent. */
    @Nullable
    protected SoundEvent deploySound() {
        return null;
    }

    @Nullable
    protected SoundEvent foldSound() {
        return null;
    }

    /** Degrees from the model's front to its antenna's face (180: the antenna faces the truck's back). */
    protected float dishFrontOffset() {
        return 0F;
    }

    /** One turn every 20 ticks. */
    private static final float DISH_SPEED = 18F;
    /** Share of the gap to a locked target the antenna closes each tick. */
    public static final float LOCK_EASE = 0.25F;

    private void tickDishSound() {
        this.dishDegO = this.dishDeg;
        if (!this.isRadarDishSpinning()) {
            // folded: the fold clip needs it straight
            this.dishDeg = this.dishDegO = 0F;
        } else {
            Entity loaded = this.lockTarget() < 0 ? null : this.level().getEntity(this.lockTarget());
            // beyond render distance the client has no entity: the server's synced position
            Vec3 target = this.lockTarget() < 0 ? null : loaded != null ? loaded.position() : new Vec3(this.entityData.get(LOCK_POS));
            float step = DISH_SPEED;
            if (target != null) {
                Vec3 to = target.subtract(this.position());
                float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
                // rotateY(a) turns the model's +Z toward +X, the opposite way to Minecraft's yaw
                // eased, not snapped: the target's position comes in uneven network steps
                step = Mth.clamp(LOCK_EASE * Mth.wrapDegrees(-Mth.wrapDegrees(yaw - this.getYRot()) + this.dishFrontOffset() - this.dishDeg),
                        -DISH_SPEED, DISH_SPEED);
            }
            this.dishDeg = Mth.wrapDegrees(this.dishDeg + step);
            this.dishDegO = this.dishDeg - step;
        }
        if (this.dishSound == null) {
            this.dishSound = new MotorSounds.Antenna(this::position, 0.6F, 1.0F, () -> !this.isRemoved());
        }
        this.dishSound.tick(this.dishDeg - this.dishDegO, DISH_SPEED);
    }

    private void tickDeployAnimation() {
        boolean deployed = this.isRadarDeployed();
        if (deployed == this.clientDeployed) {
            return;
        }
        VehicleAnimationInstance<?> anim = this.getAnim();
        VehicleAnimationContext<?> context = anim == null ? null : anim.getContext();
        if (context == null) {
            return;
        }
        if (deployed) {
            context.stopAnimation(this.resolveClip(context, this.foldAnim), 2);
            context.playAnimation(this.resolveClip(context, this.deployAnim), AnimationPlayType.PLAY_ONCE_HOLD, 2);
            this.clientDeployStartTick = this.tickCount;
        } else {
            context.stopAnimation(this.resolveClip(context, this.deployAnim), 2);
            context.playAnimation(this.resolveClip(context, this.foldAnim), AnimationPlayType.PLAY_ONCE_HOLD, 2);
            this.clientDeployStartTick = -1;
        }
        this.clientDeployed = deployed;
        SoundEvent sound = deployed ? this.deploySound() : this.foldSound();
        if (sound != null && !this.isWreck()) {
            MotorSounds.move(this, sound);
        }
    }

    /** Client: the radar is up (its deploy clip has played) and its antenna turns. */
    public boolean isRadarDishSpinning() {
        return this.isRadarDeployed()
                && this.clientDeployStartTick >= 0
                && this.tickCount - this.clientDeployStartTick >= this.deployAnimTicks;
    }

    /** Client: share of the deploy clip played while the radar is coming up (its scope's boot screen), else -1. */
    public float radarBootProgress(float partialTick) {
        if (!this.isRadarDeployed() || this.clientDeployStartTick < 0 || this.isRadarDishSpinning()) {
            return -1F;
        }
        return Math.min(1F, (this.tickCount - this.clientDeployStartTick + partialTick) / Math.max(1, this.deployAnimTicks));
    }

    public int deployAnimTicks() {
        return this.deployAnimTicks;
    }

    /** Client: antenna turn for rotateY: one turn every 20 ticks once up; locked, slewed toward the target. */
    public float getRadarDishYawRad(float partialTick) {
        return Mth.lerp(partialTick, this.dishDegO, this.dishDeg) * Mth.DEG_TO_RAD;
    }

    /** Exported clips are named with or without the "animation." prefix depending on the model. */
    private String resolveClip(VehicleAnimationContext<?> context, String name) {
        HashMap<String, BedrockAnimation> animations = context.getAnimations();
        if (animations.containsKey(name)) {
            return name;
        }
        String other = name.startsWith("animation.") ? name.substring("animation.".length()) : "animation." + name;
        return animations.containsKey(other) ? other : name;
    }
}
