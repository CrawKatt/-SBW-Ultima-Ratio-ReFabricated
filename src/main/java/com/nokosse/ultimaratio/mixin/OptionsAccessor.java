package com.nokosse.ultimaratio.mixin;

import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The view distance the server announced, in chunks, for the fighter radar's circle. */
@Mixin(Options.class)
public interface OptionsAccessor {
    @Accessor("serverRenderDistance")
    int ultimaratio$serverRenderDistance();
}
