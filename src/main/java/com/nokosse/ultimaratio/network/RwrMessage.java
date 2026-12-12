package com.nokosse.ultimaratio.network;

import com.nokosse.ultimaratio.client.RwrClient;
import com.nokosse.ultimaratio.entity.Rwr;
import net.minecraft.network.FriendlyByteBuf;

import java.util.List;

/**
 * The radars lighting up the aircraft this player rides (Rwr), for its RWR scope and beep, and the ground radars
 * transmitting within reach, the only ones an anti-radiation missile can be aimed at.
 */
public record RwrMessage(List<Rwr.Emitter> emitters, List<Rwr.Ground> grounds) {
    public static void encode(RwrMessage message, FriendlyByteBuf buf) {
        buf.writeCollection(message.emitters, (b, e) -> {
            b.writeInt(e.key());
            b.writeByte(e.kind());
            b.writeFloat(e.x());
            b.writeFloat(e.z());
        });
        buf.writeCollection(message.grounds, (b, g) -> {
            b.writeUtf(g.source());
            b.writeComponent(g.name());
            b.writeFloat(g.x());
            b.writeFloat(g.y());
            b.writeFloat(g.z());
        });
    }

    public static RwrMessage decode(FriendlyByteBuf buf) {
        return new RwrMessage(buf.readList(b -> new Rwr.Emitter(b.readInt(), b.readByte(), b.readFloat(), b.readFloat())),
                buf.readList(b -> new Rwr.Ground(b.readUtf(), b.readComponent(), b.readFloat(), b.readFloat(), b.readFloat())));
    }

    public static void handle(RwrMessage message) {
        RwrClient.setEmitters(message.emitters, message.grounds);
    }
}
