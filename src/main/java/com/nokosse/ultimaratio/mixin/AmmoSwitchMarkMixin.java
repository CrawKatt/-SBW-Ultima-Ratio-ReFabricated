package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.data.gun.AmmoConsumer;
import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Vehicle weapons: each ammo reloads on its own, in the background. Leaving an empty ammo notes when its reload ends
 * (what was left of it, else a whole one); coming back to it waits for that, and an ammo with nothing pending loads in
 * 1 s. AmmoSwitchReloadMixin applies it to the reload SBW then starts.
 */
@Mixin(value = GunData.class, remap = false)
public abstract class AmmoSwitchMarkMixin {
    @Unique
    private static final String READY = "UrReady", QUICK = "UrQuickLoad";
    @Unique
    private static final int QUICK_TICKS = 20;
    @Unique
    private boolean ultimaratio$switching;

    @Inject(method = "changeAmmoConsumer", at = @At("HEAD"))
    private void ultimaratio$leave(int index, Entity ammoSupplier, CallbackInfo info) {
        GunData data = (GunData) (Object) this;
        // a player's ammo supplier is the player: hand-held guns keep SBW's reload
        this.ultimaratio$switching = ammoSupplier != null && !(ammoSupplier instanceof Player)
                && index != data.selectedAmmoType.get();
        if (!this.ultimaratio$switching || data.hasEnoughAmmoToShoot(ammoSupplier)) {
            return;
        }
        long now = ammoSupplier.level().getGameTime();
        CompoundTag ready = data.data().getCompound(READY);
        String key = ultimaratio$key(data.selectedAmmoConsumer());
        long at = ready.getLong(key);
        long remaining = data.reloading() ? data.reload.time() : at > now ? at - now : data.get(GunProp.EMPTY_RELOAD_TIME);
        ready.putLong(key, now + remaining);
        data.data().put(READY, ready);
    }

    @Inject(method = "changeAmmoConsumer", at = @At("RETURN"))
    private void ultimaratio$arrive(int index, Entity ammoSupplier, CallbackInfo info) {
        GunData data = (GunData) (Object) this;
        if (!this.ultimaratio$switching || data.hasEnoughAmmoToShoot(ammoSupplier)) {
            return;
        }
        long now = ammoSupplier.level().getGameTime();
        long at = data.data().getCompound(READY).getLong(ultimaratio$key(data.selectedAmmoConsumer()));
        data.data().putInt(QUICK, (int) Math.max(QUICK_TICKS, at - now));
    }

    @Unique
    private static String ultimaratio$key(AmmoConsumer consumer) {
        return consumer.getAmmo() + "#" + consumer.getAmmoSlot();
    }
}
