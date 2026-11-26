package com.nokosse.ultimaratio.client.screen;

import com.atsuishio.superbwarfare.client.screens.AbstractVehicleContainerScreen;
import com.nokosse.ultimaratio.entity.Go12Entity;
import com.nokosse.ultimaratio.inventory.Go12Menu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

/** Charging-station-like panel: energy bar in the middle, ON/OFF switch on the left, battery slot on the right. */
public class Go12Screen extends AbstractVehicleContainerScreen<Go12Menu> {
    private static final int PANEL_H = 77;
    private static final int BAR_X = 80, BAR_Y = 16, BAR_W = 16, BAR_H = 54;
    private static final ResourceLocation CHARGING_STATION = ResourceLocation.fromNamespaceAndPath("superbwarfare", "textures/gui/charging_station.png");
    private Button power;

    public Go12Screen(Go12Menu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private Go12Entity radar() {
        return this.menu.getVehicle() instanceof Go12Entity r ? r : null;
    }

    @Override
    protected void init() {
        super.init();
        this.power = this.addRenderableWidget(Button.builder(Component.empty(), b -> {
            if (this.minecraft != null && this.minecraft.gameMode != null) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
            }
        }).bounds(this.leftPos + 22, this.topPos + 33, 40, 20).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        Go12Entity r = radar();
        boolean on = r != null && r.isOn();
        this.power.setMessage(Component.translatable(on ? "gui.ultimaratio.go12.on" : "gui.ultimaratio.go12.off")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos, y = this.topPos;
        // panel (vanilla-style bevel), like the VSR700's
        graphics.fill(x, y, x + 176, y + PANEL_H, 0xFFC6C6C6);
        graphics.fill(x, y, x + 176, y + 1, 0xFFFFFFFF);
        graphics.fill(x, y, x + 1, y + PANEL_H, 0xFFFFFFFF);
        graphics.fill(x, y + PANEL_H - 1, x + 176, y + PANEL_H, 0xFF555555);
        graphics.fill(x + 175, y, x + 176, y + PANEL_H, 0xFF555555);
        // SBW's charging station pieces, at the same places as in its screen: the battery slot with its lightning,
        // the empty battery, then its red fill from the bottom
        graphics.blit(CHARGING_STATION, x + Go12Menu.SLOT_X - 1, y + Go12Menu.SLOT_Y - 1, Go12Menu.SLOT_X - 1, Go12Menu.SLOT_Y - 1, 18, 18);
        graphics.blit(CHARGING_STATION, x + BAR_X - 1, y + BAR_Y - 3, BAR_X - 1, BAR_Y - 3, BAR_W + 2, BAR_H + 4);
        Go12Entity r = radar();
        if (r != null && r.getMaxEnergy() > 0) {
            int h = (int) (BAR_H * Math.min(1f, (float) r.getEnergy() / r.getMaxEnergy()));
            graphics.blit(CHARGING_STATION, x + BAR_X, y + BAR_Y + BAR_H - h, 177, 17, BAR_W, h);
        }
        graphics.blit(Companion.getINV(), x, y + PANEL_H, 0, 0, 176, 90);
    }

    @Override
    protected void renderTooltip(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        Go12Entity r = radar();
        int dx = mouseX - this.leftPos, dy = mouseY - this.topPos;
        if (r != null && dx >= BAR_X && dx < BAR_X + BAR_W && dy >= BAR_Y && dy < BAR_Y + BAR_H) {
            graphics.renderTooltip(this.font, Component.translatable("des.superbwarfare.charging_station.energy",
                    r.getEnergy(), r.getMaxEnergy()), mouseX, mouseY);
        }
    }
}
