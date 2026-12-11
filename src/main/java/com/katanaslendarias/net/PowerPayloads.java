package com.katanaslendarias.net;

import com.katanaslendarias.KatanasLendarias;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public final class PowerPayloads {
    private PowerPayloads() {
    }

    /** client -> server: use dash (0) or a minor power (1, 2) */
    public record Request(int slot) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(KatanasLendarias.id("power_request"));
        public static final StreamCodec<ByteBuf, Request> CODEC = ByteBufCodecs.VAR_INT.map(Request::new, Request::slot);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** server -> client: a cooldown started */
    public record Cooldown(int slot, int left, int total) implements CustomPacketPayload {
        public static final Type<Cooldown> TYPE = new Type<>(KatanasLendarias.id("power_cooldown"));
        public static final StreamCodec<ByteBuf, Cooldown> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Cooldown::slot, ByteBufCodecs.VAR_INT, Cooldown::left, ByteBufCodecs.VAR_INT, Cooldown::total, Cooldown::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
