package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.init.ModItems;
import com.atsuishio.superbwarfare.item.misc.MedicalKitItem;
import com.nokosse.ultimaratio.init.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** VAB-SAN: the two rear seats (places 3 and 4) heal a hurt occupant with a medical kit taken from the vehicle's trunk. */
public class VabSanEntity extends VbmrEntity {
    private static final int FIRST_MEDIC_SEAT = 2;

    public VabSanEntity(EntityType<? extends VbmrEntity> type, Level level) {
        super(type, level);
    }

    @Override
    public void baseTick() {
        super.baseTick();
        if (this.level().isClientSide || this.tickCount % 10 != 0) {
            return;
        }
        for (var passenger : this.getPassengers()) {
            // no kit while the previous one's regeneration is still running, or one kit would be spent per check
            if (passenger instanceof LivingEntity living && this.getSeatIndex(passenger) >= FIRST_MEDIC_SEAT
                    && living.getHealth() < living.getMaxHealth() && !living.hasEffect(MobEffects.REGENERATION)
                    && takeMedicalKit()) {
                ((MedicalKitItem) ModItems.MEDICAL_KIT.get()).treat(living);
                this.level().playSound(null, living.blockPosition(), ModSounds.VAB_SAN_HEAL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            }
        }
    }

    private boolean takeMedicalKit() {
        for (int i = 0; i < this.getContainerSize(); i++) {
            if (this.getItem(i).is(ModItems.MEDICAL_KIT.get())) {
                this.removeItem(i, 1);
                this.setChanged();
                return true;
            }
        }
        return false;
    }
}
