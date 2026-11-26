package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.tools.SeekTool;
import com.atsuishio.superbwarfare.world.saveddata.TDMSavedData;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.PlayerTeam;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/** Who may switch an owned automatic weapon (MAMBA, Serval LAD): its owner and the owner's scoreboard team. */
final class OwnerTeam {
    private OwnerTeam() {
    }

    /** Also the IFF of an owned weapon whose owner is offline: true for the owner and their team. */
    static boolean canControl(Level level, @Nullable UUID owner, Entity entity) {
        if (owner == null || owner.equals(entity.getUUID())) {
            return true;
        }
        Player online = level.getPlayerByUUID(owner);
        if (online != null) {
            // SBW's own team test, so a team deathmatch (everyone hostile) is respected
            return SeekTool.IN_SAME_TEAM.test(online, entity);
        }
        // Owner offline: the scoreboard still knows their team, by name
        String name = profile(level, owner).map(GameProfile::getName).orElse(null);
        PlayerTeam team = name == null ? null : level.getScoreboard().getPlayersTeam(name);
        return team != null && team == entity.getTeam() && !TDMSavedData.enabledTDM(entity);
    }

    /**
     * Every tick: a weapon nobody owns yet belongs to the first player who drives it (its builder drives it out of the
     * crate), so an enemy cannot claim a freshly deployed launcher with a shift-click. SBW forgets its own last driver
     * after 10 s, hence this.
     */
    @Nullable
    static UUID firstDriver(@Nullable UUID owner, VehicleEntity vehicle) {
        return owner == null && vehicle.getFirstPassenger() instanceof Player driver ? driver.getUUID() : owner;
    }

    private static Optional<GameProfile> profile(Level level, UUID uuid) {
        MinecraftServer server = level.getServer();
        GameProfileCache profiles = server == null ? null : server.getProfileCache();
        return profiles == null ? Optional.empty() : profiles.get(uuid);
    }
}
