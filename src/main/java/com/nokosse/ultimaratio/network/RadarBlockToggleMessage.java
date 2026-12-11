package com.nokosse.ultimaratio.network;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import com.nokosse.ultimaratio.block.entity.Gf300BlockEntity;
import com.nokosse.ultimaratio.inventory.Gf300Menu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** The on/off button under a GF300, GM400 or Giraffe 1X screen, from a player who has that screen open. */
public record RadarBlockToggleMessage(BlockPos pos) {
    public static void encode(RadarBlockToggleMessage message, FriendlyByteBuf buf) {
        buf.writeBlockPos(message.pos);
    }

    public static RadarBlockToggleMessage decode(FriendlyByteBuf buf) {
        return new RadarBlockToggleMessage(buf.readBlockPos());
    }

    public static void handle(RadarBlockToggleMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null && player.containerMenu instanceof Gf300Menu menu && menu.isFor(message.pos)
                    && player.level().getBlockEntity(message.pos) instanceof Gf300BlockEntity radar) {
                radar.toggle();
                if (radar.isEnabled() && !radar.hasSky()) {
                    player.displayClientMessage(Component.translatable("tips.ultimaratio.radar.no_sky")
                            .withStyle(ChatFormatting.RED), true);
                }
            }
        });
        ctx.setPacketHandled(true);
    }
}
