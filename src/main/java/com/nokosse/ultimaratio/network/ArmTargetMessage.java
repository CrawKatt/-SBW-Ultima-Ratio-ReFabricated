package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.entity.Rwr;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** The ground emitter the player aims their next anti-radiation missile at (sourceId; empty: none). */
public record ArmTargetMessage(String source) {
    public static void encode(ArmTargetMessage message, FriendlyByteBuf buf) {
        buf.writeUtf(message.source, 64);
    }

    public static ArmTargetMessage decode(FriendlyByteBuf buf) {
        return new ArmTargetMessage(buf.readUtf(64));
    }

    public static void handle(ArmTargetMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> {
            if (ctx.getSender() != null) {
                Rwr.chooseArmTarget(ctx.getSender(), message.source);
            }
        });
        ctx.setPacketHandled(true);
    }
}
