package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.client.FighterRadarClient;
import com.nokosse.ultimaratio.entity.FighterRadar;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/** The tracks a radar holds (fighter, radar vehicle, radar block), for the screen of whoever works it. */
public record FighterRadarContactsMessage(List<FighterRadar.Contact> contacts) {
    public static void encode(FighterRadarContactsMessage message, FriendlyByteBuf buf) {
        buf.writeCollection(message.contacts, (b, c) -> {
            b.writeVarInt(c.id());
            b.writeByte(c.kind());
            b.writeFloat(c.x());
            b.writeFloat(c.y());
            b.writeFloat(c.z());
            b.writeVarInt(c.type());
        });
    }

    public static FighterRadarContactsMessage decode(FriendlyByteBuf buf) {
        return new FighterRadarContactsMessage(buf.readList(b ->
                new FighterRadar.Contact(b.readVarInt(), b.readByte(), b.readFloat(), b.readFloat(), b.readFloat(), 0, b.readVarInt())));
    }

    public static void handle(FighterRadarContactsMessage message, Supplier<NetworkEvent.Context> context) {
        NetworkEvent.Context ctx = context.get();
        ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> FighterRadarClient.setContacts(message.contacts)));
        ctx.setPacketHandled(true);
    }
}
