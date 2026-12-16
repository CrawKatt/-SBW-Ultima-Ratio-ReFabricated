package com.nokosse.ultimaratio.entity;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.entity.vehicle.base.VehicleEntity;
import com.atsuishio.superbwarfare.entity.vehicle.utils.VehicleVecUtils;
import com.atsuishio.superbwarfare.event.ClientMouseHandler;
import com.nokosse.ultimaratio.UltimaRatioConfig;
import com.nokosse.ultimaratio.init.ModGameRules;
import com.nokosse.ultimaratio.inventory.Vsr700Menu;
import com.nokosse.ultimaratio.event.VsrRemote;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector4d;

import java.util.Comparator;
import java.util.UUID;

/**
 * Airbus VSR700: an SBW helicopter that nobody can board, flown from a Ground Control Station. While the operator
 * flies, both sides treat them as the pilot in seat 0 (getFirstPassenger / getSeatIndex) without them
 * riding it, so SBW's own helicopter engine, controls, camera and HUD all apply unchanged.
 */
public class Vsr700Entity extends VehicleEntity {
    /** Keeps the drone's own chunks ticking when nobody flies it (expires after 60 ticks without a refresh). */
    private static final TicketType<ChunkPos> DRONE_TICKET =
            TicketType.create("ultimaratio_drone", Comparator.comparingLong(ChunkPos::toLong), 60);
    /** Client only: the local operator and the VSR700 they fly, set by VsrClientEvents. */
    @Nullable
    public static volatile Entity clientPilot;
    @Nullable
    public static volatile Vsr700Entity clientPiloted;
    /** Client only: set while the local player's model renders, so it is drawn standing like a normal player. */
    public static boolean clientRenderingPilotBody;
    /** Client only: >0 while the level ticks a riding entity, which must see its real vehicle (ClientLevelMixin). */
    public static int clientTickingPassenger;
    /** Max distance between the operator and the drone: the link is lost beyond it. */
    public double maxRange() {
        return 2500.0;
    }

    /** Client HUD: the picture starts to break up here, and the distance reads red from warnRange. */
    public double jamRange() {
        return maxRange() - 200.0;
    }

    public double warnRange() {
        return maxRange() - 100.0;
    }

    /** Operator the drone is linked to (saved). */
    @Nullable
    private UUID controller;
    /** First operator who linked it (saved): kept when the link is cut, so a teamless drone cannot be taken by someone else. */
    @Nullable
    private UUID owner;
    /** Name of the last operator's team (saved): an unlinked or offline-operated drone keeps its side. */
    @Nullable
    private String lastTeam;
    /** Server only: true during tick() while the drone hovers with nobody at the controls, see getFirstPassenger. */
    private boolean hoverStandIn;
    /** Server only: the operator while they fly it from a GCS, see VsrRemote. */
    @Nullable
    private ServerPlayer operator;

    /** The operator's camera (ReaperAimMessage), server side: the Hellfire rides it (Agm65Mixin). */
    @Nullable
    private Vec3 aimFrom;
    @Nullable
    private Vec3 aimDir;
    private long aimTime;

    public Vsr700Entity(EntityType<? extends Vsr700Entity> type, Level level) {
        super(type, level);
    }

    public void setAim(Vec3 from, Vec3 dir) {
        aimFrom = from;
        aimDir = dir;
        aimTime = level().getGameTime();
    }

    /** Where the operator's camera is and looks, null once they stopped sending it (left the controls). */
    @Nullable
    public Vec3[] aim() {
        return aimDir == null || level().getGameTime() - aimTime > 10 ? null : new Vec3[]{aimFrom, aimDir};
    }

    @Nullable
    public UUID getController() {
        return controller;
    }

    public void setOperator(@Nullable ServerPlayer operator) {
        if (this.operator != null && operator == null) {
            // Hands off the controls
            processInput((short) 0);
            mouseInput(0, 0);
        }
        this.operator = operator;
    }

    /** The sensor ball's pitch pivot and how far its lens sits in front of it (vehicle axes, blocks): where the zoomed camera is. */
    protected Vec3 lensPivot() {
        return new Vec3(0, 0.731, 1.45);
    }

    protected double lensReach() {
        return 0.219;
    }

    /**
     * The zoomed sensor camera sits on the lens (the "view" bone) and follows the ball: in front of the pitch pivot,
     * along the camera direction relative to the drone (SBW's nacelle angles, zero outside the nacelle).
     */
    @Override
    public @Nullable Vec3 getViewPos(@NotNull Entity entity, float partialTicks) {
        if (!level().isClientSide || entity != clientPilot || !isLaserSelected(entity)) {
            return super.getViewPos(entity, partialTicks);
        }
        double yaw = Math.toRadians(-ClientMouseHandler.nacelleCameraYaw);
        double pitch = Math.toRadians(ClientMouseHandler.nacelleCameraPitch);
        Vec3 pivot = lensPivot();
        Vector4d p = VehicleVecUtils.transformPosition(getTransformFromString("Vehicle", partialTicks),
                pivot.x - Math.sin(yaw) * Math.cos(pitch) * lensReach(),
                pivot.y - Math.sin(pitch) * lensReach(),
                pivot.z + Math.cos(yaw) * Math.cos(pitch) * lensReach());
        return new Vec3(p.x, p.y, p.z);
    }

    /** The remote pilot on this side, if someone is flying. */
    @Nullable
    public Entity getPilot() {
        if (level().isClientSide) {
            return clientPiloted == this ? clientPilot : null;
        }
        return operator != null && !operator.isRemoved() ? operator : null;
    }

    @Override
    public @Nullable Entity getFirstPassenger() {
        Entity pilot = getPilot();
        if (pilot == null && hoverStandIn) {
            return this;
        }
        return pilot != null ? pilot : super.getFirstPassenger();
    }

    @Override
    public @Nullable Entity getNthEntity(int index) {
        Entity pilot = getPilot();
        return index == 0 && pilot != null ? pilot : super.getNthEntity(index);
    }

    @Override
    public int getSeatIndex(@Nullable Entity entity) {
        return entity != null && entity == getPilot() ? 0 : super.getSeatIndex(entity);
    }

    /** Unmanned: nobody boards it, the pilot seat only exists for the remote operator's camera. */
    @Override
    protected boolean canAddPassenger(@NotNull Entity passenger) {
        return false;
    }

    /** True while the pilot's selected weapon is the laser (the one that only gives a free camera). */
    public boolean isLaserSelected(Entity pilot) {
        GunData data = getGunData(pilot);
        return data != null && data.get(GunProp.USE_NACELLE_CAMERA);
    }

    /** True while the pilot's selected weapon is the laser designator: it only locks on a click (VsrClientEvents). */
    public boolean isLaserDesignatorSelected(Entity pilot) {
        GunData data = getGunData(pilot);
        return data != null && "weapon.ultimaratio.vsr_laser".equals(data.get(GunProp.NAME));
    }

    private static boolean online(ServerLevel server, @Nullable UUID player) {
        return player != null && server.getServer().getPlayerList().getPlayer(player) != null;
    }

    /** Taken over from a GCS (VsrRemote). */
    public void setController(UUID controller) {
        this.controller = controller;
        if (owner == null) {
            owner = controller;
        }
    }

    /** Cuts the operator's link (crash, signal lost, out of range): the controller is cleared and told why. */
    public void disconnectOperator(@Nullable Component message) {
        if (level().isClientSide || controller == null) {
            return;
        }
        ServerPlayer player = level().getServer() == null ? null : level().getServer().getPlayerList().getPlayer(controller);
        controller = null;
        if (player != null && message != null) {
            player.displayClientMessage(message.copy().withStyle(ChatFormatting.RED), true);
        }
    }

    /** Stowed, killed or despawned (not merely unloaded): the link is cut. */
    @Override
    public void remove(@NotNull RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy()) {
            disconnectOperator(Component.translatable("tips.ultimaratio.vsr.removed"));
        }
        super.remove(reason);
    }

    @Override
    public void destroy() {
        disconnectOperator(Component.translatable("tips.ultimaratio.vsr.destroyed"));
        super.destroy();
    }

    @Override
    public void tick() {
        if (level() instanceof ServerLevel server && tickCount == 1 && owner == null && controller == null) {
            // shortcut: SBW's container deploys with no player, so the one who cracked it open (nearest, within reach)
            // owns it; an old never-flown drone goes to whoever is near when it loads. Upgrade if SBW passes the opener.
            Player opener = server.getNearestPlayer(this, 8);
            if (opener != null && !opener.isSpectator()) {
                owner = opener.getUUID();
            }
        }
        // a loitering drone keeps its chunks only while its operator or owner is online: no lag machine left behind
        if (level() instanceof ServerLevel server && tickCount % 5 == 0 && !isWreck() && UltimaRatioConfig.DRONE_CHUNK_LOADING.get()
                && server.getGameRules().getBoolean(ModGameRules.DRONE_CHUNK_LOADING)
                && (online(server, controller) || online(server, owner))) {
            // every 5 ticks: a loitering Reaper crosses a couple of chunks per second; radius 3 keeps its chunk and the ring around it ticking
            ChunkPos here = chunkPosition();
            server.getChunkSource().addRegionTicket(DRONE_TICKET, here, 3, here);
        }
        // SBW's helicopter engine only runs its hover logic for a pilot. Operator gone with the hover on: it sees
        // a pilot touching nothing (the drone itself stands in), so it behaves exactly as with a hands-off pilot.
        hoverStandIn = !level().isClientSide && getPilot() == null && getHoverMode() && getEngineStartOver()
                && !isWreck() && !onGround();
        if (controller != null) {
            // SBW forgets the last driver after 10 s without a passenger, right before it syncs the entity to its
            // team and lets radars classify it: the drone flickered neutral/hidden on the tactical map
            setNoPassengerTime(0);
            setLastDriverUUID(controller.toString());
        }
        try {
            super.tick();
        } finally {
            hoverStandIn = false;
        }
        if (level().isClientSide) {
            return;
        }
        if (controller != null && (isWreck() || getHealth() <= 0)) {
            disconnectOperator(Component.translatable("tips.ultimaratio.vsr.destroyed"));
        }
        // SBW's JSON radar scans for the last driver and stops without one: set while the drone is linked and
        // alive (SBW alone would forget it after 10 s without a real passenger), cleared for a wreck or unlinked drone
        setLastDriverUUID(controller != null ? controller.toString() : "undefined");
    }

    /**
     * A linked drone's last driver is always its controller: SBW overwrites it inside baseTick (the pilot, or the
     * hover stand-in, i.e. the drone itself), between its radar scan and its sync to the team, which then sees it as foreign.
     */
    @Override
    public void setLastDriverUUID(@NotNull String uuid) {
        super.setLastDriverUUID(controller != null ? controller.toString() : uuid);
    }

    /** The drone fights for the operator's team: IFF, radars and seekers of their side treat it as friendly. */
    @Override
    public @Nullable Team getTeam() {
        Entity pilot = getPilot();
        if (pilot == null && controller != null) {
            pilot = level().getPlayerByUUID(controller);
        }
        if (pilot != null && pilot.getTeam() != null) {
            lastTeam = pilot.getTeam().getName();
            return pilot.getTeam();
        }
        Team own = super.getTeam();
        return own != null || lastTeam == null ? own : level().getScoreboard().getPlayerTeam(lastTeam);
    }

    /**
     * Flying a drone is reserved to its operator and to the operator's scoreboard team. A drone with no known team
     * belongs to its controller alone (servers whose sides are not scoreboard teams), then to its owner once the link
     * is cut; only a never-flown drone is free to take.
     */
    public boolean canBeOperatedBy(Player player) {
        if (player.getUUID().equals(controller)) {
            return true;
        }
        Team side = getTeam();
        if (side == null) {
            return controller == null && (owner == null || owner.equals(player.getUUID()));
        }
        return side.isAlliedTo(player.getTeam());
    }

    @Override
    public boolean hasMenu() {
        return true;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory, @NotNull Player player) {
        return player.isSpectator() ? null : newMenu(id, inventory);
    }

    /** The VSR700's single cell menu; a drone with more to load opens SBW's own. */
    protected AbstractContainerMenu newMenu(int id, Inventory inventory) {
        return new Vsr700Menu(id, inventory, getId());
    }

    /** Usable magazine cells: the VSR700's menu is SBW's one-row "Mini" one, the other cells stay locked. */
    protected int magazineSlots() {
        return 1;
    }

    @Override
    public boolean canPlaceItem(int slot, @NotNull ItemStack stack) {
        return slot < magazineSlots() && super.canPlaceItem(slot, stack);
    }

    /** The VSR700 this entity is flying right now (either side), so seekers never target their own drone. */
    @Nullable
    public static Vsr700Entity flownBy(@Nullable Entity pilot) {
        if (pilot == null) {
            return null;
        }
        if (pilot.level().isClientSide) {
            return pilot == clientPilot ? clientPiloted : null;
        }
        return pilot instanceof ServerPlayer player ? VsrRemote.flying(player) : null;
    }

    @Override
    public void addAdditionalSaveData(@NotNull CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        if (controller != null) {
            compound.putUUID("VsrController", controller);
        }
        if (owner != null) {
            compound.putUUID("VsrOwner", owner);
        }
        if (lastTeam != null) {
            compound.putString("VsrTeam", lastTeam);
        }
    }

    @Override
    public void readAdditionalSaveData(@NotNull CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        controller = compound.hasUUID("VsrController") ? compound.getUUID("VsrController") : null;
        owner = compound.hasUUID("VsrOwner") ? compound.getUUID("VsrOwner") : controller;
        lastTeam = compound.contains("VsrTeam") ? compound.getString("VsrTeam") : null;
    }
}
