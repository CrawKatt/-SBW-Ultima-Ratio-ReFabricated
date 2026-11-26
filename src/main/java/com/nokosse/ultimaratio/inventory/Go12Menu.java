package com.nokosse.ultimaratio.inventory;

import com.atsuishio.superbwarfare.inventory.menu.AbstractVehicleContainerMenu;
import com.nokosse.ultimaratio.entity.Go12Entity;
import com.nokosse.ultimaratio.init.ModMenus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/** The GO12's menu: its battery slot and the ON/OFF switch (button 0), above the player inventory. */
public class Go12Menu extends AbstractVehicleContainerMenu {
    public static final int SLOT_X = 116, SLOT_Y = 54;

    public Go12Menu(int id, Inventory inventory, int entityId) {
        super(ModMenus.GO12.get(), id, inventory, entityId);
    }

    /** Three rows of SBW's layout maths: room for the energy bar above the player inventory. */
    @Override
    public int getRows() {
        return 3;
    }

    @Override
    public void addVehicleInventory() {
        this.addSlot(new VehicleSlot(this.getVehicle(), 0, SLOT_X, SLOT_Y));
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id != 0 || !(this.getVehicle() instanceof Go12Entity radar)) return false;
        radar.toggle(player);
        return true;
    }
}
