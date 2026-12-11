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
    public record Sync(float charge, int aim) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(KatanasLendarias.id("ult_sync"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Sync::charge, ByteBufCodecs.VAR_INT, Sync::aim, Sync::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** server -> nearby clients: God Wand Fuga chant started (stage 0) or the arrow was released (stage 1) */
    public record FugaCue(int stage, int entity) implements CustomPacketPayload {
        public static final Type<FugaCue> TYPE = new Type<>(KatanasLendarias.id("fuga_cue"));
        public static final StreamCodec<ByteBuf, FugaCue> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, FugaCue::stage, ByteBufCodecs.VAR_INT, FugaCue::entity, FugaCue::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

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
