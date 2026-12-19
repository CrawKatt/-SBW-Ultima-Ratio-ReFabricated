package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.api.event.ClientVehicleFireEvent;
import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.data.vehicle.subdata.VehicleType;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.atsuishio.superbwarfare.event.custom.ComputeCameraAnglesCallback;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.client.event.ClientVehicleFireCallback;
import com.nokosse.ultimaratio.client.event.RenderAfterParticlesCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * White gun smoke from the 30 mm cannon of every airplane (SBW's A-10 and J-16 included, UR jets too), like a GAU-8 burst.
 * The muzzle puffs live in the jet's own frame, like SBW's muzzle flare: each frame they are placed from the gun's
 * shoot position at the render tick, so they stay on the gun port at any speed and stream back over the nose.
 * Drawn with vanilla's campfire smoke sprites. Short-lived world campfire smoke hangs behind the jet.
 * Also a camera rattle while firing: barely visible in 3rd person, stronger in 1st.
 */
public final class CannonSmokeClient {
    /** SBW's 30 mm shell, the projectile of every airplane cannon (A-10 GAU-8, J-16, Rafale, F-35, Eurofighter). */
    private static final String CANNON_SHELL = "superbwarfare:small_cannon_shell";
    private static final int MAX_PUFFS = 400;
    /** Ticks the smoke left behind the jet lasts (10 = 0.5 s). */
    private static final int TRAIL_LIFE = 10;

    /** A smoke puff in the gun's frame (shoot-position transform, +Z = forward). */
    private static final class Puff {
        VehicleEntity vehicle;
        GunData gun;
        Vec3 muzzle; // local fire position, kept per round for multi-barrel guns
        int age;
        int life;
        float kick;   // blocks thrown forward by the blast, reached in a few ticks
        float drift;  // blocks per tick the airflow pushes it back along the fuselage
        float side, up; // spread directions
        float size0, size1;
        float roll, spin;
        float shade;
        float fadeIn; // ticks
        TextureAtlasSprite sprite;
    }

    private static final List<Puff> PUFFS = new ArrayList<>();

    private CannonSmokeClient() {
    }

    public static void register() {
        ClientVehicleFireCallback.EVENT.register(CannonSmokeClient::onVehicleFire);
        ClientTickEvents.END_CLIENT_TICK.register(client -> onClientTick());
        RenderAfterParticlesCallback.EVENT.register(CannonSmokeClient::onRenderLevel);
        ResourceLocation afterSbw = new ResourceLocation(UltimaRatio.MODID, "after_sbw");
        ComputeCameraAnglesCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, afterSbw);
        ComputeCameraAnglesCallback.EVENT.register(afterSbw, CannonSmokeClient::onCameraAngles);
    }

    private static void onVehicleFire(ClientVehicleFireEvent event) {
        VehicleEntity vehicle = event.getVehicle();
        if (!vehicle.level().isClientSide || vehicle.computed().getType() != VehicleType.AIRPLANE) {
            return;
        }
        String name = event.getWeaponName();
        GunData gun = name != null && !name.isEmpty() ? vehicle.getGunData(name) : vehicle.getGunData(event.getIndex());
        if (gun == null || !CANNON_SHELL.equals(gun.get(GunProp.PROJECTILE).getItemId())) {
            return;
        }
        RandomSource rnd = vehicle.level().random;
        Vec3 local = gun.firePosition();

        // Gun-port smoke, glued to the muzzle: a white flash puff that pops and is gone in 3 to 4 ticks,
        // a tight puff blown forward, and a wider grey one that rolls back over the nose.
        if (PUFFS.size() < MAX_PUFFS) {
            PUFFS.add(puff(vehicle, gun, local, rnd, true, 0.25F + rnd.nextFloat() * 0.2F, 0F, 0.35F, 0.6F, 3 + rnd.nextInt(2)));
            PUFFS.add(puff(vehicle, gun, local, rnd, true, 0.1F, 0F, 0.25F, 0.45F, 3 + rnd.nextInt(2)));
            PUFFS.add(puff(vehicle, gun, local, rnd, false, 0.6F + rnd.nextFloat() * 0.5F, 0.05F, 0.15F, 0.55F, TRAIL_LIFE - 2 + rnd.nextInt(3)));
            PUFFS.add(puff(vehicle, gun, local, rnd, false, 0.2F + rnd.nextFloat() * 0.3F, 0.1F + rnd.nextFloat() * 0.05F, 0.3F, 1.1F, TRAIL_LIFE - 2 + rnd.nextInt(3)));
        }

        // Dense white smoke in the world, as before: puffs leave the muzzle at the jet's speed and air drag slows them,
        // so they stream back from the gun and leave a white trail.
        Vec3 muzzle = vehicle.getShootPos(event.getShooter(), 1F);
        Vec3 dir = vehicle.getShootVec(event.getShooter(), 1F);
        if (dir.lengthSqr() > 1e-4) {
            dir = dir.normalize();
            Vec3 jet = vehicle.getDeltaMovement();
            for (int i = 0; i < 3; i++) {
                double v = 0.2 + rnd.nextDouble() * 0.3;
                worldPuff(ParticleTypes.POOF, muzzle.add(dir.scale(0.3)),
                        jet.add(dir.scale(v)).add(rnd.nextGaussian() * 0.04, rnd.nextGaussian() * 0.04, rnd.nextGaussian() * 0.04));
            }
            worldPuff(ParticleTypes.CLOUD, muzzle.add(dir.scale(0.5)), jet.add(dir.scale(0.05)).add(0, 0.01, 0));
        }

        // Cloud every third round, left still in the air behind the jet, gone in 0.5 s.
        if (rnd.nextInt(3) == 0) {
            Vec3 pos = vehicle.getShootPos(event.getShooter(), 1F);
            Particle smoke = Minecraft.getInstance().particleEngine.createParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    pos.x, pos.y, pos.z, rnd.nextGaussian() * 0.01, 0.01, rnd.nextGaussian() * 0.01);
            if (smoke != null) {
                smoke.setLifetime(TRAIL_LIFE);
            }
        }

        var player = Minecraft.getInstance().player;
        if (player != null && player.getVehicle() == vehicle) {
            shake = 1F;
        }
    }

    /** Velocity set after creation: some vanilla particles rescale the one passed to their constructor. */
    private static void worldPuff(SimpleParticleType type, Vec3 pos, Vec3 vel) {
        Particle p = Minecraft.getInstance().particleEngine.createParticle(type, pos.x, pos.y, pos.z, vel.x, vel.y, vel.z);
        if (p != null) {
            p.setParticleSpeed(vel.x, vel.y, vel.z);
            p.setLifetime(TRAIL_LIFE - 3 + RandomSource.create().nextInt(4)); // gone within ~0.5 s
        }
    }

    /** white: muzzle flash smoke (pure white vanilla "generic" sprite, no fade-in); else grey campfire smoke. */
    private static Puff puff(VehicleEntity vehicle, GunData gun, Vec3 muzzle, RandomSource rnd, boolean white,
                             float kick, float drift, float size0, float size1, int life) {
        Puff p = new Puff();
        p.vehicle = vehicle;
        p.gun = gun;
        p.muzzle = muzzle;
        p.life = life;
        p.kick = kick;
        p.drift = drift;
        p.side = (float) rnd.nextGaussian() * 0.25F;
        p.up = (float) rnd.nextGaussian() * 0.2F + 0.1F;
        p.size0 = size0 * (0.8F + rnd.nextFloat() * 0.4F);
        p.size1 = size1 * (0.8F + rnd.nextFloat() * 0.4F);
        p.roll = rnd.nextFloat() * Mth.TWO_PI;
        p.spin = (rnd.nextFloat() - 0.5F) * 0.15F;
        p.shade = white ? 1F : 0.88F + rnd.nextFloat() * 0.12F;
        p.fadeIn = white ? 0.01F : 1.5F;
        TextureAtlas atlas = (TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
        p.sprite = atlas.getSprite(new ResourceLocation("minecraft",
                white ? "generic_" + rnd.nextInt(3) : "big_smoke_" + rnd.nextInt(12)));
        return p;
    }

    /** World position of a puff at the render tick, from the gun's current transform. */
    private static Vec3 position(Puff p, float partialTick) {
        float t = p.age + partialTick;
        double along = p.kick * (1 - Math.exp(-t / 2.5)) - p.drift * t;
        double spread = Math.pow(t, 0.6) * 0.35;
        Matrix4d transform = p.vehicle.getTransformFromString(p.gun.get(GunProp.SHOOT_POS).getTransform(), partialTick);
        Vector4d w = p.vehicle.transformPosition(transform,
                p.muzzle.x + p.side * spread, p.muzzle.y + p.up * spread, p.muzzle.z + along);
        return new Vec3(w.x, w.y, w.z);
    }

    private static void onClientTick() {
        shake = Math.max(0F, shake - 0.25F);
        var level = Minecraft.getInstance().level;
        PUFFS.removeIf(p -> ++p.age >= p.life || p.vehicle.isRemoved() || p.vehicle.level() != level);
    }

    private static void onRenderLevel(PoseStack pose, Camera camera, float partial) {
        if (PUFFS.isEmpty()) {
            return;
        }
        var mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 cam = camera.getPosition();
        Quaternionf camRot = camera.rotation();

        // Back to front, so the translucent puffs blend over each other.
        List<Vec3> positions = new ArrayList<>(PUFFS.size());
        List<Integer> order = new ArrayList<>(PUFFS.size());
        for (int i = 0; i < PUFFS.size(); i++) {
            positions.add(position(PUFFS.get(i), partial));
            order.add(i);
        }
        order.sort(Comparator.comparingDouble(i -> -positions.get(i).distanceToSqr(cam)));

        RenderType type = RenderType.entityTranslucent(TextureAtlas.LOCATION_PARTICLES);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buffers.getBuffer(type);
        Matrix4f m = pose.last().pose();
        for (int i : order) {
            Puff p = PUFFS.get(i);
            Vec3 pos = positions.get(i);
            float k = Mth.clamp((p.age + partial) / p.life, 0F, 1F);
            float size = Mth.lerp((float) Math.sqrt(k), p.size0, p.size1);
            float alpha = 0.75F * (float) Math.pow(1F - k, 1.3F) * Math.min(1F, (p.age + partial) / p.fadeIn);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(pos));
            Quaternionf rot = new Quaternionf(camRot).rotateZ(p.roll + p.spin * (p.age + partial));
            float x = (float) (pos.x - cam.x), y = (float) (pos.y - cam.y), z = (float) (pos.z - cam.z);
            TextureAtlasSprite s = p.sprite;
            vertex(vc, m, rot, x, y, z, -size, -size, s.getU1(), s.getV1(), p.shade, alpha, light);
            vertex(vc, m, rot, x, y, z, -size, size, s.getU1(), s.getV0(), p.shade, alpha, light);
            vertex(vc, m, rot, x, y, z, size, size, s.getU0(), s.getV0(), p.shade, alpha, light);
            vertex(vc, m, rot, x, y, z, size, -size, s.getU0(), s.getV1(), p.shade, alpha, light);
        }
        buffers.endBatch(type);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Quaternionf rot, float x, float y, float z,
                               float cx, float cy, float u, float v, float shade, float alpha, int light) {
        Vector3f c = new Vector3f(cx, cy, 0).rotate(rot);
        vc.vertex(m, x + c.x, y + c.y, z + c.z).color(shade, shade, shade, alpha).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(0F, 1F, 0F).endVertex();
    }

    /** 0..1, set on each round fired by the jet this client sits in, gone ~4 ticks after the last one. */
    private static float shake;
    /** Degrees of roll / pitch at full shake: barely visible from outside, a light rattle in the cockpit. */
    private static final float SHAKE_3P = 0.04F;
    private static final float SHAKE_1P = 0.22F;

    /** LOWEST: SBW's own handler reads the angles first, so the tremble never ends up in its aiming state. */
    private static void onCameraAngles(ComputeCameraAnglesCallback.Event event) {
        var mc = Minecraft.getInstance();
        if (shake <= 0F || mc.level == null) {
            return;
        }
        float amp = shake * (mc.options.getCameraType().isFirstPerson() ? SHAKE_1P : SHAKE_3P);
        double t = (mc.level.getGameTime() + event.getPartialTick()) / 20.0;
        event.setPitch(event.getPitch() + amp * (float) (Math.sin(t * 2 * Math.PI * 23) + Math.sin(t * 2 * Math.PI * 14.7)) * 0.5F);
        event.setYaw(event.getYaw() + amp * 0.6F * (float) Math.sin(t * 2 * Math.PI * 19.3));
        event.setRoll(event.getRoll() + amp * (float) (Math.sin(t * 2 * Math.PI * 17.1) + Math.sin(t * 2 * Math.PI * 27.9)) * 0.5F);
    }
}
