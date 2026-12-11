package com.nokosse.ultimaratio.entity;

/**
 * The fighter radar's switch, added to every SBW vehicle (FighterRadarVehicleMixin). The server decides who has one
 * (FighterRadar.fitted) and syncs it, so its config applies to every client.
 */
public interface RadarCarrier {
    boolean ultimaratio$hasRadar();

    boolean ultimaratio$radarOn();

    /** Switched on, still warming up (FighterRadar.WARMUP): not transmitting yet. */
    boolean ultimaratio$radarWarming();

    void ultimaratio$toggleRadar();
}
