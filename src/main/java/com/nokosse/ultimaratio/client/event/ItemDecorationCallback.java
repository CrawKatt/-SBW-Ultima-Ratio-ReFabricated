package com.nokosse.ultimaratio.client.event;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** After the count, durability bar and cooldown of a non-empty stack are drawn in a GUI slot. */
public interface ItemDecorationCallback {
    Event<ItemDecorationCallback> EVENT = EventFactory.createArrayBacked(ItemDecorationCallback.class, listeners -> (graphics, font, stack, x, y) -> {
        for (ItemDecorationCallback listener : listeners) {
            listener.renderDecorations(graphics, font, stack, x, y);
        }
    });

    void renderDecorations(GuiGraphics graphics, Font font, ItemStack stack, int x, int y);
}
