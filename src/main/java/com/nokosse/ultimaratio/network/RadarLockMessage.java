package com.nokosse.ultimaratio.network;

import com.atsuishio.superbwarfare.inventory.menu.AbstractVehicleContainerMenu;
import com.nokosse.ultimaratio.block.entity.Gf300BlockEntity;
import com.nokosse.ultimaratio.entity.RadarVehicleEntity;
import com.nokosse.ultimaratio.inventory.Gf300Menu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * The lock button beside a ground radar's picture: {@code target} the entity to follow, -1 to turn again. The radar is
 * the one whose screen the player has open (block or truck), or the truck they ride.
 */
public record RadarLockMessage(int target) {
    public static void encode(RadarLockMessage message, FriendlyByteBuf buf) {
        buf.writeVarInt(message.target);
    }

    public static RadarLockMessage decode(FriendlyByteBuf buf) {
        return new RadarLockMessage(buf.readVarInt());
    }

    public static void handle(RadarLockMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            int target = Math.max(-1, message.target);
            if (player.containerMenu instanceof Gf300Menu menu) {
                if (menu.pos() != null && player.level().getBlockEntity(menu.pos()) instanceof Gf300BlockEntity radar) {
                    radar.lock(target);
                }
            } else if (player.containerMenu instanceof AbstractVehicleContainerMenu menu
                    && menu.getVehicle() instanceof RadarVehicleEntity truck) {
                truck.lock(target);
            } else if (player.getVehicle() instanceof RadarVehicleEntity truck) {
                truck.lock(target);
            }
        });
        ctx.setPacketHandled(true);
    }
}
