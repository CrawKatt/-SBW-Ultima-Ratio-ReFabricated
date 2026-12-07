package com.nokosse.ultimaratio.inventory;

import com.nokosse.ultimaratio.init.ModMenus;
import net.minecraft.world.entity.player.Inventory;

/** The F-35A's magazine menu: the nine cells of its "Mini" container in one row. */
public class F35Menu extends Vsr700Menu {
    public F35Menu(int id, Inventory inventory, int entityId) {
        super(ModMenus.F35A.get(), id, inventory, entityId);
    }

    @Override
    public int cells() {
        return 9;
    }

    @Override
    public void addVehicleInventory() {
        // Centred on x=88 like the boxes Vsr700Screen draws (the first slot at 80 for one cell)
        for (int i = 0; i < cells(); i++) {
            this.addSlot(new VehicleSlot(this.getVehicle(), i, 80 - (cells() - 1) * 9 + 18 * i, 18));
        }
    }
}
