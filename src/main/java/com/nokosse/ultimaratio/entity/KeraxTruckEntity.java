package com.nokosse.ultimaratio.entity;

import com.nokosse.ultimaratio.inventory.KeraxMenu;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Renault Kerax flatbed: carries vehicles on its rear deck like the A400M hold (LOAD from the menu, no ramp, no
 * parachute). Limits are the deck of the model (geo, data = geo / 16): plate 2.576 wide (x +-1.288), top at y 1.5, from
 * the headboard (z 0.884) to the rear edge (z -4.929) = 5.813 long, rear end (tailgate) at z -5.2. Height: 3.0 m above the deck
 * (user's choice, 4.5 m overall). LOAD range 8 m from the rear end.
 */
public class KeraxTruckEntity extends HoldVehicleEntity {
    private static final VehicleHold.Spec DECK = new VehicleHold.Spec(3.0, 5.0, 5.813, -5.2, 8, 1.5, 0.884);

    public KeraxTruckEntity(EntityType<? extends KeraxTruckEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public VehicleHold.Spec holdSpec() {
        return DECK;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory, @NotNull Player player) {
        return player.isSpectator() ? null : new KeraxMenu(id, inventory, this.getId());
    }
}
