package com.katanaslendarias.net;

import com.katanaslendarias.KatanasLendarias;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class UltPayloads {
    private UltPayloads() {
    }

    /** server -> client: current ultimate charge (0..100) */
    public record Sync(float charge) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(KatanasLendarias.id("ult_sync"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = ByteBufCodecs.FLOAT.map(Sync::new, Sync::charge);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** client -> server: the ultimate key was pressed */
    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(KatanasLendarias.id("ult_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
