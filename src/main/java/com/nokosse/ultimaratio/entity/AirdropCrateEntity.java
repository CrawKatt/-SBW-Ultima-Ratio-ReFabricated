package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.init.ModSounds;
import com.nokosse.ultimaratio.init.ModEntities;
import com.atsuishio.superbwarfare.tools.OBB;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.jetbrains.annotations.NotNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A400M airdrop: a chest under an SBW parachute. It lands with an SBW vehicle impact sound, leaves its parachute on the
 * ground and stays as a chest: right click opens what was dropped. Emptied, or broken (10 HP), it cracks apart like a
 * door and goes away (broken, what is left spills on the ground).
 */
public class AirdropCrateEntity extends Entity {
    /** Free fall out of the ramp before the canopy opens. */
    public static final int CANOPY_OPENS = 10;
    /** Under canopy: ~4 m/s down, the plane's forward speed bled off quickly. */
    private static final double DESCENT = -0.2, DRAG = 0.9;
    private static final int MAX_FALL = 20 * 60 * 5;
    private static final float MAX_HEALTH = 10F, ANVIL_DAMAGE = 8F;
    /** The model's box, in blocks (see AirdropCrateRenderer): 32 x 37 x 32 px. */
    private static final double HALF_WIDTH = 1, HALF_HEIGHT = 37 / 32D;
    private static final EntityDataAccessor<Boolean> LANDED =
            SynchedEntityData.defineId(AirdropCrateEntity.class, EntityDataSerializers.BOOLEAN);

    /** The chest's contents: up to 9 dropped stacks, shown in a 3-row chest. */
    private final SimpleContainer items = new SimpleContainer(27) {
        @Override
        public boolean stillValid(@NotNull Player player) {
            return AirdropCrateEntity.this.isAlive() && player.distanceToSqr(AirdropCrateEntity.this) < 64;
        }
    };
    private final Set<UUID> crushed = new HashSet<>();
    private ItemStack parachute = ItemStack.EMPTY;
    private float health = MAX_HEALTH;

    public AirdropCrateEntity(EntityType<? extends AirdropCrateEntity> type, Level level) {
        super(type, level);
    }

    public AirdropCrateEntity(Level level, double x, double y, double z, List<ItemStack> cargo, ItemStack parachute) {
        this(ModEntities.AIRDROP_CRATE.get(), level);
        this.setPos(x, y, z);
        cargo.forEach(this.items::addItem);
        this.parachute = parachute;
    }

    public boolean isLanded() {
        return this.entityData.get(LANDED);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 v = this.getDeltaMovement();
        if (this.isLanded()) {
            v = new Vec3(0, (v.y - 0.04) * 0.98, 0); // sits where it landed, still falls if the ground goes
        } else if (this.tickCount < CANOPY_OPENS) {
            v = v.add(0, -0.08, 0);
        } else {
            v = new Vec3(v.x * DRAG, Math.max(v.y - 0.04, DESCENT), v.z * DRAG);
        }
        this.setDeltaMovement(v);
        this.move(MoverType.SELF, v);

        this.pushOutOfCrate();
        if (this.level().isClientSide) {
            return;
        }
        if (!this.isLanded()) {
            this.crushBelow();
        }
        if (this.tickCount == CANOPY_OPENS) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.PARACHUTE_OPEN.get(), SoundSource.NEUTRAL, 1F, 1F);
        }
        if (!this.isLanded() && (this.onGround() || this.isInWater() || this.isInLava() || this.horizontalCollision || this.tickCount > MAX_FALL)) {
            this.land();
        }
        if (this.isLanded() && this.items.isEmpty()) {
            this.crack(); // taken empty
        }
    }

    /** The crate's real hitbox: a box turned with its yaw (the model is turned by -yaw, see AirdropCrateRenderer). */
    public OBB obb() {
        return new OBB(new Vector3d(this.getX(), this.getY() + HALF_HEIGHT, this.getZ()), new Vector3d(HALF_WIDTH, HALF_HEIGHT, HALF_WIDTH),
                new Quaterniond().rotateY(Math.toRadians(-this.getYRot())), OBB.Part.BODY);
    }

    /** Landed, the crate is solid: whoever drives their own movement (a player on their client, a mob on the server) is
     * pushed out of the turned box, and stands on it if it comes out on top. */
    private void pushOutOfCrate() {
        if (!this.isLanded()) {
            return;
        }
        OBB obb = this.obb();
        for (LivingEntity e : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(0.5))) {
            if (!e.isControlledByLocalInstance() || e.isSpectator()) {
                continue;
            }
            Vector3d mtv = OBB.computeObbAabbMtv(obb, e.getBoundingBox()); // how far the box would have to move: the entity goes the other way
            if (mtv == null) {
                continue;
            }
            e.setPos(e.getX() - mtv.x, e.getY() - mtv.y, e.getZ() - mtv.z);
            if (mtv.y < 0) {
                e.setOnGround(true);
                e.fallDistance = 0;
                Vec3 m = e.getDeltaMovement();
                if (m.y < 0) {
                    e.setDeltaMovement(m.x, 0, m.z);
                }
            }
        }
    }

    /** Falling on someone hurts like an anvil dropped from 5 blocks: ceil(5 - 1) * 2 = 8, once per crate and entity. */
    private void crushBelow() {
        OBB obb = this.obb();
        for (LivingEntity e : this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox())) {
            if (!this.crushed.contains(e.getUUID()) && OBB.isColliding(obb, e.getBoundingBox())) {
                this.crushed.add(e.getUUID());
                e.hurt(this.damageSources().anvil(this), ANVIL_DAMAGE);
            }
        }
    }

    /** Landed: the box around the turned crate; falling: the plain one. */
    @Override
    protected @NotNull AABB makeBoundingBox() {
        return this.isLanded() ? OBB.getWorldAABB(this.obb()) : super.makeBoundingBox();
    }

    @Override
    public void onSyncedDataUpdated(@NotNull EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (LANDED.equals(key)) {
            this.setBoundingBox(this.makeBoundingBox());
        }
    }

    private void land() {
        this.entityData.set(LANDED, true);
        this.setDeltaMovement(Vec3.ZERO);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.VEHICLE_STRIKE.get(), SoundSource.NEUTRAL, 1F, 1F);
        if (!this.parachute.isEmpty()) {
            Containers.dropItemStack(this.level(), this.getX() + 0.8, this.getY() + 0.5, this.getZ(), this.parachute);
            this.parachute = ItemStack.EMPTY;
        }
    }

    /** Door-crack sound and chest particles, then gone. */
    private void crack() {
        BlockPos pos = this.blockPosition();
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.NEUTRAL, 1F, 1F);
        this.level().levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(Blocks.CHEST.defaultBlockState()));
        this.discard();
    }

    @Override
    public @NotNull InteractionResult interact(@NotNull Player player, @NotNull InteractionHand hand) {
        if (!this.isLanded()) {
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide) {
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, this.items),
                    this.getDisplayName()));
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public boolean hurt(@NotNull DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) {
            return false;
        }
        this.health -= amount;
        this.markHurt();
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 1F, 1F);
        if (this.health <= 0) {
            Containers.dropContents(this.level(), this.blockPosition(), this.items);
            if (!this.parachute.isEmpty()) {
                Containers.dropItemStack(this.level(), this.getX(), this.getY(), this.getZ(), this.parachute);
            }
            this.crack();
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(LANDED, false);
    }

    @Override
    protected void readAdditionalSaveData(@NotNull CompoundTag tag) {
        this.items.fromTag(tag.getList("Items", Tag.TAG_COMPOUND));
        // crates saved before they stayed: their cargo list (parachute included) goes in the chest
        for (Tag t : tag.getList("Cargo", Tag.TAG_COMPOUND)) {
            this.items.addItem(ItemStack.of((CompoundTag) t));
        }
        this.parachute = ItemStack.of(tag.getCompound("Parachute"));
        this.health = tag.contains("Health") ? tag.getFloat("Health") : MAX_HEALTH;
        this.entityData.set(LANDED, tag.getBoolean("Landed"));
    }

    @Override
    protected void addAdditionalSaveData(@NotNull CompoundTag tag) {
        tag.put("Items", this.items.createTag());
        tag.put("Parachute", this.parachute.save(new CompoundTag()));
        tag.putFloat("Health", this.health);
        tag.putBoolean("Landed", this.isLanded());
    }

    @Override
    public @NotNull Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
