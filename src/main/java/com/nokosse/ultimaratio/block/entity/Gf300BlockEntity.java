package com.nokosse.ultimaratio.block.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import com.nokosse.ultimaratio.entity.RadarSky;
import com.atsuishio.superbwarfare.block.entity.FuMO25BlockEntity;
import com.atsuishio.superbwarfare.block.entity.FuMO25BlockEntity.FuncType;
import com.atsuishio.superbwarfare.init.ModSounds;
import com.atsuishio.superbwarfare.network.dataslot.ContainerEnergyData;
import com.atsuishio.superbwarfare.tools.RadarScanner;
import com.atsuishio.superbwarfare.tools.SeekTool;
import com.github.mcmodderanchor.simplebedrockmodel.v2.common.model.runtime.BakedModelInstance;
import com.nokosse.ultimaratio.block.Gf300Block;
import com.nokosse.ultimaratio.client.MotorSounds;
import com.nokosse.ultimaratio.entity.RadarTracks;
import com.nokosse.ultimaratio.inventory.Gf300Menu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The GF300's logic, modelled on FuMO25BlockEntity (energy, mode, rotation, scan through RadarScanner). The controller
 * holds the state; the other ground cells only pass energy on to it.
 */
public class Gf300BlockEntity extends BlockEntity implements MenuProvider {
    // turn time, cost, range: Gf300Block's figures (GF300: 5 s a turn, gf300Range); 150 degree sector for both
    private static final double SWEEP_ANGLE = 150.0;

    private final EnergyStorage energy = new EnergyStorage(FuMO25BlockEntity.MAX_ENERGY);
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energy);

    private FuncType funcType = FuncType.NORMAL;
    private boolean powered;
    /** The on/off button of its screen (saved; on by default, as before the button). */
    private boolean enabled = true;
    private final RadarTracks tracks = new RadarTracks();
    private int tick;
    /** Entity id the antenna is locked on (it stops turning and follows it), -1: none. Synced, not saved: ids change on reload. */
    private int lockTarget = -1;
    /** Where the locked target is, synced 4 times a second: the antenna follows it past the client's render distance. */
    private Vec3 lockPos = Vec3.ZERO;
    /** Server: open sky above the antenna (RadarSky), checked once a second. */
    private boolean sky = true;
    private @Nullable UUID ownerUUID;

    /** Client: the antenna's turn from the block's FACING (degrees, clockwise), this tick and last. */
    private float antennaDeg, antennaDegO;
    private MotorSounds.Antenna antennaSound;

    // client render state
    public @Nullable BakedModelInstance modelInstance;

    private final ContainerEnergyData dataAccess = new ContainerEnergyData() {
        @Override
        public long get(int index) {
            return switch (index) {
                case 0 -> energy.getEnergyStored();
                case 1 -> funcType.ordinal();
                case 2 -> powered ? 1L : 0L;
                case 3 -> tick;
                default -> 0L;
            };
        }

        @Override
        public void set(int index, long value) {
            switch (index) {
                case 0 -> energy.receiveEnergy((int) value, false);
                case 1 -> funcType = FuncType.values()[(int) value];
                case 2 -> powered = value == 1L;
                case 3 -> tick = (int) value;
                default -> {
                }
            }
        }

        @Override
        public int getCount() {
            return FuMO25BlockEntity.MAX_DATA_COUNT;
        }
    };

    public Gf300BlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private Gf300Block radar() {
        return (Gf300Block) this.getBlockState().getBlock();
    }

    public int cycleTicks() {
        return radar().cycleTicks * (funcType == FuncType.WIDER ? radar().wideSlowdown : 1);
    }

    public float degreesPerTick() {
        return 360f / cycleTicks();
    }

    public @Nullable UUID getOwnerUUID() {
        return ownerUUID;
    }

    public void setOwnerUUID(@Nullable UUID uuid) {
        this.ownerUUID = uuid;
        this.setChanged();
    }

    public int getTick() {
        return tick;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void toggle() {
        this.enabled = !this.enabled;
        this.sync();
    }

    public int lockTarget() {
        return lockTarget;
    }

    /** Scan centre: half a block above the template's top. */
    public Vec3 scanCenter() {
        BlockPos pos = this.worldPosition;
        return new Vec3(pos.getX() + 0.5, pos.getY() + radar().sizeY + 0.5, pos.getZ() + 0.5);
    }

    public double range() {
        return (isWider() ? 2 : 1) * radar().range.get();
    }

    /** Lock on {@code id} (RadarLockMessage) if the radar runs and the target is in range; -1 unlocks. */
    public void lock(int id) {
        // a client may name any entity id: only one the scope shows, or the lock would reveal what the radar never saw
        if (id >= 0 && (!this.powered || !(this.level instanceof ServerLevel level) || !this.tracks.holds(id)
                || RadarTracks.lockable(level, id, scanCenter(), range()) == null)) {
            return;
        }
        this.lockTarget = id;
        this.sync();
    }

    /** Server: the locked target while the radar runs and it is alive and in range; the lock drops otherwise. */
    private @Nullable Entity lockedEntity(ServerLevel level) {
        if (this.lockTarget < 0) return null;
        Entity e = this.powered ? RadarTracks.lockable(level, this.lockTarget, scanCenter(), range()) : null;
        if (e == null) {
            this.lockTarget = -1;
            this.sync();
        } else if (level.getGameTime() % 5 == 0) {
            this.lockPos = e.position();
            this.sync();
        }
        return e;
    }

    public boolean hasSky() {
        return sky;
    }

    public Gf300Block radarBlock() {
        return radar();
    }

    public boolean isWider() {
        return funcType == FuncType.WIDER;
    }

    // --- client ------------------------------------------------------------------------------------------------

    /**
     * The antenna turns while the block is POWERED (GF300, GM400, Giraffe 1X); locked, it slews toward the target at its
     * turning speed and stops on it. Its motor sound follows the speed.
     */
    public static void clientTick(Level level, BlockPos pos, BlockState state, Gf300BlockEntity be) {
        float speed = be.degreesPerTick(), step = 0F;
        if (state.getValue(Gf300Block.POWERED)) {
            step = speed;
            Entity loaded = be.lockTarget < 0 ? null : level.getEntity(be.lockTarget);
            // beyond render distance the client has no entity: the server's synced position
            Vec3 target = be.lockTarget < 0 ? null : loaded != null ? loaded.position() : be.lockPos;
            if (target != null) {
                Vec3 to = target.subtract(be.scanCenter());
                float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
                float want = Mth.wrapDegrees(yaw - state.getValue(Gf300Block.FACING).toYRot());
                // eased, not snapped: the target's position comes 4 times a second
                step = Mth.clamp(com.nokosse.ultimaratio.entity.RadarVehicleEntity.LOCK_EASE * Mth.wrapDegrees(want - be.antennaDeg), -speed, speed);
            }
        }
        be.antennaDeg = Mth.wrapDegrees(be.antennaDeg + step);
        be.antennaDegO = be.antennaDeg - step;
        if (be.antennaSound == null) {
            Vec3 center = Vec3.atCenterOf(pos);
            be.antennaSound = new MotorSounds.Antenna(() -> center, 0.8F, 0.8F, () -> !be.isRemoved());
        }
        be.antennaSound.tick(step, speed);
    }

    /** Client: the antenna's turn for the renderer (YN, degrees). */
    public float antennaDeg(float partialTick) {
        return Mth.lerp(partialTick, this.antennaDegO, this.antennaDeg);
    }

    // --- server ------------------------------------------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, Gf300BlockEntity be) {
        int stored = be.energy.getEnergyStored();
        boolean on = state.getValue(Gf300Block.POWERED);

        if (level instanceof ServerLevel serverLevel && level.getGameTime() % 20 == 0) {
            be.sky = RadarSky.clear(level, be.scanCenter());
        }
        if (on) {
            // locked: the antenna stops turning (it points at the target, Gf300BlockEntityRenderer)
            if (!(level instanceof ServerLevel serverLevel) || be.lockedEntity(serverLevel) == null) be.tick++;
            be.sync();
        }

        int cycle = be.cycleTicks();
        // the wider mode costs what it costs the FuMO-25: 4 x the default
        int cost = be.radar().energyCost * (be.funcType == FuncType.WIDER
                ? FuMO25BlockEntity.MAX_ENERGY_COST / FuMO25BlockEntity.DEFAULT_ENERGY_COST : 1);

        if (stored < cost || !be.enabled || !be.sky) {
            if (on) {
                level.setBlockAndUpdate(pos, state.setValue(Gf300Block.POWERED, false));
                level.playSound(null, pos, ModSounds.RADAR_SEARCH_END.get(), SoundSource.BLOCKS, 1f, 1f);
                be.powered = false;
                setChanged(level, pos, state);
            }
        } else if (!on) {
            if (stored >= FuMO25BlockEntity.DEFAULT_MIN_ENERGY) {
                level.setBlockAndUpdate(pos, state.setValue(Gf300Block.POWERED, true));
                level.playSound(null, pos, ModSounds.RADAR_SEARCH_START.get(), SoundSource.BLOCKS, 1f, 1f);
                be.powered = true;
                setChanged(level, pos, state);
            }
        } else {
            be.energy.extractEnergy(cost, false);
            if (be.tick == cycle) {
                level.playSound(null, pos, ModSounds.RADAR_SEARCH_IDLE.get(), SoundSource.BLOCKS, 1f, 1f);
            }
            if (be.tick % 100 == 0) be.setGlowEffect();

            if (be.ownerUUID != null && level instanceof ServerLevel serverLevel) {
                Player owner = level.getPlayerByUUID(be.ownerUUID);
                if (owner != null) scanEntities(serverLevel, pos, be, owner);
            }
        }
        if (level instanceof ServerLevel serverLevel) {
            if (!be.powered) be.tracks.clear();
            // the scope of whoever has this radar's screen open
            be.tracks.send(serverLevel, cycle, serverLevel.players().stream()
                    .filter(p -> p.containerMenu instanceof Gf300Menu menu && menu.isFor(pos)).toList());
        }

        while (be.tick > cycle) be.tick -= cycle;
        while (be.tick <= 0) be.tick += cycle;
    }

    private void setGlowEffect() {
        if (this.funcType != FuncType.GLOW || this.level == null) return;
        SeekTool.getEntitiesWithinRange(this.worldPosition, this.level, FuMO25BlockEntity.GLOW_RANGE).forEach(e -> {
            if (e instanceof LivingEntity living) {
                living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 110, 0, true, false));
            }
        });
    }

    private static void scanEntities(ServerLevel level, BlockPos pos, Gf300BlockEntity be, Player player) {
        boolean wider = be.funcType == FuncType.WIDER;
        Gf300Block radar = be.radar();
        // half a block above the template's top
        Vec3 center = be.scanCenter();
        Entity locked = be.lockedEntity(level);
        double azimuth = locked != null ? RadarTracks.scanYaw(center, locked.position()) : be.tick * be.degreesPerTick();
        String sourceId = "block_" + pos.getX() + "_" + pos.getY() + "_" + pos.getZ();

        var vehicles = new RadarScanner.RadarConfig(player, center, (wider ? 2 : 1) * radar.range.get(), SWEEP_ANGLE, azimuth, 0.0,
                RadarScanner.SearchType.VEHICLES, null, null, true, true, sourceId, true);
        RadarScanner.INSTANCE.sendRadarConfig(vehicles, level);
        var seen = radar.kind.filter(level, RadarScanner.INSTANCE.scan(level, vehicles));
        seen.sendToClients(player, level, vehicles.getShareWithTeammates());
        be.tracks.add(level, seen);

        var living = new RadarScanner.RadarConfig(player, center, (wider ? 96 : 128) * radar.livingMult, SWEEP_ANGLE, azimuth, 0.0,
                RadarScanner.SearchType.LIVING, null, null, true, true, sourceId, true);
        seen = radar.kind.filter(level, RadarScanner.INSTANCE.scan(level, living));
        seen.sendToClients(player, level, living.getShareWithTeammates());
        be.tracks.add(level, seen);
    }

    public void sync() {
        if (this.level == null || this.level.isClientSide) return;
        this.setChanged();
        this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
    }

    // --- menu --------------------------------------------------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.empty();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        if (this.level == null) return null;
        return new Gf300Menu(id, inventory, ContainerLevelAccess.create(this.level, this.worldPosition), dataAccess);
    }

    // --- energy: the whole ground layer passes it on to the controller ----------------------------------------

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap != ForgeCapabilities.ENERGY) return super.getCapability(cap, side);
        BlockState state = this.getBlockState();
        if (Gf300Block.isController(state)) return energyCap.cast();
        if (this.level != null && state.getBlock() instanceof Gf300Block
                && this.level.getBlockEntity(Gf300Block.controllerPos(this.worldPosition, state)) instanceof Gf300BlockEntity ctrl) {
            return ctrl.energyCap.cast();
        }
        return LazyOptional.empty();
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        this.energyCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        this.energyCap = LazyOptional.of(() -> energy);
    }

    // --- NBT / sync --------------------------------------------------------------------------------------------

    @Override
    public void load(@NotNull CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Energy")) this.energy.deserializeNBT(tag.get("Energy"));
        this.funcType = FuncType.values()[Math.max(0, Math.min(tag.getInt("Type"), FuncType.values().length - 1))];
        this.powered = tag.getBoolean("Powered");
        this.enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
        this.tick = tag.getInt("Tick");
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        // only in the update tag: from disk, no lock
        this.lockTarget = tag.contains("UrLock") ? tag.getInt("UrLock") : -1;
        this.lockPos = new Vec3(tag.getDouble("UrLockX"), tag.getDouble("UrLockY"), tag.getDouble("UrLockZ"));
    }

    @Override
    protected void saveAdditional(@NotNull CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Energy", this.energy.serializeNBT());
        tag.putInt("Type", this.funcType.ordinal());
        tag.putBoolean("Powered", this.powered);
        tag.putBoolean("Enabled", this.enabled);
        tag.putInt("Tick", this.tick);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
    }

    @Override
    public @NotNull CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        this.saveAdditional(tag);
        tag.putInt("UrLock", this.lockTarget);
        tag.putDouble("UrLockX", this.lockPos.x);
        tag.putDouble("UrLockY", this.lockPos.y);
        tag.putDouble("UrLockZ", this.lockPos.z);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The model reaches far past the controller cell: without this it vanishes as soon as that cell leaves the screen. */
    @Override
    public @NotNull AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(8);
    }
}
