package com.nokosse.ultimaratio.inventory;

import com.atsuishio.superbwarfare.init.ModItems;
import com.atsuishio.superbwarfare.inventory.menu.AbstractVehicleContainerMenu;
import com.nokosse.ultimaratio.entity.A400mEntity;
import com.nokosse.ultimaratio.init.ModMenus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;

/**
 * SBW's "Huge" vehicle menu (same 6 x 17 hold, same layout) plus the A400M airdrop panel to the left of the player
 * inventory (3 x 3 cargo grid) and the vehicle hold panel to the right. Buttons go through vanilla's container button packet.
 */
public class A400mMenu extends AbstractVehicleContainerMenu {
    public static final int BUTTON_DROP = 0;
    public static final int BUTTON_RAMP = 1;
    /** BUTTON_UNLOAD + i drives hold vehicle i out (or drops it); the hold checks i. */
    public static final int BUTTON_UNLOAD = 2;
    /**
     * Airdrop panel, relative to the player inventory's left edge like every slot here: x -69..-3, y 134..218 (2 px
     * clear of the hold, the left edge and the player inventory). 3 x 3 cargo grid, then the DROP button.
     */
    public static final int GRID_X = -62, GRID_Y = 140, DROP_Y = 196;

    public A400mMenu(int id, Inventory inventory, int entityId) {
        super(ModMenus.A400M.get(), id, inventory, entityId);
        if (this.getVehicle() instanceof A400mEntity a400m) {
            for (int i = 0; i < A400mEntity.CARGO_SLOTS; i++) {
                this.addSlot(new SlotItemHandler(a400m.airdrop, i, GRID_X + i % 3 * 18, GRID_Y + i / 3 * 18));
            }
        }
    }

    public A400mEntity a400m() {
        return this.getVehicle() instanceof A400mEntity a400m ? a400m : null;
    }

    @Override
    public int getRows() {
        return 6;
    }

    @Override
    public void addVehicleInventory() {
        for (int r = 0; r < getRows(); r++) {
            for (int c = 0; c < 17; c++) {
                this.addSlot(new VehicleSlot(this.getVehicle(), c + r * 17, 8 + c * 18 - 72, 18 + r * 18));
            }
        }
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        A400mEntity a400m = this.a400m();
        if (a400m == null || !this.stillValid(player)) {
            return false;
        }
        if (id == BUTTON_DROP) {
            a400m.dropCargo();
        } else if (id == BUTTON_RAMP) {
            a400m.toggleRamp();
        } else if (id >= BUTTON_UNLOAD) {
            a400m.hold.unloadOrDrop(id - BUTTON_UNLOAD);
        } else {
            return false;
        }
        return true;
    }
}
