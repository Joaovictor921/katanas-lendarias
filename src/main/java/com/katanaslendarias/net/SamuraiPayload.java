package com.katanaslendarias.net;

import com.katanaslendarias.KatanasLendarias;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** server -> clients that see the player: katana carried at the hip (-1 none), blade drawn or sheathed, armour set whose flight is running (-1 none) with its time and ceiling */
public record SamuraiPayload(int entity, int katana, boolean drawn, int flight, int ticks, float ceiling) implements CustomPacketPayload {
    public static final Type<SamuraiPayload> TYPE = new Type<>(KatanasLendarias.id("samurai"));
    public static final StreamCodec<ByteBuf, SamuraiPayload> CODEC = StreamCodec.of((b, p) -> {
        b.writeInt(p.entity);
        b.writeByte(p.katana);
        b.writeBoolean(p.drawn);
        b.writeByte(p.flight);
        b.writeShort(p.ticks);
        b.writeFloat(p.ceiling);
    }, b -> new SamuraiPayload(b.readInt(), b.readByte(), b.readBoolean(), b.readByte(), b.readShort(), b.readFloat()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
