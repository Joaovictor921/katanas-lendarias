package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * God Wand drops the drawn-arrow effect of a player who is not holding its wand after one second; while a katana
 * draws the Fuga we keep telling its renderer the cast is still alive, so the charge and the explosion are drawn.
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID, value = Dist.CLIENT)
public final class FugaVoice {
    private static int caster = -1;
    private static int ticks = -1;
    private static java.lang.reflect.Field received;
    private static boolean noRenderer;

    private FugaVoice() {
    }

    /** stage 0: the draw started; stage 1: the arrow was released */
    public static void cue(int stage, int entityId) {
        if (stage == 0) {
            caster = entityId;
            ticks = 0;
        } else {
            ticks = -1;
        }
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (ticks < 0 || noRenderer || mc.level == null) {
            return;
        }
        if (++ticks > 20 * 40) {
            ticks = -1;
            return;
        }
        try {
            if (received == null) {
                received = Class.forName("net.godwand.client.FugaRenderer").getDeclaredField("RECEIVED");
                received.setAccessible(true);
            }
            ((java.util.Map<Integer, Long>) received.get(null)).put(caster, mc.level.getGameTime());
        } catch (ReflectiveOperationException | RuntimeException ex) {
            noRenderer = true;
        }
    }
}
