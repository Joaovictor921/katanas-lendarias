package com.katanaslendarias.net;

import com.katanaslendarias.item.Theme;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class KLNetwork {
    private KLNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(FxPayload.TYPE, FxPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> com.katanaslendarias.client.fx.FxClient.spawn(payload)));
        registrar.playToClient(UltPayloads.Sync.TYPE, UltPayloads.Sync.CODEC,
            (payload, context) -> context.enqueueWork(() -> com.katanaslendarias.client.KLHud.sync(payload.charge(), payload.aim())));
        registrar.playToClient(UltPayloads.FugaCue.TYPE, UltPayloads.FugaCue.CODEC,
            (payload, context) -> context.enqueueWork(() -> com.katanaslendarias.client.FugaVoice.cue(payload.stage(), payload.entity())));
        registrar.playToClient(PowerPayloads.Cooldown.TYPE, PowerPayloads.Cooldown.CODEC,
            (payload, context) -> context.enqueueWork(() -> com.katanaslendarias.client.KLHud.cooldown(payload.slot(), payload.left(), payload.total())));
        registrar.playToClient(SamuraiPayload.TYPE, SamuraiPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> com.katanaslendarias.client.SamuraiClient.receive(payload)));
        registrar.playToServer(PowerPayloads.Request.TYPE, PowerPayloads.Request.CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                    if (payload.slot() >= 3 && payload.slot() < 7) {
                        com.katanaslendarias.combat.ArmorPowers.use(sp, payload.slot() - 3);
                    } else {
                        com.katanaslendarias.combat.KLPowers.use(sp, payload.slot());
                    }
                }
            }));
        registrar.playToServer(UltPayloads.Request.TYPE, UltPayloads.Request.CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof net.minecraft.server.level.ServerPlayer sp) {
                    com.katanaslendarias.combat.KLUltimates.tryUltimate(sp, payload.target());
                }
            }));
    }

    public static void fx(ServerLevel level, int kind, Vec3 pos, Vec3 vec, float a, float b, Theme theme, int life) {
        fx(level, kind, pos, vec, a, b, theme.palette(), life);
    }

    /** palette: 0-3 katana themes, 4 white, 5 black, 6 fire, 7 night sky */
    public static void fx(ServerLevel level, int kind, Vec3 pos, Vec3 vec, float a, float b, int palette, int life) {
        PacketDistributor.sendToPlayersNear(level, null, pos.x, pos.y, pos.z, 256.0, new FxPayload(kind, pos, vec, a, b, palette, life));
    }

    public static void cine(net.minecraft.server.level.ServerPlayer p, int stage, Vec3 pos, float a, Theme theme, int life) {
        PacketDistributor.sendToPlayer(p, new FxPayload(FxPayload.CINE, pos, Vec3.ZERO, a, stage, theme.ordinal(), life));
    }
}
