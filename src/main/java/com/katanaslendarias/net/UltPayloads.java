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
    /** client -> server: start the ultimate; target is the locked-on entity id or -1 */
    public record Request(int target) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(KatanasLendarias.id("ult_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = ByteBufCodecs.VAR_INT.map(Request::new, Request::target);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
