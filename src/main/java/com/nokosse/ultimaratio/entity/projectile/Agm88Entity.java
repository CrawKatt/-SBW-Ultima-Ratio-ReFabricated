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
 * AGM-88 HARM, anti-radiation missile: SBW's AGM-65 (model, flight, lofted homing on a position) aimed at a radar's
 * emission. At launch it takes the emitter the launching aircraft's RWR hears nearest its nose (Rwr.armTarget) and
 * follows it while it transmits. Once it stops (switched off, destroyed, unloaded) the missile never takes it back: it
 * climbs away straight ahead. It self-destructs 60 s after launch. Passive: nothing warns the target of the lock, only
 * SBW's missile warning once it is close. Ignores flares.
 */
public class Agm88Entity extends Agm65Entity {
    private static final ResourceLocation MODEL =
            new ResourceLocation("superbwarfare", "models/bedrock/projectile/agm_65.geo.json");
    private static final int LIFE = 1200;
    /** Proximity fuse: radar antennas are small, and a jet's moves fast. */
    private static final double FUSE = 4;

    /** sourceId of the radar followed; null before the choice and once it is lost. */
    private String emitter;
    private boolean chosen;
    /** Once lost: the level direction it keeps, and the height it climbs to (300 blocks over where it lost the radar). */
    private Vec3 ahead;
    private double ceiling;

    public Agm88Entity(EntityType<? extends Agm88Entity> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        if (this.level() instanceof ServerLevel level) {
            // a position-guided missile: no SBW lock on an entity overrides what it follows
            this.setGuideType(1);
            this.setTargetUUID("none");
            if (!this.chosen) {
                this.chosen = true;
                this.emitter = this.getOwner() == null ? null : Rwr.armTarget(this.getOwner().getRootVehicle());
            }
            if (this.emitter != null) {
                Vec3 at = Rwr.emitting(level, this.emitter);
                if (at == null) {
                    this.emitter = null;
                } else {
                    this.setTargetPos(at);
                    double distance = this.position().distanceTo(at);
                    if (distance < 400 && this.tickCount % 20 == 0) {
                        level.playSound(null, BlockPos.containing(at), ModSounds.MISSILE_WARNING.get(), SoundSource.PLAYERS, 2F, 1F);
                    }
                    if (distance < FUSE) {
                        this.discard();
                        this.causeExplode(this.position());
                        return;
                    }
                }
            }
            if (this.emitter == null) {
                flyOn();
            }
        }
        super.tick();
        // SBW blows a missile up after 5 s without a target: this one flies on to its own 60 s
        this.setLostTargetTick(0);
        if (!this.level().isClientSide && this.tickCount > LIFE && this.isAlive()) {
            this.discard();
            this.causeExplode(this.position());
        }
    }

    /**
     * No emission to follow: straight on, climbing 300 blocks then level. The aim point stays 3000 blocks ahead, lowered
     * by the AGM-65's loft (0.4 x (distance - 30)) so that what it really flies at is the ceiling.
     */
    private void flyOn() {
        if (this.ahead == null) {
            Vec3 flat = new Vec3(this.getLookAngle().x, 0, this.getLookAngle().z);
            this.ahead = flat.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 1) : flat.normalize();
            this.ceiling = this.getY() + 300;
        }
        Vec3 aim = this.position().add(this.ahead.scale(3000));
        this.setTargetPos(new Vec3(aim.x, this.ceiling - 0.4 * (3000 - 30), aim.z));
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.chosen = tag.getBoolean("UrChosen");
        this.emitter = tag.contains("UrEmitter") ? tag.getString("UrEmitter") : null;
    }
}
