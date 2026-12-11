package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.combat.KLAnimations;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Development-only visual test: runs only when the JVM is started with -Dkatanaslendarias.autotest=true
 * (the "testClient" Gradle run). Equips each katana, spawns dummies, plays the moves and saves screenshots.
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID, value = Dist.CLIENT)
public final class DevAutoTest {
    private static final boolean ENABLED = Boolean.getBoolean("katanaslendarias.autotest");
    private static final List<Step> STEPS = new ArrayList<>();
    private static int tick = -1;
    private static int next;

    private record Step(int at, Runnable action) {
    }

    private DevAutoTest() {
    }

    private static void at(int t, Runnable r) {
        STEPS.add(new Step(t, r));
    }

    private static void cmd(String c) {
        Minecraft.getInstance().player.connection.sendCommand(c);
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, "kl_" + name + ".png", mc.getMainRenderTarget(), msg -> {
        });
    }

    private static void play(Supplier<AnimationManager.AnimationAccessor<?>> anim) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(sp, ServerPlayerPatch.class);
            if (patch != null) {
                patch.playAnimationSynchronized((AnimationManager.AnimationAccessor) anim.get(), 0.0F);
            }
        });
    }

    private static void camera(CameraType type) {
        Minecraft.getInstance().options.setCameraType(type);
    }

    private static void dummies() {
        cmd("kill @e[type=!player]");
        cmd("summon zombie ^ ^ ^6 {NoAI:1b,PersistenceRequired:1b}");
        cmd("summon zombie ^2.5 ^ ^7 {NoAI:1b,PersistenceRequired:1b}");
        cmd("summon zombie ^-2.5 ^ ^7 {NoAI:1b,PersistenceRequired:1b}");
        cmd("summon husk ^1 ^ ^10 {NoAI:1b,PersistenceRequired:1b}");
        cmd("summon husk ^-1 ^ ^10 {NoAI:1b,PersistenceRequired:1b}");
    }

    private static void build() {
        at(10, () -> {
            cmd("gamemode creative");
            cmd("time set 6000");
            cmd("weather clear");
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("tp @s ~ ~ ~ 0 0");
            Minecraft.getInstance().options.hideGui = true;
        });
        at(20, () -> {
            LocalPlayerPatch patch = EpicFightCapabilities.getEntityPatch(Minecraft.getInstance().player, LocalPlayerPatch.class);
            if (patch != null) {
                patch.toEpicFightMode(true);
            }
        });
        int t = 30;
        String[] katanas = {"aurum_katana", "crimson_katana", "storm_katana", "void_katana"};
        int[][] shots = {
            {30, 62, 84, 120, 180, 220, 246, 265, 281, 310, 340, 364, 390, 414, 426, 452, 462, 476, 500},
            {20, 60, 90, 120, 161, 168},
            {16, 32, 50, 70, 95, 105, 110, 124},
            {16, 32, 60, 100, 146, 150, 162}};
        int[] lengths = {540, 186, 164, 186};
        for (int ki = 0; ki < katanas.length; ki++) {
            String k = katanas[ki];
            final int base = t;
            at(base, () -> {
                cmd("item replace entity @s weapon.mainhand with katanaslendarias:" + k);
                cmd("tp @s ~ ~ ~ 0 0");
                dummies();
                camera(CameraType.THIRD_PERSON_BACK);
            });
            at(base + 15, () -> {
                Minecraft mc = Minecraft.getInstance();
                MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> com.katanaslendarias.combat.KLUltimates.tryUltimate(server.getPlayerList().getPlayer(mc.player.getUUID())));
            });
            for (int sh : shots[ki]) {
                at(base + 15 + sh, () -> shot(k + "_ult_" + String.format("%03d", sh)));
            }
            t = base + 15 + lengths[ki] + 20;
        }
        at(t + 10, () -> Minecraft.getInstance().stop());
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        if (!ENABLED) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
            return;
        }
        if (tick < 0) {
            build();
            STEPS.sort((a, b) -> Integer.compare(a.at, b.at));
        }
        tick++;
        while (next < STEPS.size() && STEPS.get(next).at <= tick) {
            try {
                STEPS.get(next).action.run();
            } catch (Throwable e) {
                KatanasLendarias.LOGGER.error("autotest step failed", e);
            }
            next++;
        }
    }
}
