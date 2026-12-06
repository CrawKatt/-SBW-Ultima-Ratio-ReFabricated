package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.mojang.blaze3d.platform.InputConstants;
import com.atsuishio.superbwarfare.event.ClientMouseHandler;
import com.atsuishio.superbwarfare.init.ModItems;
import com.atsuishio.superbwarfare.init.ModKeyMappings;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import com.atsuishio.superbwarfare.tools.EntityFindUtil;
import com.nokosse.ultimaratio.UltimaRatio;
import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.nokosse.ultimaratio.entity.Mq9ReaperEntity;
import com.nokosse.ultimaratio.entity.RafaleEntity;
import com.nokosse.ultimaratio.entity.TigreEntity;
import com.nokosse.ultimaratio.entity.Vsr700Entity;
import com.nokosse.ultimaratio.network.ModClientNetwork;
import com.nokosse.ultimaratio.network.VsrMarkMessage;
import com.nokosse.ultimaratio.network.ReaperAimMessage;
import com.nokosse.ultimaratio.network.VsrReleaseMessage;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import com.atsuishio.superbwarfare.event.custom.ComputeCameraAnglesCallback;
import com.atsuishio.superbwarfare.event.custom.ComputeFovCallback;
import com.atsuishio.superbwarfare.event.custom.MouseButtonCallback;
import com.atsuishio.superbwarfare.event.custom.MouseScrollCallback;
import com.atsuishio.superbwarfare.event.custom.RenderGuiOverlayCallback;
import com.nokosse.ultimaratio.client.event.InteractionKeyCallback;
import com.nokosse.ultimaratio.client.event.RenderHudElementCallback;
import com.nokosse.ultimaratio.client.event.RenderLivingCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.Event;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.concurrent.CompletableFuture;

/**
 * Client side of the VSR700 / MQ-9 remote control: while a drone is flown from a GCS, the local player is made the
 * drone's virtual pilot (Vsr700Entity.clientPilot + EntityVehicleMixin), and SBW does the rest exactly as
 * for a seated pilot. SBW's dismount key releases the controls.
 */
public final class VsrClientEvents {
    /** SBW registers its own listeners in the default phase: these stand for Forge's higher and lower priorities. */
    private static final ResourceLocation BEFORE_SBW = new ResourceLocation(UltimaRatio.MODID, "before_sbw");
    private static final ResourceLocation AFTER_SBW = new ResourceLocation(UltimaRatio.MODID, "after_sbw");

    private static boolean dismountWasDown;
    /** Laser zoom multiplier on top of the weapon's own zoom (x6): 0.25 (x1.5 in all) to 4 (x24 in all). */
    private static final double LASER_ZOOM_MIN = 0.25;
    private static final double LASER_ZOOM_MAX = 4.0;
    /** Wheel multiplier limit of the Rafale SCALP / Tigre missile cameras: 5 times the drones' x4. */
    private static final double VEHICLE_ZOOM_MAX = 5 * LASER_ZOOM_MAX;
    private static final double LASER_ZOOM_STEP = 1.25;
    /** The Reaper's Hellfire starts at x1.25: zooming out past this would push the field of view toward 180 degrees and turn the picture over. */
    private static final double REAPER_ZOOM_MIN = 0.6;
    private static final double MAX_FOV = 110.0;
    private static final float MAX_CAMERA_PITCH = 89F;
    private static double laserZoom = 1.0;
    private static double laserZoomSmooth = 1.0;
    private static boolean haveUsedOffsets;
    private static double usedYawOffset;
    private static double usedPitchOffset;
    private static double lastMouseX;
    private static double lastMouseY;
    @Nullable
    private static Vec3 laserPoint;
    /** Laser designator: a click asks for the lock, nothing locks without it. */
    private static boolean lockWanted;
    private static boolean lockClick;
    /** The held point is a block of Distant Horizons' LOD terrain: its distance is an estimate. */
    private static boolean laserPointLod;
    /** Trace that gives the point to hold once the mouse stops (a LOD answer comes a few frames later). */
    @Nullable
    private static CompletableFuture<LaserTrace.Hit> lockTrace;
    /** Range shown while the mouse moves: the last answer, and the trace that will replace it. */
    @Nullable
    private static CompletableFuture<LaserTrace.Hit> rangeTrace;
    @Nullable
    private static LaserTrace.Hit rangeHit;
    /** Where the readout trace was started from: it is only redone when the view has moved (each one walks the LOD). */
    @Nullable
    private static Vec3 rangeFrom;
    @Nullable
    private static Vec3 rangeLook;
    private static long rangeStart;
    /** What the screen centre showed last frame (LaserTrace.seen): the lock takes it at once when it is fresh. */
    @Nullable
    private static LaserTrace.Hit seenHit;
    private static long seenTime;
    private static final long SEEN_FRESH_MS = 250;
    private static final long SLOW_TRACE_MS = 300;

    private VsrClientEvents() {
    }

    public static void register() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> gcsDrone = "");
        ClientTickEvents.START_CLIENT_TICK.register(client -> onClientTick());
        RenderLivingCallback.PRE.register(VsrClientEvents::onRenderBodyPre);
        RenderLivingCallback.POST.register(VsrClientEvents::onRenderBodyPost);
        MouseScrollCallback.EVENT.addPhaseOrdering(BEFORE_SBW, Event.DEFAULT_PHASE);
        MouseScrollCallback.EVENT.register(BEFORE_SBW, VsrClientEvents::onScroll);
        ComputeFovCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER_SBW);
        ComputeFovCallback.EVENT.register(AFTER_SBW, VsrClientEvents::onFov);
        ComputeCameraAnglesCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER_SBW);
        ComputeCameraAnglesCallback.EVENT.register(AFTER_SBW, VsrClientEvents::onCameraAngles);
        MouseButtonCallback.EVENT.addPhaseOrdering(Event.DEFAULT_PHASE, AFTER_SBW);
        MouseButtonCallback.EVENT.register(VsrClientEvents::onMouseButton);
        MouseButtonCallback.EVENT.register(AFTER_SBW, VsrClientEvents::onLockClick);
        MouseButtonCallback.EVENT.register(AFTER_SBW, VsrClientEvents::onAttackButton);
        RenderGuiOverlayCallback.EVENT.register(VsrClientEvents::onHotbarPre);
        RenderHudElementCallback.EVENT.register(element -> Vsr700Entity.clientPiloted != null);
        HudRenderCallback.EVENT.register((graphics, partialTick) -> renderHud(graphics,
                graphics.guiWidth(), graphics.guiHeight()));
        InteractionKeyCallback.EVENT.register(VsrClientEvents::onInteractionKey);
    }

    /** UUID of the drone flown from a GCS, "" if none (GcsPilotMessage). */
    private static String gcsDrone = "";

    public static void setGcsDrone(String drone) {
        gcsDrone = drone;
    }

    /** The drone flown from a GCS, if it is loaded on this side. */
    @Nullable
    private static Vsr700Entity linkedInUse(LocalPlayer player) {
        if (!player.isAlive() || gcsDrone.isEmpty()) {
            return null;
        }
        Entity entity = EntityFindUtil.findEntity(player.level(), gcsDrone);
        return entity instanceof Vsr700Entity vsr && vsr.isAlive() ? vsr : null;
    }

    private static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Vsr700Entity vsr = player != null ? linkedInUse(player) : null;
        Vsr700Entity.clientPilot = vsr != null ? player : null;
        Vsr700Entity.clientPiloted = vsr;
        if (vsr == null && !(player != null && (player.getVehicle() instanceof RafaleEntity || player.getVehicle() instanceof TigreEntity))) {
            laserZoom = laserZoomSmooth = 1.0;
        }

        if (vsr != null && mc.screen == null) {
            // The Hellfire follows the camera, whatever it shows (zoomed sensor, or the plane's own view)
            Camera camera = mc.gameRenderer.getMainCamera();
            ModClientNetwork.sendToServer(new ReaperAimMessage(camera.getPosition(), new Vec3(camera.getLookVector())));
        }

        boolean dismountDown = vsr != null && mc.screen == null && ModKeyMappings.DISMOUNT.isDown();
        if (dismountDown && !dismountWasDown) {
            ModClientNetwork.sendToServer(new VsrReleaseMessage());
        }
        dismountWasDown = dismountDown;
    }

    /** The operator's body is drawn as a plain standing player: the "pilot in a seat" look is only for the logic. */
    private static boolean onRenderBodyPre(LivingEntity entity, LivingEntityRenderer<?, ?> renderer) {
        if (entity == Vsr700Entity.clientPilot) {
            Vsr700Entity.clientRenderingPilotBody = true;
        }
        return false;
    }

    private static void onRenderBodyPost(LivingEntity entity, LivingEntityRenderer<?, ?> renderer) {
        if (entity == Vsr700Entity.clientPilot) {
            Vsr700Entity.clientRenderingPilotBody = false;
        }
    }

    /**
     * The vehicle whose zoomed nacelle camera is held on a point and zoomed with the wheel: the drone flown from a GCS
     * with its laser, or the Rafale the player sits in with the SCALP EG (same SBW nacelle camera).
     */
    @Nullable
    private static Entity cameraVehicle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !ClientEventHandler.zoomVehicle) {
            return null;
        }
        Vsr700Entity vsr = Vsr700Entity.clientPiloted;
        if (vsr != null) {
            return vsr.isLaserSelected(mc.player) ? vsr : null;
        }
        if (mc.player.getVehicle() instanceof RafaleEntity rafale) {
            GunData data = rafale.getGunData(mc.player);
            return data != null && data.get(GunProp.USE_NACELLE_CAMERA) ? rafale : null;
        }
        if (mc.player.getVehicle() instanceof TigreEntity tigre) {
            GunData data = tigre.getGunData(mc.player);
            return data != null && TIGRE_GUNNER_MISSILE.equals(data.get(GunProp.NAME)) ? tigre : null;
        }
        return null;
    }

    /** The Tigre gunner's wire-guided missile: a turret that follows the gunner's look, not a nacelle camera. */
    private static final String TIGRE_GUNNER_MISSILE = "weapon.superbwarfare.9m_120_missile";

    private static boolean turretCamera(@Nullable Entity vehicle) {
        return vehicle instanceof TigreEntity;
    }

    private static boolean laserZoomActive() {
        return cameraVehicle() != null;
    }

    /** Zoomed with the laser, the wheel zooms the view in and out instead of switching weapons. */
    private static void onScroll(MouseScrollCallback.Event event) {
        if (laserZoomActive() && !ModKeyMappings.FREE_CAMERA.isDown()) {
            // The Hellfire's x1.25 sensor (Reaper or VSR700) and the Reaper zoom wider than the VSR700's x6 laser
            Vsr700Entity drone = Vsr700Entity.clientPiloted;
            GunData data = drone != null ? drone.getGunData(Minecraft.getInstance().player) : null;
            boolean reaper = drone instanceof Mq9ReaperEntity
                    || (data != null && "weapon.ultimaratio.hellfire".equals(data.get(GunProp.NAME)));
            double max = drone == null ? VEHICLE_ZOOM_MAX : reaper ? 2 * LASER_ZOOM_MAX : LASER_ZOOM_MAX;
            laserZoom = Mth.clamp(laserZoom * Math.pow(LASER_ZOOM_STEP, event.getScrollDelta()),
                    reaper ? REAPER_ZOOM_MIN : LASER_ZOOM_MIN, max);
            event.setCanceled(true); // SBW's own handler (weapon switch) never sees it
        }
    }

    /** SBW divides the field of view by the weapon's zoom; the laser adds the wheel's multiplier on top, eased. */
    private static void onFov(ComputeFovCallback.Event event) {
        if (laserZoomActive()) {
            laserZoomSmooth = Mth.lerp(0.25, laserZoomSmooth, laserZoom);
            event.setFOV(Math.min(event.getFOV() / laserZoomSmooth, MAX_FOV));
        }
    }

    /**
     * Laser point tracking: the free camera stays on the world point it points at once the mouse stops, whatever the
     * drone does; moving the mouse moves the point. SBW's camera angle is
     * "drone angle -/+ nacelleCameraYaw/Pitch", so holding a point is rewriting those two offsets every frame. The
     * mouse is read raw (SBW's own offsets keep sliding for a moment after it stops, which would delay the hold).
     * shortcut: a point of the world only (no entity following), no gimbal limits, add them if a target should be followed.
     */
    private static void onCameraAngles(ComputeCameraAnglesCallback.Event event) {
        holdLaserPoint(event);
        if (!laserZoomActive() || turretCamera(cameraVehicle())) {
            return; // a turret has its own pitch limits
        }
        // The free camera must not go past straight up or down (the picture would turn over); the Reaper's sensor
        // only looks from the horizon down
        float pitch = event.getPitch();
        float min = Vsr700Entity.clientPiloted instanceof Mq9ReaperEntity ? 0F : -MAX_CAMERA_PITCH;
        float limited = Mth.clamp(pitch, min, MAX_CAMERA_PITCH);
        if (limited != pitch) {
            ClientMouseHandler.nacelleCameraPitch += limited - pitch;
            usedPitchOffset = ClientMouseHandler.nacelleCameraPitch;
            event.setPitch(limited);
        }
    }

    private static void holdLaserPoint(ComputeCameraAnglesCallback.Event event) {
        Minecraft mc = Minecraft.getInstance();
        if (!laserZoomActive()) {
            haveUsedOffsets = false;
            laserPoint = null;
            lockTrace = null;
            rangeTrace = null;
            rangeHit = null;
            rangeFrom = null;
            seenTime = 0;
            LaserTrace.cancel(LaserTrace.RANGE);
            LaserTrace.cancel(LaserTrace.LOCK);
            return;
        }
        // The offsets this frame's camera was built with: the ones left at the end of the previous call
        double usedYaw = usedYawOffset;
        double usedPitch = usedPitchOffset;
        boolean known = haveUsedOffsets;
        boolean mouseMoved = mc.mouseHandler.xpos() != lastMouseX || mc.mouseHandler.ypos() != lastMouseY;
        lastMouseX = mc.mouseHandler.xpos();
        lastMouseY = mc.mouseHandler.ypos();
        usedYawOffset = ClientMouseHandler.nacelleCameraYaw;
        usedPitchOffset = ClientMouseHandler.nacelleCameraPitch;
        haveUsedOffsets = true;
        boolean click = lockClick;
        lockClick = false;
        if (!known || mouseMoved) {
            laserPoint = null;
            lockTrace = null;
            lockWanted = false;
            LaserTrace.cancel(LaserTrace.LOCK);
            return;
        }
        Entity vehicle = cameraVehicle();
        if (vehicle instanceof Vsr700Entity vsr && vsr.isLaserDesignatorSelected(mc.player)) {
            if (click) {
                lockWanted = !lockWanted; // a second click releases
            }
            if (!lockWanted) {
                laserPoint = null;
                lockTrace = null;
                LaserTrace.cancel(LaserTrace.LOCK);
                return;
            }
        } else {
            lockWanted = false;
        }
        Vec3 from = event.getCamera().getPosition();
        if (laserPoint == null) {
            if (lockTrace == null && Util.getMillis() - seenTime < SEEN_FRESH_MS) {
                // What the centre showed last frame, mouse still since: the very point the operator sees, no trace
                lockTrace = CompletableFuture.completedFuture(seenHit);
            }
            if (lockTrace == null) {
                float yaw = event.getYaw() * Mth.DEG_TO_RAD;
                float pitch = event.getPitch() * Mth.DEG_TO_RAD;
                Vec3 look = new Vec3(-Mth.sin(yaw) * Mth.cos(pitch), -Mth.sin(pitch), Mth.cos(yaw) * Mth.cos(pitch));
                lockTrace = LaserTrace.trace(mc.level, from, look, vehicle, LaserTrace.LOCK);
            }
            // Held on the centre of the block hit, never on a point in the air (it would slide as the drone moves).
            // Nothing hit, or the LOD still answering: the camera stays free; a miss is not retried until the mouse moves.
            LaserTrace.Hit hit = lockTrace.getNow(null);
            if (hit == null) {
                return;
            }
            laserPoint = hit.block().getCenter();
            laserPointLod = hit.lod();
        }
        Vec3 toPoint = laserPoint.subtract(from);
        if (toPoint.lengthSqr() < 1.0) {
            return;
        }
        float wantedYaw = (float) Math.toDegrees(Math.atan2(-toPoint.x, toPoint.z));
        float wantedPitch = (float) Math.toDegrees(-Math.atan2(toPoint.y, Math.hypot(toPoint.x, toPoint.z)));
        if (turretCamera(vehicle)) {
            // The turret (and the wire-guided missile) follow the gunner's look: aim the player at the point, the
            // picture shows it at once while the barrel catches up. SBW clamps the look to the seat's limits.
            LocalPlayer player = mc.player;
            float yaw = player.getYRot() + Mth.wrapDegrees(wantedYaw - player.getYRot());
            player.setYRot(yaw);
            player.setXRot(wantedPitch);
            player.yRotO = yaw;
            player.xRotO = wantedPitch;
            event.setYaw(wantedYaw);
            event.setPitch(wantedPitch);
            return;
        }
        // The drone's own angle is what is left once the offsets used by this frame are removed
        double baseYaw = event.getYaw() + usedYaw;
        double basePitch = event.getPitch() - usedPitch;
        usedYawOffset = Mth.wrapDegrees(baseYaw - wantedYaw);
        usedPitchOffset = Mth.wrapDegrees(wantedPitch - basePitch);
        ClientMouseHandler.nacelleCameraYaw = usedYawOffset;
        ClientMouseHandler.nacelleCameraPitch = usedPitchOffset;
        event.setYaw(wantedYaw);
        event.setPitch(wantedPitch);
    }

    /**
     * Middle click with an artillery indicator (or firing parameters) in the offhand sets its target on the cursor:
     * where the camera looks (the free camera of the laser included), on the entity under it unless sneaking.
     */
    private static void onMouseButton(MouseButtonCallback.Event event) {
        Minecraft mc = Minecraft.getInstance();
        Vsr700Entity vsr = Vsr700Entity.clientPiloted;
        var mark = KeyBindingHelper.getBoundKeyOf(ModKeyMappings.MARK);
        if (event.isCanceled() || vsr == null || mc.player == null || mc.screen != null || event.getAction() != GLFW.GLFW_PRESS
                || mark.getType() != InputConstants.Type.MOUSE || event.getButton() != mark.getValue()) {
            return;
        }
        ItemStack offhand = mc.player.getOffhandItem();
        if (!(offhand.is(ModItems.ARTILLERY_INDICATOR) || offhand.is(ModItems.FIRING_PARAMETERS))) {
            return;
        }
        event.setCanceled(true);
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 from = camera.getPosition();
        Vec3 to = from.add(new Vec3(camera.getLookVector()).scale(512.0));
        Vec3 hit = vsr.level().clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, vsr)).getLocation();
        if (!mc.player.isShiftKeyDown()) {
            EntityHitResult entity = ProjectileUtil.getEntityHitResult(vsr, from, to, new AABB(from, to).inflate(1.0),
                    e -> e.isPickable() && e != mc.player && e != vsr, hit.distanceToSqr(from));
            if (entity != null) {
                hit = entity.getEntity().position();
            }
        }
        ModClientNetwork.sendToServer(new VsrMarkMessage(hit.x, hit.y, hit.z));
    }

    /**
     * Laser designator: the fire click asks for the lock. SBW cancels that click for a flown vehicle before it reaches
     * the game, so this must also see cancelled events.
     */
    private static void onLockClick(MouseButtonCallback.Event event) {
        Minecraft mc = Minecraft.getInstance();
        var fire = KeyBindingHelper.getBoundKeyOf(ModKeyMappings.FIRE);
        boolean fireButton = fire.getType() == InputConstants.Type.MOUSE && fire.getValue() == event.getButton();
        if (event.getAction() == GLFW.GLFW_PRESS && (fireButton || mc.options.keyAttack.matchesMouse(event.getButton()))
                && laserZoomActive()) {
            lockClick = true;
        }
    }

    /**
     * The operator's body cannot attack. Cancelled last: a cancelled event never reaches the handlers after it, and
     * SBW's (which fires the vehicle's weapon on this very button) must see the click first.
     */
    private static void onAttackButton(MouseButtonCallback.Event event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isCanceled() && mc.player != null && mc.screen == null
                && mc.player == Vsr700Entity.clientPilot
                && mc.options.keyAttack.matchesMouse(event.getButton())) {
            event.setCanceled(true);
        }
    }

    /**
     * The survival HUD (hearts, armor, food, air, xp, hotbar) is hidden while flying: only SBW's helicopter HUD shows.
     * The other elements go through RenderHudElementCallback (see register).
     */
    private static void onHotbarPre(RenderGuiOverlayCallback.Event event) {
        if (Vsr700Entity.clientPiloted != null && event.getOverlay() == RenderGuiOverlayCallback.Overlay.HOTBAR) {
            event.setCanceled(true);
        }
    }

    /**
     * Distance between the drone and its operator's body, and the laser sight, over SBW's helicopter HUD. Drawn by
     * our own overlay (HudRenderCallback, see register): hooking the vanilla crosshair would miss first person zoom, where SBW
     * cancels it.
     */
    public static void renderHud(GuiGraphics graphics, int width, int height) {
        Vsr700Entity vsr = Vsr700Entity.clientPiloted;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) {
            return;
        }
        if (vsr == null) {
            return; // Rafale SCALP / Tigre missile: SBW's own HUD already shows the distance
        }
        double distance = Math.sqrt(vsr.distanceToSqr(mc.player.getX(), mc.player.getY(), mc.player.getZ()));
        renderStatic(graphics, width, height, (distance - vsr.jamRange()) / (vsr.maxRange() - vsr.jamRange()));
        int color = distance >= vsr.warnRange() ? 0xFF5555 : distance >= vsr.jamRange() ? 0xFFFF55 : 0xFFFFFF;
        String text = String.format("DIST %d / %d m", Math.round(distance), Math.round(vsr.maxRange()));
        graphics.drawCenteredString(mc.font, text, width / 2, 22, color);
        if (laserZoomActive()) {
            renderLaserSight(graphics, mc, vsr, width / 2, height / 2, true);
        }
    }

    /** Signal loss: snow and scan bands over the picture, from nothing (0) to nearly opaque (1). */
    private static void renderStatic(GuiGraphics graphics, int width, int height, double strength) {
        if (strength <= 0) {
            return;
        }
        float s = (float) Math.min(strength, 1.0);
        var rnd = Minecraft.getInstance().level.random;
        graphics.fill(0, 0, width, height, ((int) (s * 90) << 24)); // darkening
        int specks = (int) (s * width * height / 60);
        for (int i = 0; i < specks; i++) {
            int x = rnd.nextInt(width);
            int y = rnd.nextInt(height);
            int g = 100 + rnd.nextInt(156);
            graphics.fill(x, y, x + 1 + rnd.nextInt(3), y + 1, ((int) (s * 200) << 24) | g << 16 | g << 8 | g);
        }
        for (int i = 0, bands = (int) (s * 6); i < bands; i++) {
            int y = rnd.nextInt(height);
            graphics.fill(0, y, width, y + 1 + rnd.nextInt(4), ((int) (s * 110) << 24) | 0xC8C8C8);
        }
    }

    /**
     * Plain cross at the centre of the screen and the distance to the block it points at (the laser's free camera,
     * zoomed): the held block once locked, else the latest trace. "~": measured on Distant Horizons' LOD terrain.
     */
    private static void renderLaserSight(GuiGraphics graphics, Minecraft mc, Entity vsr, int cx, int cy, boolean cross) {
        int color = 0xFFFFFF;
        if (cross) {
            graphics.fill(cx - 10, cy, cx - 3, cy + 1, 0xFF000000 | color);
            graphics.fill(cx + 3, cy, cx + 10, cy + 1, 0xFF000000 | color);
            graphics.fill(cx, cy - 10, cx + 1, cy - 3, 0xFF000000 | color);
            graphics.fill(cx, cy + 3, cx + 1, cy + 10, 0xFF000000 | color);
        }
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 from = camera.getPosition();
        String range;
        if (laserPoint != null) {
            color = 0x55FF55; // locked
            range = (laserPointLod ? "~" : "") + Math.round(laserPoint.distanceTo(from)) + " m";
        } else {
            Vec3 look = new Vec3(camera.getLookVector());
            long now = Util.getMillis();
            LaserTrace.Hit seen = LaserTrace.seen(vsr.level(), from, look, vsr);
            if (seen != LaserTrace.UNKNOWN) {
                // Read off this frame's picture (DH's depth past the loaded chunks): exact and instant
                seenHit = seen;
                seenTime = now;
                rangeHit = seen;
                rangeTrace = null;
                rangeFrom = null;
                range = seen == null ? "---" : (seen.lod() ? "~" : "") + Math.round(seen.location().distanceTo(from)) + " m";
                graphics.drawCenteredString(mc.font, range, cx, cy + 14, color);
                return;
            }
            // No DH picture to read: the readout walks DH's terrain data, traced again only when the view has moved
            if (rangeTrace != null && rangeTrace.isDone()) {
                rangeHit = rangeTrace.join();
                rangeTrace = null;
            }
            // Never replaces a running trace: the drone and the view always move a little, so traces replaced
            // as soon as the view moved never got to finish (dots for ever)
            if (rangeTrace == null && (rangeFrom == null || rangeFrom.distanceToSqr(from) > 4.0 || rangeLook.dot(look) < 0.99999)) {
                rangeFrom = from;
                rangeLook = look;
                rangeStart = Util.getMillis();
                rangeTrace = LaserTrace.trace(vsr.level(), from, look, vsr, LaserTrace.RANGE);
            }
            // Dots only for a trace that keeps us waiting (the first answer, a cold LOD section, a lock being taken):
            // a quick one leaves the last value up instead of flickering
            boolean computing = (lockTrace != null && !lockTrace.isDone())
                    || (rangeTrace != null && (rangeHit == null || now - rangeStart > SLOW_TRACE_MS));
            if (computing) {
                range = ".".repeat(1 + (int) (now / 300 % 3)); // ". .. ..." while Distant Horizons answers
            } else {
                range = rangeHit == null ? "---"
                        : (rangeHit.lod() ? "~" : "") + Math.round(rangeHit.location().distanceTo(from)) + " m";
            }
        }
        graphics.drawCenteredString(mc.font, range, cx, cy + 14, color);
    }

    /** While flying, clicks never reach the world around the body: whatever the hand holds (food, a bow...) is not used. */
    private static void onInteractionKey(InteractionKeyCallback.Context event) {
        if (Vsr700Entity.clientPiloted != null) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }
}
