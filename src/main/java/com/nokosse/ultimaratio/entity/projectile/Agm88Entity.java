package com.nokosse.ultimaratio.entity.projectile;

import com.atsuishio.superbwarfare.entity.projectile.Agm65Entity;
import com.atsuishio.superbwarfare.init.ModSounds;
import com.atsuishio.superbwarfare.resource.model.ProjectileModelReloadListener;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.baked.BakedBedrockModel;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BakedModelInstance;
import com.nokosse.ultimaratio.entity.Rwr;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * AGM-88 HARM, anti-radiation missile: SBW's AGM-65 (model, trail, explosion) flown its own way: fast and stiff, it
 * turns only ~1.2 degrees a tick. It goes for the ground emitter its pilot picked in its seeker field (ArmClient,
 * Rwr.armTarget) and follows it while it transmits; once the radar stops (switched off, destroyed, unloaded) it carries
 * on to where it last was. Fired with nothing picked, it flies straight on. Passive: nothing warns the target of the
 * lock, only SBW's missile warning once it is close. Ignores flares.
 */
public class Agm88Entity extends Agm65Entity {
    private static final ResourceLocation MODEL =
            new ResourceLocation("superbwarfare", "models/bedrock/projectile/agm_65.geo.json");
    /** Blocks a tick: about 1.5 times the AGM-65's. */
    private static final double SPEED = 11;
    /** Degrees a tick it can turn. */
    private static final float TURN = 1.2F;
    /** Proximity fuse, measured along the path flown this tick (it moves 11 blocks a tick). */
    private static final double FUSE = 4;

    /** The radar followed (Rwr sourceId); null without a target and once it stops transmitting. */
    private String emitter;
    private boolean chosen;
    /** Where the radar last was: aimed at once it goes silent. Null: no target, straight on. */
    private Vec3 lastKnown;
    private Vec3 ahead;

    public Agm88Entity(EntityType<? extends Agm88Entity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        Vec3 from = this.position();
        if (this.level() instanceof ServerLevel level) {
            if (!this.chosen) {
                this.chosen = true;
                this.emitter = Rwr.armTarget(level, this.getOwner());
            }
            if (this.emitter != null) {
                Vec3 at = Rwr.groundEmitter(level, this.emitter);
                if (at == null) {
                    this.emitter = null;
                } else {
                    this.lastKnown = at;
                    if (this.position().distanceTo(at) < 400 && this.tickCount % 20 == 0) {
                        level.playSound(null, BlockPos.containing(at), ModSounds.MISSILE_WARNING.get(), SoundSource.PLAYERS, 2F, 1F);
                    }
                }
            }
            if (this.ahead == null) {
                Vec3 look = this.getLookAngle();
                this.ahead = look.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : look.normalize();
            }
            // SBW's AGM-65 homing (guide type 1, lofted) aimed so that it keeps the missile's own heading: this class steers
            this.setGuideType(1);
            this.setTargetUUID("none");
            Vec3 far = this.position().add(this.getLookAngle().scale(1000));
            double flat = far.subtract(this.position()).horizontalDistance();
            this.setTargetPos(far.subtract(0, flat > 30 ? 0.4 * (flat - 30) : 0, 0));
        }
        super.tick();
        // SBW blows a missile up after 5 s without a target: this one flies on (missileSelfDestructSeconds ends it)
        this.setLostTargetTick(0);
        if (this.level().isClientSide || !this.isAlive() || this.tickCount <= 8) {
            return;
        }
        Vec3 aim = this.lastKnown != null ? this.lastKnown.subtract(this.position()) : this.ahead;
        if (aim.lengthSqr() > 1.0E-4) {
            this.turn(aim.normalize(), TURN);
        }
        this.setDeltaMovement(this.getLookAngle().scale(SPEED));
        if (this.lastKnown != null && distanceToSegment(this.lastKnown, from, this.position()) < FUSE) {
            this.discard();
            this.causeExplode(this.position());
        }
    }

    private static double distanceToSegment(Vec3 point, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double t = ab.lengthSqr() < 1.0E-6 ? 0 : Math.max(0, Math.min(1, point.subtract(a).dot(ab) / ab.lengthSqr()));
        return point.distanceTo(a.add(ab.scale(t)));
    }

    @Override
    public void distractedByDecoy() {
        // homes on radio emission: flares and smoke mean nothing to it
    }

    @Override
    public BakedModelInstance getModelInstance() {
        BakedBedrockModel baked = ProjectileModelReloadListener.INSTANCE.getModel(MODEL);
        return baked == null ? super.getModelInstance() : baked.createInstance();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("UrChosen", this.chosen);
        if (this.emitter != null) {
            tag.putString("UrEmitter", this.emitter);
        }
        if (this.lastKnown != null) {
            tag.putDouble("UrLastX", this.lastKnown.x);
            tag.putDouble("UrLastY", this.lastKnown.y);
            tag.putDouble("UrLastZ", this.lastKnown.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.chosen = tag.getBoolean("UrChosen");
        this.emitter = tag.contains("UrEmitter") ? tag.getString("UrEmitter") : null;
        this.lastKnown = tag.contains("UrLastX")
                ? new Vec3(tag.getDouble("UrLastX"), tag.getDouble("UrLastY"), tag.getDouble("UrLastZ")) : null;
    }
}
