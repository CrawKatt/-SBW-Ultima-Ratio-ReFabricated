package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.UltimaRatio;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> REGISTRY =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, UltimaRatio.MODID);

    /** Half-Life 2 health pickup, played when the VAB-SAN heals a rear passenger. */
    public static final RegistryObject<SoundEvent> VAB_SAN_HEAL = REGISTRY.register(
            "vab_san_heal",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "vab_san_heal"))
    );

    public static final RegistryObject<SoundEvent> MORTAR_FIRE = REGISTRY.register(
            "mortar_fire",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "mortar_fire"))
    );

    /** 78 ms clip (60 / 769 RPM): SBW loops it while the trigger is held, so one loop = one round. */
    public static final RegistryObject<SoundEvent> RAFALE_30MM_FIRE = REGISTRY.register(
            "rafale_30mm_fire",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_30mm_fire"))
    );

    public static final RegistryObject<SoundEvent> SAMPT_FIRE = REGISTRY.register(
            "sampt_fire",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "sampt_fire"))
    );

    public static final RegistryObject<SoundEvent> VL_MICA_FIRE = REGISTRY.register(
            "vl_mica_fire",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "vl_mica_fire"))
    );

    public static final RegistryObject<SoundEvent> CAESAR_FIRE = REGISTRY.register(
            "caesar_fire",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "caesar_fire"))
    );

    public static final RegistryObject<SoundEvent> A400M_HATCH = REGISTRY.register(
            "a400m_hatch",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "a400m_hatch"))
    );

    public static final RegistryObject<SoundEvent> SAMPT_DEPLOY = REGISTRY.register(
            "sampt_deploy",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "sampt_deploy"))
    );

    public static final RegistryObject<SoundEvent> SAMPT_FOLD = REGISTRY.register(
            "sampt_fold",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "sampt_fold"))
    );


    public static final RegistryObject<SoundEvent> RAFALE_ENGINE = REGISTRY.register(
            "rafale_engine",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_engine"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_ENGINE_START = REGISTRY.register(
            "rafale_engine_start",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_engine_start"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_ENGINE_INTERIOR = REGISTRY.register(
            "rafale_engine_interior",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_engine_interior"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_ENGINE_STOP_INTERIOR = REGISTRY.register(
            "rafale_engine_stop_interior",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_engine_stop_interior"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_AIR_INTERIOR = REGISTRY.register(
            "rafale_air_interior",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_air_interior"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_AFTERBURNER_3P = REGISTRY.register(
            "rafale_afterburner_3p",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_afterburner_3p"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_IDLE_3P = REGISTRY.register(
            "rafale_idle_3p",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_idle_3p"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_ENGINE_START_INTERIOR = REGISTRY.register(
            "rafale_engine_start_interior",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_engine_start_interior"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_ENGINE_STOP_3P = REGISTRY.register(
            "rafale_engine_stop_3p",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_engine_stop_3p"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_AFTERBURNER_3P_TOP = REGISTRY.register(
            "rafale_afterburner_3p_top",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_afterburner_3p_top"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_GEAR_START = REGISTRY.register(
            "rafale_gear_start",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_gear_start"))
    );

    public static final RegistryObject<SoundEvent> RAFALE_GEAR_LOOP = REGISTRY.register(
            "rafale_gear_loop",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rafale_gear_loop"))
    );

    public static final RegistryObject<SoundEvent> VL_MICA_DEPLOY = REGISTRY.register(
            "vl_mica_deploy",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "vl_mica_deploy"))
    );

    public static final RegistryObject<SoundEvent> VL_MICA_FOLD = REGISTRY.register(
            "vl_mica_fold",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "vl_mica_fold"))
    );

    public static final RegistryObject<SoundEvent> ARABEL_DEPLOY = REGISTRY.register(
            "arabel_deploy",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "arabel_deploy"))
    );

    public static final RegistryObject<SoundEvent> ARABEL_FOLD = REGISTRY.register(
            "arabel_fold",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "arabel_fold"))
    );

    public static final RegistryObject<SoundEvent> GF300_DEPLOY = REGISTRY.register(
            "gf300_deploy",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "gf300_deploy"))
    );

    public static final RegistryObject<SoundEvent> GF300_FOLD = REGISTRY.register(
            "gf300_fold",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "gf300_fold"))
    );

    public static final RegistryObject<SoundEvent> CAESAR_DEPLOY = REGISTRY.register(
            "caesar_deploy",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "caesar_deploy"))
    );

    public static final RegistryObject<SoundEvent> CAESAR_FOLD = REGISTRY.register(
            "caesar_fold",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "caesar_fold"))
    );

    /** OPEX aircraft_gui alarm, looped while a radar's screen shows an enemy or neutral missile. */
    public static final RegistryObject<SoundEvent> RADAR_MISSILE = REGISTRY.register(
            "radar_missile",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "radar_missile"))
    );

    /** OPEX aircraft_gui chime: a radar's screen picks up a new enemy aircraft. */
    public static final RegistryObject<SoundEvent> RADAR_CONTACT = REGISTRY.register(
            "radar_contact",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "radar_contact"))
    );

    /** OPEX aircraft_gui button click: the radar's on/off switch, for whoever presses it. */
    public static final RegistryObject<SoundEvent> RADAR_SWITCH = REGISTRY.register(
            "radar_switch",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "radar_switch"))
    );

    public static final RegistryObject<SoundEvent> RADAR_MOTOR_START = REGISTRY.register(
            "radar_motor_start",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "radar_motor_start"))
    );

    public static final RegistryObject<SoundEvent> RADAR_MOTOR_LOOP = REGISTRY.register(
            "radar_motor_loop",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "radar_motor_loop"))
    );

    public static final RegistryObject<SoundEvent> RADAR_MOTOR_STOP = REGISTRY.register(
            "radar_motor_stop",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "radar_motor_stop"))
    );

    /** RWR beep, once a second while a radar that is not a friend sees the aircraft (RwrClient). */
    public static final RegistryObject<SoundEvent> RWR_APPEAR_ON_RADAR = REGISTRY.register(
            "rwr_appear_on_radar",
            () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(UltimaRatio.MODID, "rwr_appear_on_radar"))
    );
}
