package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.client.fx.FxClient;
import com.katanaslendarias.net.FxPayload;
import com.katanaslendarias.registry.KLEntities;
import com.katanaslendarias.registry.KLParticles;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = KatanasLendarias.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class KLClient {
    private KLClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(KLEntities.FALLING_BLADE.get(), FallingBladeRenderer::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        // No vanilla/Epic particle is created: the hit becomes our own impact effect.
        event.registerSpecial(KLParticles.HIT.get(), (type, level, x, y, z, theme, yaw, unused) -> {
            float r = (float) yaw * Mth.DEG_TO_RAD;
            Vec3 fwd = new Vec3(-Mth.sin(r), 0, Mth.cos(r));
            FxClient.spawn(new FxPayload(FxPayload.HIT, new Vec3(x, y, z), fwd, 1.0F, 0, (int) theme, 7));
            return null;
        });
    }
}
