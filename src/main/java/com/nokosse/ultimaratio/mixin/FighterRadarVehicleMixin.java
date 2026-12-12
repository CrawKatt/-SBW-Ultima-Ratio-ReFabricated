package com.nokosse.ultimaratio.mixin;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.nokosse.ultimaratio.entity.FighterRadar;
import com.nokosse.ultimaratio.entity.RadarCarrier;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives SBW vehicles the fighter radar switch and runs the radar on the server. */
@Mixin(value = VehicleEntity.class, remap = false)
public abstract class FighterRadarVehicleMixin implements RadarCarrier {
    @Unique
    private static final EntityDataAccessor<Byte> ULTIMARATIO$RADAR =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.BYTE);
    @Unique
    private static final byte ULTIMARATIO$NONE = 0, ULTIMARATIO$OFF = 1, ULTIMARATIO$ON = 2, ULTIMARATIO$WARMING = 3;
    /** Ticks a radar takes from switch-on to transmitting (server only, not saved: a reload restarts it). */
    @Unique
    private int ultimaratio$warmup;
    @Unique
    private final FighterRadar ultimaratio$radar = new FighterRadar();

    @Inject(method = {"defineSynchedData", "method_5693"}, at = @At("TAIL"), remap = false)
    private void ultimaratio$defineRadar(CallbackInfo ci) {
        ((VehicleEntity) (Object) this).getEntityData().define(ULTIMARATIO$RADAR, ULTIMARATIO$NONE);
    }

    @Inject(method = {"baseTick", "method_5670"}, at = @At("HEAD"), remap = false)
    private void ultimaratio$tickRadar(CallbackInfo ci) {
        VehicleEntity vehicle = (VehicleEntity) (Object) this;
        if (vehicle.level().isClientSide) {
            return;
        }
        byte state = vehicle.getEntityData().get(ULTIMARATIO$RADAR);
        byte wanted = !FighterRadar.fitted(vehicle) ? ULTIMARATIO$NONE
                : state == ULTIMARATIO$NONE ? ULTIMARATIO$OFF : state;
        if (wanted == ULTIMARATIO$WARMING && --this.ultimaratio$warmup <= 0) {
            wanted = ULTIMARATIO$ON;
        }
        if (wanted != state) {
            vehicle.getEntityData().set(ULTIMARATIO$RADAR, wanted);
        }
        if (wanted != ULTIMARATIO$NONE && !vehicle.isWreck() && vehicle.getFirstPassenger() instanceof ServerPlayer pilot) {
            this.ultimaratio$radar.tick(vehicle, pilot, wanted == ULTIMARATIO$ON);
        } else {
            this.ultimaratio$radar.clear();
        }
    }

    @Override
    public boolean ultimaratio$hasRadar() {
        return ((VehicleEntity) (Object) this).getEntityData().get(ULTIMARATIO$RADAR) != ULTIMARATIO$NONE;
    }

    @Override
    public boolean ultimaratio$radarOn() {
        return ((VehicleEntity) (Object) this).getEntityData().get(ULTIMARATIO$RADAR) == ULTIMARATIO$ON;
    }

    @Override
    public boolean ultimaratio$radarWarming() {
        return ((VehicleEntity) (Object) this).getEntityData().get(ULTIMARATIO$RADAR) == ULTIMARATIO$WARMING;
    }

    /** Off: starts the warm-up (FighterRadar.WARMUP ticks, then on). On or warming: off at once. */
    @Override
    public void ultimaratio$toggleRadar() {
        if (this.ultimaratio$hasRadar()) {
            boolean off = !this.ultimaratio$radarOn() && !this.ultimaratio$radarWarming();
            this.ultimaratio$warmup = FighterRadar.WARMUP;
            ((VehicleEntity) (Object) this).getEntityData().set(ULTIMARATIO$RADAR, off ? ULTIMARATIO$WARMING : ULTIMARATIO$OFF);
        }
    }
}
