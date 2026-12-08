package com.nokosse.ultimaratio.client.screen;

import com.atsuishio.superbwarfare.client.screens.MiniVehicleContainerScreen;
import com.nokosse.ultimaratio.inventory.KeraxMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** SBW's Mini vehicle screen plus the vehicle hold panel level with the player inventory. */
public class KeraxScreen extends HoldScreen<KeraxMenu> {
    public KeraxScreen(KeraxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    /** The player inventory starts 41 px down (23 + 1 row), the panel 3 px inside it like the A400M's. */
    @Override
    protected int panelY() {
        return 44;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int i = (this.width - this.imageWidth) / 2;
        int j = (this.height - this.imageHeight) / 2;
        graphics.blit(MiniVehicleContainerScreen.Companion.getTEXTURE(), i, j, 0, 0, this.imageWidth, this.imageHeight);
        graphics.blit(Companion.getINV(), i, j + 23 + this.menu.getRows() * 18, 0, 0, 176, 90);
        this.renderHoldPanel(graphics);
    }
}
