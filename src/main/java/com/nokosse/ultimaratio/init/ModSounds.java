package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.UltimaRatio;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public class ModSounds {
    public static final SoundEvent MORTAR_FIRE = register("mortar_fire");

    /** 78 ms clip (60 / 769 RPM): SBW loops it while the trigger is held, so one loop = one round. */
    public static final SoundEvent RAFALE_30MM_FIRE = register("rafale_30mm_fire");

    public static final SoundEvent SAMPT_FIRE = register("sampt_fire");

    public static final SoundEvent VL_MICA_FIRE = register("vl_mica_fire");

    public static final SoundEvent CAESAR_FIRE = register("caesar_fire");

    public static final SoundEvent A400M_HATCH = register("a400m_hatch");

    private static SoundEvent register(String name) {
        ResourceLocation id = new ResourceLocation(UltimaRatio.MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void register() {
    }
}
