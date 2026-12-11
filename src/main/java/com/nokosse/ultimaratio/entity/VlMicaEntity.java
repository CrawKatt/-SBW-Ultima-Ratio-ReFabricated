package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.client.animation.AnimationPlayType;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationContext;
import com.atsuishio.superbwarfare.client.animation.entity.VehicleAnimationInstance;
import com.atsuishio.superbwarfare.data.gun.GunData;
import com.nokosse.ultimaratio.init.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * VL MICA: the MAMBA's deploy / auto-fire cycle on an Arquus Zetros 6x6, with four vertical MICA silos. The hook-lift
 * stands the container up; each silo lid stays open once its missile is gone, until the reload.
 */
public class VlMicaEntity extends MambaEntity {
    private static final int SILOS = 4;
    private int clientAmmo = -1;

    public VlMicaEntity(EntityType<? extends VlMicaEntity> type, Level level) {
        super(type, level);
    }

    /** Stabilizers 2.5 s + a 0.5 s pause before the container rises. */
    @Override
    protected int stabTicks() {
        return 60;
    }

    @Override
    protected int deployTicks() {
        return 80;
    }

    /** FCP turret motor (tools/mica_sounds.py): 7 s, one run per stabilizer / hook-lift movement of the animation. */
    @Override
    protected SoundEvent deploySound() {
        return ModSounds.VL_MICA_DEPLOY.get();
    }

    @Override
    protected SoundEvent foldSound() {
        return ModSounds.VL_MICA_FOLD.get();
    }

    /** Engages aircraft only, never missiles. */
    @Override
    protected boolean hasTargetFilter() {
        return false;
    }

    @Override
    public double autoRange() {
        return 500.0;
    }

    @Override
    protected double siloLength() {
        return 3.7;
    }

    @Override
    public void baseTick() {
        super.baseTick();
        if (this.level().isClientSide) {
            this.tickSiloLids();
        }
    }

    /**
     * BoundUpWithAmmoAmount fires silo {@code ammo} (4 first). Lids start closed; a shot (ammo drop) opens the fired
     * silo's lid, a reload (ammo rise) closes them all.
     */
    private void tickSiloLids() {
        GunData gun = this.getGunData("Main");
        int ammo = gun == null ? SILOS : gun.ammo.get();
        if (this.clientAmmo < 0 || ammo == this.clientAmmo) {
            this.clientAmmo = ammo;
            return;
        }
        VehicleAnimationInstance<?> anim = this.getAnim();
        VehicleAnimationContext<?> context = anim == null ? null : anim.getContext();
        if (context == null) {
            return;
        }
        for (int i = 1; i <= SILOS; i++) {
            if (ammo > this.clientAmmo) {
                context.stopAnimation("fire-silo" + i, 2);
            } else if (ammo < i && i <= this.clientAmmo) {
                context.playAnimation("fire-silo" + i, AnimationPlayType.PLAY_ONCE_HOLD, 0);
            }
        }
        this.clientAmmo = ammo;
    }
}
