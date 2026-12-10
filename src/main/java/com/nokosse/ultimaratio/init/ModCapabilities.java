package com.nokosse.ultimaratio.init;

import team.reborn.energy.api.EnergyStorage;

public class ModCapabilities {
    public static void register() {
        EnergyStorage.SIDED.registerForBlockEntity(
                (be, side) -> be.getEnergyCapability(), ModBlocks.GF300_BE);
        EnergyStorage.SIDED.registerForBlockEntity(
                (be, side) -> be.getEnergyCapability(), ModBlocks.GM400_BE);
        EnergyStorage.SIDED.registerForBlockEntity(
                (be, side) -> be.getEnergyCapability(), ModBlocks.GIRAFFE_1X_BE);
        EnergyStorage.SIDED.registerForBlockEntity(
                (be, side) -> be.getEnergyCapability(), ModBlocks.GCS_BE);
    }
}
