package com.nokosse.ultimaratio.init;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.level.GameRules;

public final class ModGameRules {
    /** Game rule names cannot hold spaces, so this is /gamerule ultimaratioSamptTargetAllies. */
    public static final GameRules.Key<GameRules.BooleanValue> SAMPT_TARGET_ALLIES =
            GameRuleRegistry.register("ultimaratioSamptTargetAllies", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(false));

    /** /gamerule ultimaratioRadarChunkLoading: a deployed radar truck keeps its chunks loaded. */
    public static final GameRules.Key<GameRules.BooleanValue> RADAR_CHUNK_LOADING =
            GameRuleRegistry.register("ultimaratioRadarChunkLoading", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

    /** /gamerule ultimaratioDroneChunkLoading: VSR700 / MQ-9 keep their chunks loaded (also needs the droneChunkLoading config). */
    public static final GameRules.Key<GameRules.BooleanValue> DRONE_CHUNK_LOADING =
            GameRuleRegistry.register("ultimaratioDroneChunkLoading", GameRules.Category.MISC, GameRuleFactory.createBooleanRule(true));

    private ModGameRules() {}

    /** Touching the class registers the rule; call once while the mod loads. */
    public static void register() {}
}
