package com.nokosse.ultimaratio;

import net.minecraftforge.common.ForgeConfigSpec;

public final class UltimaRatioConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue SAMPT_MIN_TARGET_HEIGHT;
    public static final ForgeConfigSpec.BooleanValue DRONE_CHUNK_LOADING;
    public static final ForgeConfigSpec.DoubleValue GF300_RANGE;
    public static final ForgeConfigSpec.DoubleValue GM400_RANGE;
    public static final ForgeConfigSpec.DoubleValue GIRAFFE_1X_RANGE;
    public static final ForgeConfigSpec.DoubleValue GO12_RANGE;
    public static final ForgeConfigSpec.DoubleValue SAMPT_NG_RADAR_RANGE;
    public static final ForgeConfigSpec.DoubleValue ARABEL_RADAR_RANGE;
    public static final ForgeConfigSpec.BooleanValue REALISTIC_RADAR;
    public static final ForgeConfigSpec.BooleanValue RADAR_ON_NON_UR_JETS;
    public static final ForgeConfigSpec.DoubleValue JET_CANNON_AIR_MULTIPLIER;
    public static final ForgeConfigSpec.BooleanValue AIR_TO_AIR_NO_GROUND_LOCK;
    public static final ForgeConfigSpec.IntValue MISSILE_SELF_DESTRUCT_SECONDS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        SAMPT_MIN_TARGET_HEIGHT = b
                .comment("SAMP/T MAMBA auto mode: targets lower than (launcher Y + this value) are ignored.",
                        "0 = engages every target above its own Y, 20 = ignores anything within 20 blocks of its Y.")
                .defineInRange("samptMinTargetHeight", 20.0, 0.0, 1024.0);
        DRONE_CHUNK_LOADING = b
                .comment("VSR700 / MQ-9: a drone keeps its own chunks loaded (a chunk ticket follows it), even without a pilot or a player nearby,",
                        "so it keeps flying/loitering and the GCS can still list it. Costs a few loaded chunks per drone: turn off on busy servers.")
                .define("droneChunkLoading", true);
        GF300_RANGE = b
                .comment("GF300 radar range in blocks (the wider mode doubles it).")
                .defineInRange("gf300Range", 1250.0, 16.0, 100000.0);
        GM400_RANGE = b
                .comment("GM400 radar range in blocks (the wider mode doubles it).")
                .defineInRange("gm400Range", 2500.0, 16.0, 100000.0);
        GIRAFFE_1X_RANGE = b
                .comment("Giraffe 1X radar range in blocks (the wider mode doubles it).")
                .defineInRange("giraffe1xRange", 250.0, 16.0, 100000.0);
        GO12_RANGE = b
                .comment("GO12 radar range in blocks, for vehicles and living things alike (fixed: it has no wider mode).")
                .defineInRange("go12Range", 500.0, 16.0, 100000.0);
        SAMPT_NG_RADAR_RANGE = b
                .comment("SAMP/T NG radar range in blocks.")
                .defineInRange("samptNgRadarRange", 2000.0, 16.0, 100000.0);
        ARABEL_RADAR_RANGE = b
                .comment("Arabel (MAMBA radar) range in blocks.")
                .defineInRange("arabelRadarRange", 1000.0, 16.0, 100000.0);
        REALISTIC_RADAR = b
                .comment("false: every UR radar sees everything. true: each radar sees only its real targets:",
                        "GM400 / GF300 / SAMP-T NG / Arabel aircraft, missiles and big flying mobs, but nothing within 20 blocks of the ground or water (terrain hugging); Giraffe 1X also small flyers (drones, bats, phantoms, elytra);",
                        "GO12 everything on the ground or the water, nothing airborne.")
                .define("realisticRadar", false);
        RADAR_ON_NON_UR_JETS = b
                .comment("true: Ultima Ratio also puts its fighter radar (button under the jet's inventory) on every modern jet that is",
                        "not from Ultima Ratio: Superb Warfare's (A-10, J-16, AC-130H) and other addons'. WW2 planes never get it.",
                        "false: the radar stays on the Rafale and F-35A only. Turn it off if another addon already gives its jets a radar,",
                        "so the two do not overlap. Read by the server: on a multiplayer server, set it there.")
                .define("radarOnNonUltimaRatioJets", true);
        JET_CANNON_AIR_MULTIPLIER = b
                .comment("Damage multiplier of an airplane's cannon against another airplane (any mod), for gun dogfights.",
                        "Nothing else changes: ground vehicles, helicopters and troops take the usual damage. 1 = off.",
                        "At 3, a 400 health jet goes down in about 19 hits of the Rafale's or F-35A's cannon instead of 55.",
                        "Read by the server: on a multiplayer server, set it there.")
                .defineInRange("jetCannonAirDamageMultiplier", 3.0, 0.0, 100.0);
        AIR_TO_AIR_NO_GROUND_LOCK = b
                .comment("true: an airplane's air-to-air missiles (anti-air ammo, any mod) cannot lock anything on the ground or the water.",
                        "Air-to-ground and anti-radiation missiles are not affected. Read by each player's game, where the lock happens.")
                .define("airToAirNoGroundLock", true);
        MISSILE_SELF_DESTRUCT_SECONDS = b
                .comment("Every guided missile (Superb Warfare's and the addons' built on it) blows itself up this many seconds after launch,",
                        "so lost missiles do not fly on forever. 0 = off. Read by the server: on a multiplayer server, set it there.")
                .defineInRange("missileSelfDestructSeconds", 120, 0, 3600);
        SPEC = b.build();
    }

    private UltimaRatioConfig() {
    }
}
