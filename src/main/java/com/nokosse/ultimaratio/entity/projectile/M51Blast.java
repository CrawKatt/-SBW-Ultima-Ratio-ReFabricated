package com.nokosse.ultimaratio.entity.projectile;

import com.atsuishio.superbwarfare.Mod;
import com.atsuishio.superbwarfare.client.particle.CustomCloudOption;
import com.atsuishio.superbwarfare.config.server.ExplosionConfig;
import com.atsuishio.superbwarfare.init.ModDamageTypes;
import com.atsuishio.superbwarfare.init.ModParticleTypes;
import com.atsuishio.superbwarfare.init.ModSounds;
import com.atsuishio.superbwarfare.network.message.receive.ShakeClientMessage;
import com.atsuishio.superbwarfare.tools.CustomExplosion;
import com.atsuishio.superbwarfare.tools.ParticleTool;
import com.atsuishio.superbwarfare.tools.SoundTool;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The M51's warhead: damage and radius come from the weapon (triomphant.json: ExplosionDamage / ExplosionRadius, ten
 * times the Kalibr's 1400 and 36). Damage uses SBW's falloff (see damageEntities); the crater is carved by
 * this class, one layer per tick so the server does not stall; the mushroom cloud (fireball, stem, toroidal cap, dust
 * ring) is drawn with SBW's cloud particles, in the manner of AshVehicle's B2 nuke.
 */
public final class M51Blast {
    /**
     * Crater radius as a share of the blast radius. The Kalibr's is about a third of its radius (0.3 here gave 108 blocks);
     * ten times the volume of that is 2.15 times the radius. Ten times the radius would be 1080 blocks, billions of blocks.
     */
    private static final double CRATER_SHARE = 0.65;
    /** Block positions looked at per tick: the crater is dug over several seconds, not in one stalled tick. */
    private static final int POSITIONS_PER_TICK = 150_000;
    /** The cloud is drawn at this multiple of the B2 nuke's. */
    private static final float SCALE = 1.2F;

    private M51Blast() {}

    public static void detonate(ServerLevel level, Vec3 pos, Entity source, @Nullable Entity owner, float damage, float radius) {
        damageEntities(level, pos, source, owner, damage, radius);
        ParticleTool.spawnExplosionParticles(ParticleTool.ParticleType.EPIC, level, pos);

        double x = pos.x, y = pos.y, z = pos.z;
        if (ExplosionConfig.EXPLOSION_DESTROY.get()) {
            crater(level, BlockPos.containing(pos), (int) (radius * CRATER_SHARE));
        }
        shock(level, x, y, z);
        fireball(level, x, y, z);
        stem(level, x, y, z);
        cap(level, x, y, z);
        dust(level, x, y, z);
    }

    // --- damage ---------------------------------------------------------------------------------------------------

    /**
     * SBW's CustomExplosion with this radius would also search the blocks of a 720-block box for a crater (it does so
     * whatever keepBlock says), which stalls the server for seconds. This is its entity pass on its own: same falloff,
     * same sound-speed delay; vehicles are left to SBW's own explosion handler through the Forge event.
     */
    private static void damageEntities(ServerLevel level, Vec3 pos, Entity source, @Nullable Entity owner, float damage, float radius) {
        // SBW's own explosion damage type (its tags and handlers all apply), with the M51's death message
        DamageSource damageSource = new DamageSource(
                level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(ModDamageTypes.CUSTOM_EXPLOSION), source, owner) {
            @Override
            public Component getLocalizedDeathMessage(LivingEntity victim) {
                return Component.translatable("death.attack.ultimaratio.m51", victim.getDisplayName());
            }
        };
        CustomExplosion explosion = new CustomExplosion(level, source, damageSource, damage, pos.x, pos.y, pos.z, radius, Explosion.BlockInteraction.KEEP);
        double diameter = radius * 2.0;
        List<Entity> targets = level.getEntities(source, new AABB(pos, pos).inflate(diameter + 1));
        ForgeEventFactory.onExplosionDetonate(level, explosion, targets, diameter); // vehicles are taken out of the list here
        double minSeen = 0.01 * ExplosionConfig.EXPLOSION_PENETRATION_RATIO.get().doubleValue();
        for (Entity entity : targets) {
            if (entity.ignoreExplosion()) {
                continue;
            }
            double rate = Math.sqrt(entity.distanceToSqr(pos)) / diameter;
            double distance = pos.distanceTo(new Vec3(entity.getX(), entity.getEyeY(), entity.getZ()));
            if (rate > 1 || distance == 0) {
                continue;
            }
            double seen = Math.max(CustomExplosion.getSeenPercentOptimized(level, pos, entity), minSeen);
            double strength = (1 - rate) * seen;
            float hurt = (float) ((strength * strength + strength) / 2 * damage);
            Vec3 push = pos.vectorTo(entity.getBoundingBox().getCenter()).normalize();
            double force = Math.min(hurt * 0.015, 6.0); // SBW does not cap this; at 14000 damage it would throw players off the map
            Mod.queueServerWork(Math.min(100, (int) (distance / 340 * 20)), () -> {
                if (entity.isRemoved()) {
                    return;
                }
                entity.invulnerableTime = 0;
                entity.hurt(damageSource, hurt);
                if (entity instanceof LivingEntity && force > 0) {
                    entity.setDeltaMovement(entity.getDeltaMovement().add(push.scale(force)));
                    entity.hurtMarked = true;
                }
            });
        }
    }

    // --- blocks ---------------------------------------------------------------------------------------------------

    /** A flattened sphere (more down than up), dug from the top layer down, a budget of positions each tick. */
    private static void crater(ServerLevel level, BlockPos centre, int radius) {
        dig(level, centre, radius, new int[]{radius / 2, Integer.MIN_VALUE});
    }

    /** cursor = {layer, column} of where the digging stopped. */
    private static void dig(ServerLevel level, BlockPos centre, int radius, int[] cursor) {
        int budget = POSITIONS_PER_TICK;
        while (budget > 0 && cursor[0] >= -radius) {
            int dy = cursor[0];
            int reach = (int) Math.sqrt(Math.max(0, radius * radius - dy * dy));
            if (cursor[1] == Integer.MIN_VALUE) {
                cursor[1] = -reach;
            }
            digColumn(level, centre, radius, dy, cursor[1], reach);
            budget -= 2 * reach + 1;
            if (++cursor[1] > reach) {
                cursor[0]--;
                cursor[1] = Integer.MIN_VALUE;
            }
        }
        if (cursor[0] >= -radius) {
            Mod.queueServerWork(1, () -> dig(level, centre, radius, cursor));
        }
    }

    private static void digColumn(ServerLevel level, BlockPos centre, int radius, int dy, int dx, int reach) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int dz = -reach; dz <= reach; dz++) {
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance > radius) {
                continue;
            }
            at.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz);
            if (!level.hasChunkAt(at)) {
                continue; // never load or generate chunks for a crater
            }
            BlockState state = level.getBlockState(at);
            if (state.isAir() || state.getDestroySpeed(level, at) < 0) {
                continue;
            }
            double share = distance / radius;
            // solid out to half the radius, then a ragged edge that thins out
            if (share < 0.5 || level.random.nextDouble() < Math.max(0, 0.9 - (share - 0.5) * 1.8)) {
                level.setBlock(at, air, 2);
            }
        }
    }

    // --- shock, light and sound -----------------------------------------------------------------------------------

    private static void shock(ServerLevel level, double x, double y, double z) {
        Vec3 centre = new Vec3(x, y, z);
        SoundTool.playDistantSound(level, ModSounds.HUGE_EXPLOSION_CLOSE.get(), centre, 32, 1, null);
        SoundTool.playDistantSound(level, ModSounds.HUGE_EXPLOSION_FAR.get(), centre, 96, 1, null);
        SoundTool.playDistantSound(level, ModSounds.HUGE_EXPLOSION_VERY_FAR.get(), centre, 600, 1, null);
        ShakeClientMessage.sendToNearbyPlayers(level, x, y, z, 1500, 100, 80);
        for (int i = 1; i <= 4; i++) {
            float intensity = 60 - i * 12;
            Mod.queueServerWork(i * 40, () -> ShakeClientMessage.sendToNearbyPlayers(level, x, y, z, 1200, intensity, 30));
        }
        ParticleTool.sendParticle(level, ParticleTypes.FLASH, x, y + 10, z, 800, 40 * SCALE, 40 * SCALE, 40 * SCALE, 1, true);
        ParticleTool.sendParticle(level, ParticleTypes.EXPLOSION, x, y + 15, z, 300, 25 * SCALE, 25 * SCALE, 25 * SCALE, 1, true);
        ParticleTool.sendParticle(level, ModParticleTypes.FIRE_STAR.get(), x, y + 10, z, 2500, 0, 0, 0, 6, true);
    }

    // --- mushroom cloud ---------------------------------------------------------------------------------------------

    private static void cloud(ServerLevel level, float r, float g, float b, int life, float size,
                              double x, double y, double z, int count, double dx, double dy, double dz, double speed) {
        ParticleTool.sendParticle(level, new CustomCloudOption(r, g, b, life, size, 0, true, true),
                x, y, z, count, dx, dy, dz, speed, true);
    }

    /** Height of the top of the fireball and the stem, t ticks after the blast. */
    private static double rise(int t) {
        return SCALE * Math.min(t * 1.6, 170);
    }

    private static void fireball(ServerLevel level, double x, double y, double z) {
        for (int t = 0; t < 110; t++) {
            int tick = t;
            Mod.queueServerWork(t, () -> {
                float progress = tick / 110F;
                float bright = 1F - progress * 0.4F;
                double h = rise(tick);
                cloud(level, bright, bright * 0.7F, bright * 0.2F, 350, 16 * SCALE, x, y + h, z, 90,
                        (10 - progress * 4) * SCALE, 4 * SCALE, (10 - progress * 4) * SCALE, 0.025);
                cloud(level, 1F, 0.5F, 0.1F, 300, 14 * SCALE, x, y + h * 0.9, z, 60,
                        (8 - progress * 3) * SCALE, 3 * SCALE, (8 - progress * 3) * SCALE, 0.02);
                if (tick % 2 == 0) {
                    ParticleTool.sendParticle(level, ModParticleTypes.FIRE_STAR.get(), x, y + h * 0.8, z, 120, 0, 0, 0, 2.5, true);
                }
            });
        }
    }

    private static void stem(ServerLevel level, double x, double y, double z) {
        for (int t = 6; t < 170; t += 2) {
            int tick = t;
            Mod.queueServerWork(t, () -> {
                double top = rise(tick) * 0.95;
                float fire = Math.max(0F, 1F - tick / 110F);
                // one packet fills the whole column: centred halfway up, spread over half its height
                cloud(level, 0.45F + 0.5F * fire, 0.4F + 0.2F * fire, 0.35F, 500, 14 * SCALE,
                        x, y + top / 2, z, 40, 7 * SCALE, top / 2, 7 * SCALE, 0.006);
            });
        }
    }

    /** The cap is a torus round the top of the stem that swells and cools. */
    private static void cap(ServerLevel level, double x, double y, double z) {
        for (int t = 50; t < 320; t += 2) {
            int tick = t;
            Mod.queueServerWork(t, () -> {
                int age = tick - 50;
                float fire = Math.max(0F, 1F - age / 160F);
                double capY = y + SCALE * (150 + Math.min(age * 0.3, 40));
                double major = SCALE * (30 + age * 0.12);
                double minor = SCALE * 20;
                for (int i = 0; i < 16; i++) {
                    double theta = level.random.nextDouble() * Math.PI * 2;
                    double phi = level.random.nextDouble() * Math.PI * 2;
                    double ring = major + minor * Math.cos(phi);
                    cloud(level, 0.35F + 0.65F * fire, 0.3F + 0.25F * fire, 0.25F, 550, 14 * SCALE,
                            x + ring * Math.cos(theta), capY + minor * 0.9 * Math.sin(phi), z + ring * Math.sin(theta),
                            2, 3, 3, 3, 0.01);
                }
                if (age < 100) {
                    ParticleTool.sendParticle(level, ModParticleTypes.FIRE_STAR.get(), x, capY, z, 60, major * 0.5, minor * 0.5, major * 0.5, 1.5, true);
                }
            });
        }
    }

    /** The white dust wall that runs out over the ground, then a brown haze behind it. */
    private static void dust(ServerLevel level, double x, double y, double z) {
        for (int wave = 0; wave < 14; wave++) {
            int w = wave;
            Mod.queueServerWork(wave * 4, () -> {
                for (int i = 0; i < 120; i++) {
                    Vec3 v = new Vec3(1, 0, 0).yRot((float) (i * Math.PI * 2 / 120));
                    ParticleTool.sendParticle(level, new CustomCloudOption(1F, 1F, 0.95F, 250, 30, 0, false, false),
                            x, y + 15, z, 0, v.x, v.y, v.z, 60 + w * 5, true);
                    ParticleTool.sendParticle(level, new CustomCloudOption(0.8F, 0.75F, 0.7F, 300, 20, 0, false, false),
                            x, y + 2, z, 0, v.x, v.y, v.z, 50 + w * 4, true);
                }
            });
        }
        for (int t = 120; t < 400; t += 4) {
            int tick = t;
            Mod.queueServerWork(t, () -> {
                float fade = 1F - (tick - 120) / 300F;
                cloud(level, 0.5F * fade + 0.1F, 0.45F * fade + 0.1F, 0.4F * fade + 0.1F, 500, 15,
                        x, y + 30, z, 25, 40, 30, 40, 0.004);
            });
        }
    }
}
