package com.nokosse.ultimaratio.init;

import com.nokosse.ultimaratio.UltimaRatio;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public class ModSounds {
    /** Half-Life 2 health pickup, played when the VAB-SAN heals a rear passenger. */
    public static final SoundEvent VAB_SAN_HEAL = register("vab_san_heal");

    public static final SoundEvent MORTAR_FIRE = register("mortar_fire");

    /** 78 ms clip (60 / 769 RPM): SBW loops it while the trigger is held, so one loop = one round. */
    public static final SoundEvent RAFALE_30MM_FIRE = register("rafale_30mm_fire");

    public static final SoundEvent SAMPT_FIRE = register("sampt_fire");

    public static final SoundEvent VL_MICA_FIRE = register("vl_mica_fire");

    public static final SoundEvent CAESAR_FIRE = register("caesar_fire");

    public static final SoundEvent A400M_HATCH = register("a400m_hatch");

    public static final SoundEvent SAMPT_DEPLOY = register("sampt_deploy");

    public static final SoundEvent SAMPT_FOLD = register("sampt_fold");


    public static final SoundEvent RAFALE_ENGINE = register("rafale_engine");

    public static final SoundEvent RAFALE_ENGINE_START = register("rafale_engine_start");

    public static final SoundEvent RAFALE_ENGINE_INTERIOR = register("rafale_engine_interior");

    public static final SoundEvent RAFALE_ENGINE_STOP_INTERIOR = register("rafale_engine_stop_interior");

    public static final SoundEvent RAFALE_AIR_INTERIOR = register("rafale_air_interior");

    public static final SoundEvent RAFALE_AFTERBURNER_3P = register("rafale_afterburner_3p");

    public static final SoundEvent RAFALE_IDLE_3P = register("rafale_idle_3p");

    public static final SoundEvent RAFALE_ENGINE_START_INTERIOR = register("rafale_engine_start_interior");

    public static final SoundEvent RAFALE_ENGINE_STOP_3P = register("rafale_engine_stop_3p");

    public static final SoundEvent RAFALE_AFTERBURNER_3P_TOP = register("rafale_afterburner_3p_top");

    public static final SoundEvent RAFALE_GEAR_START = register("rafale_gear_start");

    public static final SoundEvent RAFALE_GEAR_LOOP = register("rafale_gear_loop");

    public static final SoundEvent VL_MICA_DEPLOY = register("vl_mica_deploy");

    public static final SoundEvent VL_MICA_FOLD = register("vl_mica_fold");

    public static final SoundEvent ARABEL_DEPLOY = register("arabel_deploy");

    public static final SoundEvent ARABEL_FOLD = register("arabel_fold");

    public static final SoundEvent GF300_DEPLOY = register("gf300_deploy");

    public static final SoundEvent GF300_FOLD = register("gf300_fold");

    public static final SoundEvent CAESAR_DEPLOY = register("caesar_deploy");

    public static final SoundEvent CAESAR_FOLD = register("caesar_fold");

    /** OPEX aircraft_gui alarm, looped while a radar's screen shows an enemy or neutral missile. */
    public static final SoundEvent RADAR_MISSILE = register("radar_missile");

    /** OPEX aircraft_gui chime: a radar's screen picks up a new enemy aircraft. */
    public static final SoundEvent RADAR_CONTACT = register("radar_contact");

    /** OPEX aircraft_gui button click: the radar's on/off switch, for whoever presses it. */
    public static final SoundEvent RADAR_SWITCH = register("radar_switch");

    public static final SoundEvent RADAR_MOTOR_START = register("radar_motor_start");

    public static final SoundEvent RADAR_MOTOR_LOOP = register("radar_motor_loop");

    public static final SoundEvent RADAR_MOTOR_STOP = register("radar_motor_stop");

    /** RWR beep, once a second while a radar that is not a friend sees the aircraft (RwrClient). */
    public static final SoundEvent RWR_APPEAR_ON_RADAR = register("rwr_appear_on_radar");

    private static SoundEvent register(String name) {
        ResourceLocation id = new ResourceLocation(UltimaRatio.MODID, name);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }

    public static void register() {
    }
}
