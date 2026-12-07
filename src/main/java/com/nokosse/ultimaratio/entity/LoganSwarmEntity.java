package com.nokosse.ultimaratio.entity;

import com.nokosse.ultimaratio.UltimaRatioConfig;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Militarised Renault Logan: a Giraffe 1X radar on the roof (shift + right click switches it on, like the radar trucks),
 * a camera turret and a swarm drone hatch worked from the front passenger seat (vehicle JSON).
 */
public class LoganSwarmEntity extends RadarVehicleEntity {
    public LoganSwarmEntity(EntityType<? extends LoganSwarmEntity> type, Level level) {
        // the stock Giraffe 1X block's figures (ModBlocks.GIRAFFE_1X): a turn a second, 64 FE a tick, air targets
        super(type, level, new MobileRadar(UltimaRatioConfig.GIRAFFE_1X_RANGE, 20, 64, RealisticRadar.AIR_ALL),
                "deploy", "fold", 0);
    }
}
