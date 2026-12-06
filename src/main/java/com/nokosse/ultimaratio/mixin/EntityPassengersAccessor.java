package com.nokosse.ultimaratio.mixin;

import com.google.common.collect.ImmutableList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Entity.passengers, for the A400M: SBW rebuilds it from its seats only and would drop the vehicles in the hold. */
@Mixin(Entity.class)
public interface EntityPassengersAccessor {
    @Mutable
    @Accessor("passengers")
    void ultimaratio$setPassengers(ImmutableList<Entity> passengers);
}
