package com.nokosse.ultimaratio.inventory;

import com.nokosse.ultimaratio.entity.HoldVehicleEntity;
import com.nokosse.ultimaratio.entity.KeraxTruckEntity;
import com.nokosse.ultimaratio.init.ModMenus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import com.atsuishio.superbwarfare.inventory.menu.AbstractVehicleContainerMenu;
import org.jetbrains.annotations.NotNull;

/** SBW's Mini vehicle menu (1 x 9) plus the vehicle hold panel of the flatbed, right of the player inventory. */
public class KeraxMenu extends AbstractVehicleContainerMenu implements HoldMenu {
    public KeraxMenu(int id, Inventory inventory, int entityId) {
        super(ModMenus.KERAX.get(), id, inventory, entityId);
    }

    @Override
    public int getRows() {
        return 1;
    }

    @Override
    public void addVehicleInventory() {
        for (int c = 0; c < 9; c++) {
            this.addSlot(new VehicleSlot(this.getVehicle(), c, 8 + c * 18, 18));
        }
    }

    @Override
    public HoldVehicleEntity carrier() {
        return this.getVehicle() instanceof KeraxTruckEntity truck ? truck : null;
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (this.carrier() == null || id < BUTTON_UNLOAD || !this.stillValid(player)) {
            return false;
        }
        this.carrier().hold.unloadOrDrop(id - BUTTON_UNLOAD);
        return true;
    }
}
