package com.nokosse.ultimaratio.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.atsuishio.superbwarfare.client.screens.TacticalMapScreen;
import com.nokosse.ultimaratio.network.GcsListMessage;
import com.nokosse.ultimaratio.network.GcsRefreshMessage;
import com.nokosse.ultimaratio.network.GcsSelectMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;

/** The GCS's drone list: one button per drone of the player's side, nearest first; the mouse wheel scrolls a long list. */
public class GcsScreen extends Screen {
    private static final int MAX_ROWS = 10;
    private final BlockPos pos;
    private List<GcsListMessage.Entry> drones;
    private int refreshTicks;
    /** Index of the first drone shown. */
    private int scroll;

    private GcsScreen(BlockPos pos, List<GcsListMessage.Entry> drones) {
        super(Component.translatable("gui.ultimaratio.gcs.title"));
        this.pos = pos;
        this.drones = drones;
    }

    /** A list from the server: refreshes the screen already open on this desk, else opens one. */
    public static void open(BlockPos pos, List<GcsListMessage.Entry> drones) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof GcsScreen open && open.pos.equals(pos)) {
            open.drones = drones;
            open.rebuildWidgets();
        } else {
            mc.setScreen(new GcsScreen(pos, drones));
        }
    }

    @Override
    public void tick() {
        if (++refreshTicks % 20 == 0) {
            ClientPlayNetworking.send(new GcsRefreshMessage(pos));
        }
    }

    private int rows() {
        return Math.min(drones.size(), MAX_ROWS);
    }

    private int top() {
        return height / 2 - rows() * 12;
    }

    @Override
    protected void init() {
        scroll = Mth.clamp(scroll, 0, Math.max(0, drones.size() - MAX_ROWS));
        int top = top();
        for (int i = 0; i < rows(); i++) {
            GcsListMessage.Entry drone = drones.get(scroll + i);
            addRenderableWidget(Button.builder(Component.literal(drone.name() + "  -  " + drone.distance() + " m"), b -> {
                ClientPlayNetworking.send(new GcsSelectMessage(pos, drone.drone()));
                onClose();
            }).bounds(width / 2 - 100, top + i * 24, 200, 20).build());
        }
        // the GCS has its own map: no tactical terminal needed
        addRenderableWidget(Button.builder(Component.translatable("gui.ultimaratio.gcs.map"),
                b -> Minecraft.getInstance().setScreen(new TacticalMapScreen()))
                .bounds(width / 2 - 100, top + rows() * 24 + 8, 200, 20).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int before = scroll;
        scroll = Mth.clamp(scroll - (int) Math.signum(scrollY), 0, Math.max(0, drones.size() - MAX_ROWS));
        if (scroll != before) {
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick); // 1.21: draws the background, then the buttons
        int top = top();
        graphics.drawCenteredString(font, title, width / 2, top - 20, 0xFFFFFF);
        if (drones.size() > MAX_ROWS) {
            // which part of the list is shown, under the title: the wheel scrolls it
            graphics.drawCenteredString(font, (scroll + 1) + "-" + (scroll + MAX_ROWS) + " / " + drones.size(),
                    width / 2, top - 10, 0xAAAAAA);
        }
        if (drones.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable("gui.ultimaratio.gcs.none"), width / 2, height / 2, 0xAAAAAA);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
