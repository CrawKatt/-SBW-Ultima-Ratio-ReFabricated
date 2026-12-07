package com.nokosse.ultimaratio.client.screen;

import com.atsuishio.superbwarfare.client.screens.AbstractVehicleContainerScreen;
import com.atsuishio.superbwarfare.init.ModItems;
import com.nokosse.ultimaratio.entity.A400mEntity;
import com.nokosse.ultimaratio.entity.VehicleHold;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.FormattedCharSequence;
import com.nokosse.ultimaratio.inventory.A400mMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.items.SlotItemHandler;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.nokosse.ultimaratio.network.HoldLoadMessage;
import com.nokosse.ultimaratio.network.ModNetwork;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.atsuishio.superbwarfare.tools.RenderDistanceHelper;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;
import net.minecraft.util.Mth;

/**
 * SBW's Huge vehicle screen, plus the airdrop panel left of the player inventory (3 x 3 cargo grid, parachute cell,
 * DROP) and the cargo ramp button under the player inventory.
 */
public class A400mScreen extends HoldScreen<A400mMenu> {
    private static final ResourceLocation HUGE = new ResourceLocation("superbwarfare", "textures/gui/vehicle/inventory/huge.png");
    private static final ItemStack GHOST_CARGO = new ItemStack(Items.CHEST);
    /** Airdrop panel, relative to leftPos (the player inventory's left edge) and topPos; see A400mMenu. */
    private static final int PANEL_X = -69, PANEL_Y = 134;

    private Button drop;
    private Button ramp;

    public A400mScreen(A400mMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected int panelY() {
        return PANEL_Y;
    }

    @Override
    protected void layout() {
        // same frame as SBW's HugeVehicleContainerScreen
        this.imageWidth = 320;
        this.imageHeight = 222;
        this.leftPos = (this.width - this.imageWidth) / 2 + 72;
        this.titleLabelX = -64;

        this.drop = this.addRenderableWidget(Button.builder(Component.translatable("gui.ultimaratio.airdrop.drop"),
                b -> this.press(A400mMenu.BUTTON_DROP)).bounds(this.leftPos + A400mMenu.GRID_X - 1, this.topPos + A400mMenu.DROP_Y, 54, 18).build()); // grid width
        this.ramp = this.addRenderableWidget(Button.builder(Component.empty(),
                b -> this.press(A400mMenu.BUTTON_RAMP)).bounds(this.leftPos + 28, this.topPos + 224, 120, 20).build());
    }

    @Override
    protected void refreshExtra() {
        A400mEntity a400m = this.menu.a400m();
        if (a400m == null || this.drop == null) {
            return;
        }
        String blocker = a400m.airdropBlocker();
        this.drop.active = blocker == null;
        this.drop.setTooltip(Tooltip.create(Component.translatable(blocker == null ? "gui.ultimaratio.airdrop.ready_hint" : blocker + "_hint")));
        boolean open = a400m.isRampOpen();
        // the ramp key and this button are both ignored while the clip plays: never cut short or reversed
        this.ramp.active = !a400m.isRampMoving();
        this.ramp.setMessage(Component.translatable(a400m.isRampMoving()
                ? (open ? "gui.ultimaratio.ramp.opening" : "gui.ultimaratio.ramp.closing")
                : (open ? "gui.ultimaratio.ramp.close" : "gui.ultimaratio.ramp.open")));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int i = (this.width - this.imageWidth) / 2;
        int j = (this.height - this.imageHeight) / 2;
        graphics.blit(HUGE, i, j, 0f, 0f, this.imageWidth, this.imageHeight, 328, 328);
        graphics.blit(Companion.getINV(), i + 72, j + 23 + this.menu.getRows() * 18, 0, 0, 176, 90);
        this.panel(graphics, this.leftPos + PANEL_X, this.topPos + PANEL_Y, 67, 85);
        this.renderHoldPanel(graphics);

        A400mEntity a400m = this.menu.a400m();
        boolean gridEmpty = true;
        for (int c = 0; c < A400mEntity.CARGO_SLOTS; c++) {
            this.frame(graphics, A400mMenu.GRID_X + c % 3 * 18, A400mMenu.GRID_Y + c / 3 * 18);
            gridEmpty &= a400m == null || a400m.airdrop.getStackInSlot(c).isEmpty();
        }
        if (gridEmpty) {
            this.ghost(graphics, A400mMenu.GRID_X + 18, A400mMenu.GRID_Y + 18, GHOST_CARGO);
        }
    }

    /** A slot frame around the slot at (slotX, slotY), menu coordinates. */
    private void frame(GuiGraphics g, int slotX, int slotY) {
        int x = this.leftPos + slotX - 1, y = this.topPos + slotY - 1;
        g.fill(x, y, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x, y, x + 17, y + 17, 0xFF373737);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    /** Faded picture of what goes in an empty cell. */
    private void ghost(GuiGraphics g, int slotX, int slotY, ItemStack stack) {
        int x = this.leftPos + slotX, y = this.topPos + slotY;
        g.renderFakeItem(stack, x, y);
        g.fill(x, y, x + 16, y + 16, 300, 0xA08B8B8B);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        // hints over the empty airdrop cells
        A400mEntity a400m = this.menu.a400m();
        if (a400m != null && this.hoveredSlot instanceof SlotItemHandler slot && slot.getItemHandler() == a400m.airdrop && !slot.hasItem()) {
            graphics.renderTooltip(this.font, Component.translatable("gui.ultimaratio.airdrop.cargo_hint"), mouseX, mouseY);
        }
    }
}
