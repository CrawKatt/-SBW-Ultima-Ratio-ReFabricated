package com.nokosse.ultimaratio.item;

import com.atsuishio.superbwarfare.item.misc.AbstractDeployerItem;
import com.nokosse.ultimaratio.entity.Bh3Entity;
import com.nokosse.ultimaratio.init.ModEntities;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;

/** Set down like SBW's drone item. */
public class Bh3Item extends AbstractDeployerItem {
    public Bh3Item() {
        super(new Properties().rarity(Rarity.UNCOMMON));
    }

    @Override
    public Entity spawnDeployedEntity(Level level, Player player) {
        return new Bh3Entity(ModEntities.BH3.get(), level);
    }
}
