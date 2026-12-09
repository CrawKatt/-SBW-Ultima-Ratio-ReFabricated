package com.nokosse.ultimaratio.client;

import com.atsuishio.superbwarfare.client.ClientSyncedEntityHandler;
import com.atsuishio.superbwarfare.client.map.TacticalMapCache;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.nokosse.ultimaratio.UltimaRatio;
import com.nokosse.ultimaratio.entity.FighterRadar;
import com.nokosse.ultimaratio.entity.RadarCarrier;
import com.nokosse.ultimaratio.mixin.ContainerScreenAccessor;
import com.nokosse.ultimaratio.mixin.OptionsAccessor;
import com.nokosse.ultimaratio.network.FighterRadarToggleMessage;
import com.nokosse.ultimaratio.client.event.RenderTickCallback;
import com.nokosse.ultimaratio.network.ModClientNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Fighter radar, client side: the button under the jet's inventory, and the picture (heading up, own jet at the bottom
 * centre, SBW's tactical map under it out to the radar range) drawn on the Rafale's radar_display and on the HUD (see
 * onRenderGui).
 */
public final class FighterRadarClient {
    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> onClientTick());
        RenderTickCallback.START.register(FighterRadarClient::onRenderTick);
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> onScreenInit(screen));
        HudRenderCallback.EVENT.register(FighterRadarClient::onRenderGui);
    }

    private static final int SIZE = 800;
    /** Symbol sizes are given for a 128 px screen and scaled by this. */
    private static final float UI = SIZE / 128F;
    private static final int LINE = SIZE / 256;
    private static final int JET_X = SIZE / 2, JET_Y = SIZE - Math.round(4 * UI);
    private static final float BLOCKS_PER_PIXEL = (float) FighterRadar.RANGE / JET_Y;
    private static final int DOT = Math.round(11 * UI);
    private static final int GREEN = 0xFF46FF66;
    private static final ResourceLocation TEXTURE = new ResourceLocation(UltimaRatio.MODID, "fighter_radar");
    /** By FighterRadar kind, then the "_select" versions for the target being locked. */
    private static final String[] DOTS = {"red", "yellow", "green"};

    private static List<FighterRadar.Contact> contacts = List.of();
    /** The picture is drawn by the GPU into this, at most 30 times a second. */
    private static RenderTarget target;
    private static final ResourceLocation[] OVERLAYS = new ResourceLocation[2];
    private static ResourceLocation[] dots;
    private static long drawnAt;

    private static Button button;

    private FighterRadarClient() {
    }

    public static void setContacts(List<FighterRadar.Contact> list) {
        contacts = list;
    }

    /** The radar-fitted jet whose pilot is this client, or null. */
    private static VehicleEntity pilotedJet() {
        var player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof VehicleEntity jet && jet.getFirstPassenger() == player
                && ((RadarCarrier) jet).ultimaratio$hasRadar() ? jet : null;
    }

    private static boolean radarOn(VehicleEntity jet) {
        return ((RadarCarrier) jet).ultimaratio$radarOn();
    }

    /** Neutral tracks beyond view: SBW only hands hostile ones to its seekers (SeekToolBuilderMixin adds these). */
    public static List<Entity> neutralTargets() {
        VehicleEntity jet = pilotedJet();
        List<Entity> targets = new ArrayList<>();
        if (jet == null || !radarOn(jet)) {
            return targets;
        }
        for (var c : contacts) {
            var entry = c.kind() == FighterRadar.NEUTRAL && jet.level().getEntity(c.id()) == null
                    ? ClientSyncedEntityHandler.getSyncedEntry(jet.level(), c.id()) : null;
            if (entry != null) {
                targets.add(entry.getEntity());
            }
        }
        return targets;
    }

    public static ResourceLocation texture() {
        if (target == null) {
            target = new TextureTarget(SIZE, SIZE, false, Minecraft.ON_OSX);
            Minecraft.getInstance().getTextureManager().register(TEXTURE, new AbstractTexture() {
                @Override
                public int getId() {
                    return target.getColorTextureId();
                }

                @Override
                public void releaseId() {
                }

                @Override
                public void load(ResourceManager manager) {
                }
            });
        }
        return TEXTURE;
    }

    private static void onClientTick() {
        if (Minecraft.getInstance().isPaused()) {
            return;
        }
        VehicleEntity jet = pilotedJet();
        if (jet == null) {
            contacts = List.of();
            return;
        }
        // SBW only feeds its map cache while the tactical map screen is open; every tick keeps each batch small
        TacticalMapCache.INSTANCE.processPendingChunks(jet.getX(), jet.getZ(), 64);
        TacticalMapCache.INSTANCE.processChunkUpdates(jet.level(), jet.getX(), jet.getZ());
        if (jet.tickCount % 10 == 0) {
            TacticalMapCache.INSTANCE.uploadDirtyTextures();
        }
    }

    private static void onRenderTick(float partialTick) {
        VehicleEntity jet = pilotedJet();
        long now = System.nanoTime();
        if (jet == null || now - drawnAt < 33_000_000L) {
            return;
        }
        drawnAt = now;
        texture();

        // draw into the radar's own buffer: image coordinates, row 0 at the top of the screen picture
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0, SIZE, 0, SIZE, -1, 1), VertexSorting.ORTHOGRAPHIC_Z);
        PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        RenderSystem.applyModelViewMatrix();
        target.setClearColor(0.04F, 0.086F, 0.047F, 1F);
        target.clear(Minecraft.ON_OSX);
        target.bindWrite(true);
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        // keep the buffer opaque whatever is blended into it
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ZERO,
                GlStateManager.DestFactor.ONE);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        draw(jet, partialTick);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        modelView.popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.restoreProjectionMatrix();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }

    /** World position of the jet and its heading, to turn world points into picture points (heading up). */
    private record View(double x, double z, float sin, float cos) {
        float screenX(double wx, double wz) {
            return JET_X + (float) (-cos * (wx - x) - sin * (wz - z)) / BLOCKS_PER_PIXEL;
        }

        float screenY(double wx, double wz) {
            return JET_Y - (float) (-sin * (wx - x) + cos * (wz - z)) / BLOCKS_PER_PIXEL;
        }
    }

    private static void draw(VehicleEntity jet, float partialTick) {
        float yaw = jet.getViewYRot(partialTick) * Mth.DEG_TO_RAD;
        Vec3 at = jet.getPosition(partialTick);
        View view = new View(at.x, at.z, Mth.sin(yaw), Mth.cos(yaw));
        drawMap(view);
        textured(overlay(radarOn(jet)), 0, 0, SIZE, SIZE);

        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        if (radarOn(jet)) {
            float beam = FighterRadar.beamOffset(jet.level().getGameTime() + partialTick) * Mth.DEG_TO_RAD;
            float half = FighterRadar.BEAM * Mth.DEG_TO_RAD;
            float radius = (float) FighterRadar.RANGE / BLOCKS_PER_PIXEL;
            quad(buffer, 0x40000000 | GREEN & 0xFFFFFF, JET_X, JET_Y,
                    JET_X + radius * Mth.sin(beam - half), JET_Y - radius * Mth.cos(beam - half),
                    JET_X + radius * Mth.sin(beam + half), JET_Y - radius * Mth.cos(beam + half),
                    JET_X, JET_Y);
        }

        // dashed circle: how far the server shows the world around the jet (the picture's bottom edge cuts it)
        float viewRadius = ((OptionsAccessor) Minecraft.getInstance().options).ultimaratio$serverRenderDistance() * 16
                / BLOCKS_PER_PIXEL;
        for (int deg = 0; deg < 360; deg += 8) {
            float from = deg * Mth.DEG_TO_RAD, to = (deg + 4) * Mth.DEG_TO_RAD;
            line(buffer, JET_X + viewRadius * Mth.sin(from), JET_Y - viewRadius * Mth.cos(from),
                    JET_X + viewRadius * Mth.sin(to), JET_Y - viewRadius * Mth.cos(to), 0xB0FFFFFF);
        }

        float bombX = 0, bombY = 0;
        for (var c : contacts) {
            float x = view.screenX(c.x(), c.z()), y = view.screenY(c.x(), c.z());
            switch (c.kind()) {
                case FighterRadar.MISSILE -> diamond(buffer, x, y, 3 * UI, 0xFF40E0FF);
                case FighterRadar.BOMB -> {
                    bombX = x;
                    bombY = y;
                    diamond(buffer, x, y, 2 * UI, 0xFFFFFFFF);
                }
                case FighterRadar.IMPACT -> {
                    dashed(buffer, bombX, bombY, x, y, 0xFFFF9020);
                    cross(buffer, x, y, 0xFFFF9020);
                }
                default -> {
                }
            }
        }
        // where the selected bomb would land if released now: SBW's own computation for its bomb sight
        Vec3 release = ClientEventHandler.bombHitPos;
        if (!release.equals(Vec3.ZERO)) {
            float x = view.screenX(release.x, release.z), y = view.screenY(release.x, release.z);
            dashed(buffer, JET_X, JET_Y, x, y, GREEN);
            cross(buffer, x, y, GREEN);
            diamond(buffer, x, y, 5 * UI, GREEN);
        }
        compass(buffer, jet.getViewYRot(partialTick) + 180F);
        frame(buffer);
        // own jet: a small white arrow head
        float nose = SIZE - 8 * UI;
        quad(buffer, 0xFFFFFFFF, JET_X, nose, JET_X - 3.5F * UI, nose + 7 * UI, JET_X + 3.5F * UI, nose + 7 * UI,
                JET_X, nose);
        BufferUploader.drawWithShader(buffer.end());

        var locked = ClientEventHandler.lockingEntityVehicle != null
                ? ClientEventHandler.lockingEntityVehicle
                : ClientEventHandler.seekingEntityVehicle;
        for (var c : contacts) {
            if (c.kind() <= FighterRadar.FRIENDLY) {
                float x = view.screenX(c.x(), c.z()) - DOT / 2F, y = view.screenY(c.x(), c.z()) - DOT / 2F;
                textured(dot(c.kind() + (locked != null && locked.getId() == c.id() ? DOTS.length : 0)), x, y, DOT, DOT);
            }
        }
        position(at);
    }

    /** Own X and Z (block position; the HUD already gives the altitude) in the bottom left corner. Drawn last: text resets the blending. */
    private static void position(Vec3 at) {
        Minecraft minecraft = Minecraft.getInstance();
        String[] lines = {"X " + Mth.floor(at.x), "Z " + Mth.floor(at.z)};
        float scale = 0.8F * UI;
        int step = minecraft.font.lineHeight + 1;
        Matrix4f pose = new Matrix4f().translation(4 * UI, SIZE - 4 * UI - lines.length * step * scale, 0)
                .scale(scale, scale, 1);
        var buffers = minecraft.renderBuffers().bufferSource();
        // the text shader fogs by distance, and this picture's pixels are "far"
        FogRenderer.setupNoFog();
        for (int i = 0; i < lines.length; i++) {
            minecraft.font.drawInBatch(lines[i], 0, i * step, GREEN, true, pose, buffers, Font.DisplayMode.NORMAL, 0,
                    LightTexture.FULL_BRIGHT);
        }
        buffers.endBatch();
    }

    /** Ace Combat style outline: a thin light green border, the same all around. */
    private static void frame(BufferBuilder buffer) {
        int color = 0x80A0FFB0;
        float thin = UI;
        rect(buffer, 0, 0, SIZE, thin, color);
        rect(buffer, 0, SIZE - thin, SIZE, SIZE, color);
        rect(buffer, 0, thin, thin, SIZE - thin, color);
        rect(buffer, SIZE - thin, thin, SIZE, SIZE - thin, color);
    }

    private static void rect(BufferBuilder buffer, float x0, float y0, float x1, float y1, int color) {
        quad(buffer, color, x0, y0, x0, y1, x1, y1, x1, y0);
    }

    /** N, E, S, W as strokes in a unit box: x0, y0, x1, y1 each. */
    private static final float[][] CARDINALS = {
            {0, 1, 0, 0, 0, 0, 1, 1, 1, 1, 1, 0},
            {1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 1, 0, .5F, .7F, .5F},
            {1, 0, 0, 0, 0, 0, 0, .5F, 0, .5F, 1, .5F, 1, .5F, 1, 1, 1, 1, 0, 1},
            {0, 0, .25F, 1, .25F, 1, .5F, .4F, .5F, .4F, .75F, 1, .75F, 1, 1, 0},
    };

    /** Heading tape across the top: a tick every 10 degrees, longer every 30, doubled and lettered at the cardinals. */
    private static void compass(BufferBuilder buffer, float heading) {
        int color = 0x90000000 | GREEN & 0xFFFFFF;
        float perDegree = SIZE / 120F;
        for (int bearing = 0; bearing < 360; bearing += 10) {
            float off = Mth.wrapDegrees(bearing - heading);
            if (Math.abs(off) > 55) {
                continue;
            }
            float x = JET_X + off * perDegree;
            if (bearing % 90 == 0) {
                line(buffer, x - UI, 0, x - UI, 7 * UI, color);
                line(buffer, x + UI, 0, x + UI, 7 * UI, color);
                float[] strokes = CARDINALS[bearing / 90];
                for (int i = 0; i < strokes.length; i += 4) {
                    line(buffer, x + (strokes[i] - .5F) * 4 * UI, (9 + strokes[i + 1] * 6) * UI,
                            x + (strokes[i + 2] - .5F) * 4 * UI, (9 + strokes[i + 3] * 6) * UI, color);
                }
            } else {
                line(buffer, x, 0, x, (bearing % 30 == 0 ? 6 : 3.5F) * UI, color);
            }
        }
        // the nose's own heading
        line(buffer, JET_X, 17 * UI, JET_X - 2 * UI, 20 * UI, color);
        line(buffer, JET_X, 17 * UI, JET_X + 2 * UI, 20 * UI, color);
    }

    /** SBW's tactical map tiles (256 x 256 blocks, 1 pixel per block), turned and scaled by their four corners. */
    private static void drawMap(View view) {
        int tile = TacticalMapCache.TILE_SIZE;
        // farthest point of the picture from the jet: a top corner
        int reach = (int) (FighterRadar.RANGE * 1.2);
        for (var pos : TacticalMapCache.INSTANCE.getVisibleTiles((int) view.x(), (int) view.z(), reach)) {
            double x0 = (double) pos.getRx() * tile, z0 = (double) pos.getRz() * tile, x1 = x0 + tile, z1 = z0 + tile;
            float ax = view.screenX(x0, z0), ay = view.screenY(x0, z0), bx = view.screenX(x0, z1), by = view.screenY(x0, z1);
            float cx = view.screenX(x1, z1), cy = view.screenY(x1, z1), dx = view.screenX(x1, z0), dy = view.screenY(x1, z0);
            if (Math.max(Math.max(ax, bx), Math.max(cx, dx)) < 0 || Math.min(Math.min(ax, bx), Math.min(cx, dx)) > SIZE
                    || Math.max(Math.max(ay, by), Math.max(cy, dy)) < 0 || Math.min(Math.min(ay, by), Math.min(cy, dy)) > SIZE) {
                continue;
            }
            ResourceLocation texture = TacticalMapCache.INSTANCE.getTileTexture(pos.getRx(), pos.getRz());
            if (texture != null) {
                textured(texture, ax, ay, bx, by, cx, cy, dx, dy);
            }
        }
    }

    /**
     * The fixed shading, drawn once per state: a range ring every quarter; with the radar on, the cone too (darker outside,
     * its two edges, rings only inside it).
     */
    private static ResourceLocation overlay(boolean on) {
        int state = on ? 1 : 0;
        if (OVERLAYS[state] != null) {
            return OVERLAYS[state];
        }
        DynamicTexture overlay = new DynamicTexture(SIZE, SIZE, false);
        float width = LINE * BLOCKS_PER_PIXEL;
        for (int i = 0; i < SIZE * SIZE; i++) {
            float right = (i % SIZE - JET_X) * BLOCKS_PER_PIXEL, ahead = (JET_Y - i / SIZE) * BLOCKS_PER_PIXEL;
            float range = Mth.sqrt(right * right + ahead * ahead);
            float angle = (float) (Mth.atan2(right, ahead) * Mth.RAD_TO_DEG);
            boolean inAngle = !on || Math.abs(angle) <= FighterRadar.CONE;
            float light = !on || inAngle && range <= FighterRadar.RANGE ? 0.75F : 0.3F;
            boolean line = inAngle && range > width && range <= FighterRadar.RANGE + width
                    && range % (float) (FighterRadar.RANGE / 4) < width
                    || on && range <= FighterRadar.RANGE
                    && Math.abs(Math.abs(angle) - FighterRadar.CONE) * Mth.DEG_TO_RAD * range < width / 2;
            float alpha = line ? 1 - 0.4F * light : 1 - light;
            float green = line ? 0.6F / alpha : 0F;
            // NativeImage is ABGR
            overlay.getPixels().setPixelRGBA(i % SIZE, i / SIZE, (int) (alpha * 255) << 24
                    | (int) (green * (GREEN & 255)) << 16 | (int) (green * (GREEN >> 8 & 255)) << 8
                    | (int) (green * (GREEN >> 16 & 255)));
        }
        overlay.upload();
        OVERLAYS[state] = new ResourceLocation(UltimaRatio.MODID, "fighter_radar_overlay_" + state);
        Minecraft.getInstance().getTextureManager().register(OVERLAYS[state], overlay);
        return OVERLAYS[state];
    }

    private static ResourceLocation dot(int index) {
        if (dots == null) {
            dots = new ResourceLocation[DOTS.length * 2];
            for (int i = 0; i < dots.length; i++) {
                dots[i] = new ResourceLocation(UltimaRatio.MODID, "textures/radar/" + DOTS[i % DOTS.length]
                        + "_dot_radar" + (i < DOTS.length ? "" : "_select") + ".png");
            }
        }
        return dots[index];
    }

    private static void textured(ResourceLocation texture, float x, float y, float width, float height) {
        textured(texture, x, y, x, y + height, x + width, y + height, x + width, y);
    }

    /** One textured quad; corners in the order top left, bottom left, bottom right, top right of the texture. */
    private static void textured(ResourceLocation texture, float ax, float ay, float bx, float by,
                                 float cx, float cy, float dx, float dy) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buffer.vertex(ax, ay, 0).uv(0, 0).endVertex();
        buffer.vertex(bx, by, 0).uv(0, 1).endVertex();
        buffer.vertex(cx, cy, 0).uv(1, 1).endVertex();
        buffer.vertex(dx, dy, 0).uv(1, 0).endVertex();
        BufferUploader.drawWithShader(buffer.end());
    }

    /** One quad of an ARGB colour. */
    private static void quad(BufferBuilder buffer, int argb, float... xy) {
        for (int i = 0; i < 8; i += 2) {
            buffer.vertex(xy[i], xy[i + 1], 0).color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24).endVertex();
        }
    }

    private static void line(BufferBuilder buffer, float x0, float y0, float x1, float y1, int argb) {
        float length = Math.max(0.001F, Mth.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0)));
        float nx = (y0 - y1) / length * LINE / 2F, ny = (x1 - x0) / length * LINE / 2F;
        quad(buffer, argb, x0 + nx, y0 + ny, x0 - nx, y0 - ny, x1 - nx, y1 - ny, x1 + nx, y1 + ny);
    }

    /** Dashed, so the map stays readable under it. */
    private static void dashed(BufferBuilder buffer, float x0, float y0, float x1, float y1, int argb) {
        float length = Mth.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
        float dash = 2 * UI;
        // capped: a point far off the picture must not emit thousands of dashes
        for (float d = 0; d < Math.min(length, 2 * SIZE); d += 2 * dash) {
            float a = d / length, b = Math.min(length, d + dash) / length;
            line(buffer, x0 + (x1 - x0) * a, y0 + (y1 - y0) * a, x0 + (x1 - x0) * b, y0 + (y1 - y0) * b, argb);
        }
    }

    private static void cross(BufferBuilder buffer, float x, float y, int argb) {
        float r = 3 * UI;
        line(buffer, x - r, y - r, x + r, y + r, argb);
        line(buffer, x - r, y + r, x + r, y - r, argb);
    }

    /** Hollow diamond of radius r. */
    private static void diamond(BufferBuilder buffer, float x, float y, float r, int argb) {
        line(buffer, x - r, y, x, y - r, argb);
        line(buffer, x, y - r, x + r, y, argb);
        line(buffer, x + r, y, x, y + r, argb);
        line(buffer, x, y + r, x - r, y, argb);
    }

    /** shortcut: the third-person choice lasts until the game closes, move it to a client config if that annoys. */
    private static boolean thirdPerson = true;

    /** Where the A400M's ramp button is, under the inventory of the jet being piloted: radar switch, third-person picture. */
    private static void onScreenInit(Screen opened) {
        button = null;
        if (pilotedJet() != null && opened instanceof AbstractContainerScreen<?> screen
                && screen.getMenu() instanceof com.atsuishio.superbwarfare.inventory.menu.AbstractVehicleContainerMenu) {
            ContainerScreenAccessor frame = (ContainerScreenAccessor) screen;
            int x = frame.ultimaratio$leftPos() + frame.ultimaratio$imageWidth() / 2,
                    y = Math.min(frame.ultimaratio$topPos() + frame.ultimaratio$imageHeight() + 4, screen.height - 20);
            button = Button.builder(Component.empty(), b -> ModClientNetwork.sendToServer(new FighterRadarToggleMessage()))
                    .bounds(x - 122, y, 120, 20)
                    .build();
            Screens.getButtons(screen).add(button);
            Screens.getButtons(screen).add(Button.builder(thirdPersonLabel(), b -> {
                thirdPerson = !thirdPerson;
                b.setMessage(thirdPersonLabel());
            }).bounds(x + 2, y, 120, 20).build());
            ScreenEvents.beforeRender(screen).register((s, graphics, mouseX, mouseY, tickDelta) -> onScreenRender());
        }
    }

    private static Component thirdPersonLabel() {
        return CommonComponents.optionStatus(Component.translatable("gui.ultimaratio.radar.hud"), thirdPerson);
    }

    private static void onScreenRender() {
        VehicleEntity jet = pilotedJet();
        if (button != null && jet != null) {
            button.setMessage(Component.translatable(radarOn(jet)
                    ? "gui.ultimaratio.radar.off" : "gui.ultimaratio.radar.on"));
        }
    }

    /** Third person only, right of the aircraft HUD; in first person the picture is on the cockpit screen, if any. */
    private static void onRenderGui(GuiGraphics graphics, float partialTick) {
        VehicleEntity jet = pilotedJet();
        var options = Minecraft.getInstance().options;
        if (jet == null || !thirdPerson || options.hideGui || options.getCameraType().isFirstPerson()) {
            return;
        }
        int width = graphics.guiWidth(), height = graphics.guiHeight();
        int size = Math.round(height * 0.335F);
        RenderSystem.enableBlend();
        graphics.setColor(1F, 1F, 1F, 0.75F);
        graphics.blit(texture(), width - size - Math.round(height * 0.025F), Math.round(height * 0.325F), 0, 0,
                size, size, size, size);
        graphics.setColor(1F, 1F, 1F, 1F);
    }
}
