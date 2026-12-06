package com.nokosse.ultimaratio.client.screen;

import com.atsuishio.superbwarfare.client.screens.AbstractVehicleContainerScreen;
import com.atsuishio.superbwarfare.init.ModItems;
import com.nokosse.ultimaratio.entity.A400mEntity;
import com.nokosse.ultimaratio.entity.A400mHold;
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
import com.nokosse.ultimaratio.network.A400mLoadMessage;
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
public class A400mScreen extends AbstractVehicleContainerScreen<A400mMenu> {
    private static final ResourceLocation HUGE = new ResourceLocation("superbwarfare", "textures/gui/vehicle/inventory/huge.png");
    private static final ItemStack GHOST_CARGO = new ItemStack(Items.CHEST);
    /** Airdrop panel, relative to leftPos (the player inventory's left edge) and topPos; see A400mMenu. */
    private static final int PANEL_X = -69, PANEL_Y = 134, PANEL_W = 67, PANEL_H = 85;

    private Button drop;
    private Button ramp;
    /** Vehicle hold panel, right of the player inventory (mirror of the airdrop panel). */
    private static final int HOLD_X = 178, ROW_Y = 149, ROW_H = 22, ROWS = 3;
    /** Hold panel insides: 3 px in from the bevel; row buttons, then the scrollbar track at the right. */
    private static final int IN_X = HOLD_X + 6, BTN_W = 47, BAR_X = HOLD_X + PANEL_W - 11, BAR_W = 5,
            BAR_Y = ROW_Y, BAR_H = 2 * ROW_H + 20;
    private boolean dragging;
    private final Button[] unload = new Button[ROWS];
    /** First row shown: the list (vehicles in the hold, then vehicles near the ramp) scrolls with the mouse wheel. */
    private int scroll;
    /** Vehicles near the ramp, listed after the hold's with a LOAD button; refreshed every tick. */
    private List<VehicleEntity> near = List.of();
    /** Hover preview window (model area); its copies of the real vehicles (never added to the level), by entity id. */
    private static final int PREVIEW_W = 110, PREVIEW_H = 80;
    private final Map<Integer, Entity> previews = new HashMap<>();

    public A400mScreen(A400mMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void init() {
        super.init();
        // same frame as SBW's HugeVehicleContainerScreen
        this.imageWidth = 320;
        this.imageHeight = 222;
        this.leftPos = (this.width - this.imageWidth) / 2 + 72;
        this.titleLabelX = -64;

        this.drop = this.addRenderableWidget(Button.builder(Component.translatable("gui.ultimaratio.airdrop.drop"),
                b -> this.press(A400mMenu.BUTTON_DROP)).bounds(this.leftPos + A400mMenu.GRID_X - 1, this.topPos + A400mMenu.DROP_Y, 54, 18).build()); // grid width
        this.ramp = this.addRenderableWidget(Button.builder(Component.empty(),
                b -> this.press(A400mMenu.BUTTON_RAMP)).bounds(this.leftPos + 28, this.topPos + 224, 120, 20).build());
        for (int r = 0; r < this.unload.length; r++) {
            int row = r;
            this.unload[r] = this.addRenderableWidget(Button.builder(Component.translatable("gui.ultimaratio.hold.unload"),
                    b -> this.pressRow(this.scroll + row)).bounds(this.leftPos + IN_X, this.topPos + ROW_Y + 7 + r * ROW_H, BTN_W, 13).build());
        }
        this.refreshButtons();
    }

    private ListTag holdList() {
        A400mEntity a400m = this.menu.a400m();
        return a400m == null ? new ListTag() : a400m.getHoldSummary().getList("List", Tag.TAG_COMPOUND);
    }

    /** Row button: unload / drop a hold vehicle, or LOAD a nearby one. */
    private void pressRow(int index) {
        int loaded = this.holdList().size();
        if (index < loaded) {
            this.press(A400mMenu.BUTTON_UNLOAD + index);
        } else if (index - loaded < this.near.size()) {
            ModNetwork.CHANNEL.sendToServer(new A400mLoadMessage(this.near.get(index - loaded).getId()));
        }
    }

    private void press(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.refreshButtons();
    }

    private void refreshButtons() {
        A400mEntity a400m = this.menu.a400m();
        if (a400m == null || this.drop == null) {
            return;
        }
        String blocker = a400m.airdropBlocker();
        this.drop.active = blocker == null;
        this.drop.setTooltip(Tooltip.create(Component.translatable(blocker == null ? "gui.ultimaratio.airdrop.ready_hint" : blocker + "_hint")));
        int loaded = this.holdList().size();
        this.near = a400m.hold.nearby();
        this.scroll = Math.max(0, Math.min(this.scroll, loaded + this.near.size() - ROWS));
        boolean canWork = a400m.hold.canWork(), canDrop = a400m.hold.canParadrop();
        // on the ground the row button drives the vehicle out, in flight it para-drops it
        boolean flying = !a400m.onGround();
        for (int r = 0; r < this.unload.length; r++) {
            int index = this.scroll + r;
            this.unload[r].visible = index < loaded + this.near.size();
            if (index >= loaded && index < loaded + this.near.size()) {
                // nearby vehicle: LOAD, grey with the reason when it does not fit or the plane is not ready
                Component no = a400m.hold.refusal(this.near.get(index - loaded));
                this.unload[r].active = no == null && canWork;
                this.unload[r].setMessage(Component.translatable("gui.ultimaratio.hold.load"));
                this.unload[r].setTooltip(Tooltip.create(no != null ? no
                        : Component.translatable(canWork ? "gui.ultimaratio.hold.load_hint" : "gui.ultimaratio.hold.need_ground")));
                continue;
            }
            this.unload[r].active = canWork || canDrop;
            this.unload[r].setMessage(Component.translatable(flying ? "gui.ultimaratio.hold.drop" : "gui.ultimaratio.hold.unload"));
            this.unload[r].setTooltip(Tooltip.create(Component.translatable(canWork ? "gui.ultimaratio.hold.unload_hint"
                    : canDrop ? "gui.ultimaratio.hold.drop_hint" : flying ? "gui.ultimaratio.hold.need_drop" : "gui.ultimaratio.hold.need_ground")));
        }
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
        this.panel(graphics, this.leftPos + PANEL_X, this.topPos + PANEL_Y, PANEL_W, PANEL_H);
        this.panel(graphics, this.leftPos + HOLD_X, this.topPos + PANEL_Y, PANEL_W, PANEL_H);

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

    /** Vanilla container panel: black outline with cut corners, 2 px white / dark bevel, grey inside. */
    private void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 1, y, x + w - 1, y + h, 0xFF000000);
        g.fill(x, y + 1, x + w, y + h - 1, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 1, y + 1, x + w - 3, y + h - 3, 0xFFFFFFFF);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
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
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        ListTag list = this.holdList();
        double length = 0;
        for (int r = 0; r < list.size(); r++) {
            length += list.getCompound(r).getDouble("Length");
        }
        this.small(graphics, Component.translatable("gui.ultimaratio.hold.length", String.format("%.1f", length), String.format("%.0f", A400mHold.MAX_LENGTH)), IN_X, PANEL_Y + 6, 0x404040);
        int rows = list.size() + this.near.size();
        if (rows > 0) {
            this.scrollbar(graphics, rows);
        }
        if (rows == 0) {
            // how to load, in the empty hold
            int y = ROW_Y;
            for (FormattedCharSequence line : this.font.split(Component.translatable("gui.ultimaratio.hold.empty_hint"), (int) ((PANEL_W - 12) / 0.75F))) {
                this.small(graphics, line, IN_X, y, 0x606060);
                y += 7;
            }
        }
        for (int r = 0; r < ROWS && this.scroll + r < rows; r++) {
            int index = this.scroll + r;
            // in the hold: dark name; near the ramp: blue name
            Component name = index < list.size() ? Component.translatable(list.getCompound(index).getString("Name"))
                    : this.near.get(index - list.size()).getDisplayName();
            FormattedCharSequence cut = this.font.split(name, (int) (BTN_W / 0.75F)).get(0);
            this.small(graphics, cut, IN_X, ROW_Y + r * ROW_H, index < list.size() ? 0x202020 : 0x1F4E8C);
        }
    }

    /** Text at 3/4 size, at panel coordinates. */
    private void small(GuiGraphics g, Component text, int x, int y, int color) {
        this.small(g, text.getVisualOrderText(), x, y, color);
    }

    private void small(GuiGraphics g, FormattedCharSequence text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75F, 0.75F, 1F);
        g.drawString(this.font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    /** Slot-style track with a raised thumb sized to the share of rows shown (menu coordinates). */
    private void scrollbar(GuiGraphics g, int rows) {
        g.fill(BAR_X, BAR_Y, BAR_X + BAR_W, BAR_Y + BAR_H, 0xFFFFFFFF);
        g.fill(BAR_X, BAR_Y, BAR_X + BAR_W - 1, BAR_Y + BAR_H - 1, 0xFF373737);
        g.fill(BAR_X + 1, BAR_Y + 1, BAR_X + BAR_W - 1, BAR_Y + BAR_H - 1, 0xFF8B8B8B);
        int inner = BAR_H - 2;
        int h = Math.max(6, inner * Math.min(ROWS, rows) / rows);
        int y = BAR_Y + 1 + (rows > ROWS ? (inner - h) * this.scroll / (rows - ROWS) : 0);
        int x = BAR_X + 1, w = BAR_W - 2;
        g.fill(x, y, x + w, y + h, 0xFF555555);
        g.fill(x, y, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFC6C6C6);
    }

    /** Click or drag on the track: the thumb follows the mouse. */
    private boolean dragTo(double mouseY) {
        int rows = this.holdList().size() + this.near.size();
        if (rows <= ROWS) {
            return true;
        }
        double t = (mouseY - (this.topPos + BAR_Y)) / BAR_H;
        this.scroll = (int) Math.round(Mth.clamp(t, 0, 1) * (rows - ROWS));
        this.refreshButtons();
        return true;
    }

    private boolean onBar(double mouseX, double mouseY) {
        int x = this.leftPos + BAR_X - 1, y = this.topPos + BAR_Y;
        return mouseX >= x && mouseX < x + BAR_W + 2 && mouseY >= y && mouseY < y + BAR_H;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.onBar(mouseX, mouseY)) {
            this.dragging = true;
            return this.dragTo(mouseY);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return this.dragging ? this.dragTo(mouseY) : super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int x = this.leftPos + HOLD_X, y = this.topPos + PANEL_Y;
        if (mouseX >= x && mouseX < x + PANEL_W && mouseY >= y && mouseY < y + PANEL_H) {
            this.scroll -= (int) Math.signum(delta);
            this.refreshButtons();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    /** The vehicle whose name is under the mouse (in the hold or near the ramp, the real entity), or null. */
    private @Nullable Entity hoveredRow(int mouseX, int mouseY) {
        A400mEntity a400m = this.menu.a400m();
        int x = mouseX - this.leftPos - IN_X, y = mouseY - this.topPos - ROW_Y;
        if (a400m == null || x < 0 || x >= BTN_W || y < -1) {
            return null;
        }
        int r = y / ROW_H, index = this.scroll + r;
        if (r >= ROWS || y - r * ROW_H > 7) {
            return null; // below the name: the row's button
        }
        // the client mounts the carried vehicles in the server's order: the hold rows match them
        int loaded = this.holdList().size();
        if (index < loaded) {
            return index < a400m.carried().size() ? a400m.carried().get(index) : null;
        }
        return index - loaded < this.near.size() ? this.near.get(index - loaded) : null;
    }

    /**
     * Window by the cursor while it is over a vehicle's name: its full name, the vehicle in 3D turning (as SBW's assembly
     * table) as it really looks (a copy taking its synced data: skin, damage...), and who rides it.
     */
    private void renderPreview(GuiGraphics g, int mouseX, int mouseY) {
        Entity real = this.hoveredRow(mouseX, mouseY);
        if (real == null || this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        Entity e = this.previews.computeIfAbsent(real.getId(), k -> real.getType().create(this.minecraft.level));
        if (e == null) {
            return;
        }
        var data = real.getEntityData().getNonDefaultValues();
        if (data != null) {
            e.getEntityData().assignValues(data);
        }
        Component title = real.getDisplayName();
        List<Component> riders = new java.util.ArrayList<>();
        for (Entity p : real.getPassengers()) {
            riders.add(Component.literal("- ").append(p.getDisplayName()));
        }
        if (!riders.isEmpty()) {
            riders.add(0, Component.translatable("gui.ultimaratio.hold.passengers").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
        int w = PREVIEW_W;
        w = Math.max(w, this.font.width(title) + 8);
        for (Component line : riders) {
            w = Math.max(w, this.font.width(line) + 8);
        }
        int top = 14, mh = PREVIEW_H, h = top + mh + riders.size() * 10 + (riders.isEmpty() ? 0 : 2);
        int x = Math.min(mouseX + 12, this.width - w - 4), y = Math.max(4, Math.min(mouseY - h - 4, this.height - h - 4));
        double[] size = e instanceof VehicleEntity v ? A400mHold.size(v) : null;
        // width, height, length, front z; a plain entity: its box
        double bw = size == null ? e.getBbWidth() : size[0], bh = size == null ? e.getBbHeight() : size[1];
        double bl = size == null ? e.getBbWidth() : size[2], midZ = size == null ? 0 : size[3] - size[2] / 2;
        float scale = (float) Math.min((w - 10) / Math.max(Math.max(bw, bl), 0.5), (mh - 10) / Math.max(bh + 0.25 * Math.max(bw, bl), 0.5));

        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        TooltipRenderUtil.renderTooltipBackground(g, x, y, w, h, 0);
        g.drawString(this.font, title, x + 4, y + 3, 0xFFFFFF);
        int ty = y + top + mh + 2;
        for (Component line : riders) {
            g.drawString(this.font, line, x + 4, ty, 0xFFFFFF);
            ty += 10;
        }
        g.pose().popPose();
        g.enableScissor(x, y + top, x + w, y + top + mh);
        g.pose().pushPose();
        g.pose().translate(x + w / 2F, y + top + mh / 2F, 500);
        g.pose().scale(scale, scale, -scale);
        g.pose().mulPose(Axis.XP.rotationDegrees(195));
        g.pose().mulPose(Axis.YP.rotationDegrees((System.currentTimeMillis() % 12000L) * 360F / 12000F));
        g.pose().translate(0, -bh / 2, -midZ);
        RenderDistanceHelper.INSTANCE.markGuiRenderTimestamp();
        Lighting.setupForEntityInInventory();
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        dispatcher.render(e, 0, 0, 0, 0F, 1F, g.pose(), g.bufferSource(), 15728880);
        g.flush();
        dispatcher.setRenderShadow(true);
        g.pose().popPose();
        Lighting.setupFor3DItems();
        g.disableScissor();
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderTooltip(graphics, mouseX, mouseY);
        this.renderPreview(graphics, mouseX, mouseY);
        // hints over the empty airdrop cells
        A400mEntity a400m = this.menu.a400m();
        if (a400m != null && this.hoveredSlot instanceof SlotItemHandler slot && slot.getItemHandler() == a400m.airdrop && !slot.hasItem()) {
            graphics.renderTooltip(this.font, Component.translatable("gui.ultimaratio.airdrop.cargo_hint"), mouseX, mouseY);
        }
    }
}
