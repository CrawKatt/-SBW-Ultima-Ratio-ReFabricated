package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.init.ModTags;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import com.nokosse.ultimaratio.client.MotorSounds;
import com.nokosse.ultimaratio.init.ModBlocks;
import com.nokosse.ultimaratio.inventory.Go12Menu;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Thales Ground Observer 12: a man-portable ground surveillance radar on a tripod, set down and picked up like SBW's
 * mortar (Go12Item / shift + crowbar). Right click opens its battery menu (Go12Menu): an ON/OFF switch and one battery
 * slot that SBW's vehicle code drains into its own storage. While on, it scans like any radar (fixed range and turn
 * rate, no modes); the picture goes to the player who set it down.
 */
public class Go12Entity extends VehicleEntity {
    public static final EntityDataAccessor<Boolean> ON =
            SynchedEntityData.defineId(Go12Entity.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> RUNNING =
            SynchedEntityData.defineId(Go12Entity.class, EntityDataSerializers.BOOLEAN);

    /** 30 deg/s (5 rpm): the top of the real GO12's 12 to 32 deg/s scan rate. */
    public static final int CYCLE_TICKS = 240;
    /** FE/t: the real set draws about 70 W, the least of the mod's radars (GF300: 256). */
    public static final int ENERGY_COST = 16;
    /** Item tag keys that carry the radar's state through Go12Item. */
    public static final String TAG_ENERGY = "Energy", TAG_ON = "On";

    private @Nullable UUID owner;
    /** Energy restored from the item, applied on the first server tick (the storage is ready by then). */
    private int pendingEnergy = -1;

    private boolean clientRunning;

    public Go12Entity(EntityType<Go12Entity> type, Level level) {
        super(type, level);
    }

    public boolean isOn() {
        return this.entityData.get(ON);
    }

    /** Client: on and powered, the antenna turns. */
    public boolean isRunning() {
        return this.entityData.get(RUNNING);
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
    }

    public void restoreFrom(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        this.pendingEnergy = tag.getInt(TAG_ENERGY);
        this.entityData.set(ON, tag.getBoolean(TAG_ON));
    }

    public void toggle(Player player) {
        if (!OwnerTeam.canControl(this.level(), this.owner, player)) {
            player.displayClientMessage(Component.translatable("tips.ultimaratio.auto.other_team")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        this.entityData.set(ON, !isOn());
        this.level().playSound(null, this.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.5F, isOn() ? 0.6F : 0.5F);
    }

    // --- right click: the battery menu; shift + crowbar still picks it up (SBW) -------------------------------

    @Override
    public @NotNull InteractionResult interact(@NotNull Player player, @NotNull InteractionHand hand) {
        if (player.getMainHandItem().is(ModTags.Items.TOOLS_CROWBAR) || this.isWreck()) {
            return super.interact(player, hand);
        }
        this.openMenu(player);
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public boolean hasMenu() {
        return true;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory, @NotNull Player player) {
        return player.isSpectator() ? null : new Go12Menu(id, inventory, this.getId());
    }

    /** Its one slot takes batteries only (anything that holds FE). */
    @Override
    public boolean canPlaceItem(int slot, @NotNull ItemStack stack) {
        return super.canPlaceItem(slot, stack) && stack.getCapability(ForgeCapabilities.ENERGY).isPresent();
    }

    // --- radar -------------------------------------------------------------------------------------------------

    @Override
    public void baseTick() {
        super.baseTick();
        if (!(this.level() instanceof ServerLevel level)) {
            if (isRunning() != this.clientRunning) {
                this.clientRunning = isRunning();
                // a man-portable set: a small, higher-pitched motor
                MotorSounds.antenna(this.clientRunning, this::position, 0.25F, 1.6F, () -> !this.isRemoved() && isRunning());
            }
            return;
        }
        if (this.pendingEnergy >= 0) {
            this.setEnergy(this.pendingEnergy);
            this.pendingEnergy = -1;
        }
        boolean running = isOn() && !this.isWreck() && this.getEnergy() >= ENERGY_COST;
        this.entityData.set(RUNNING, running);
        if (!running) return;
        this.consumeEnergy(ENERGY_COST);
        Player player = this.owner == null ? null : level.getPlayerByUUID(this.owner);
        if (player == null) return;
        double range = UltimaRatioConfig.GO12_RANGE.get();
        double yRot = (this.tickCount % CYCLE_TICKS) * (360.0 / CYCLE_TICKS);
        // a ground surveillance radar: it sees people about as far as vehicles
        MobileRadar.scan(level, player, this.position().add(0, 1.6, 0), range, range, yRot, "vehicle_" + this.getId(),
                RealisticRadar.GROUND);
    }

    // --- picked up / destroyed: the item keeps its energy and switch, the battery comes back --------------------

    private ItemStack deployer() {
        ItemStack stack = new ItemStack(ModBlocks.GO12_ITEM.get());
        stack.getOrCreateTag().putInt(TAG_ENERGY, this.getEnergy());
        stack.getOrCreateTag().putBoolean(TAG_ON, isOn());
        return stack;
    }

    @Override
    public @NotNull List<ItemStack> getRetrieveItems() {
        List<ItemStack> list = new ArrayList<>();
        list.add(deployer());
        ItemStack battery = this.getItems().get(0);
        if (!battery.isEmpty()) list.add(battery.copy());
        return list;
    }

    @Override
    public void destroy() {
        if (this.level() instanceof ServerLevel level) {
            for (ItemStack stack : getRetrieveItems()) {
                ItemEntity item = new ItemEntity(level, this.getX(), this.getY() + 1, this.getZ(), stack);
                item.setPickUpDelay(10);
                level.addFreshEntity(item);
            }
            this.clearContent();
        }
        super.destroy();
        this.discard();
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ModBlocks.GO12_ITEM.get());
    }

    // --- data --------------------------------------------------------------------------------------------------

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ON, false);
        this.entityData.define(RUNNING, false);
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("RadarOn", isOn());
        if (this.owner != null) compound.putUUID("RadarOwner", this.owner);
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        this.entityData.set(ON, compound.getBoolean("RadarOn"));
        this.owner = compound.hasUUID("RadarOwner") ? compound.getUUID("RadarOwner") : null;
    }
}
