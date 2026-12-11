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
            Minecraft.getInstance().options.hideGui = false;
        });
        at(20, () -> {
            LocalPlayerPatch patch = EpicFightCapabilities.getEntityPatch(Minecraft.getInstance().player, LocalPlayerPatch.class);
            if (patch != null) {
                patch.toEpicFightMode(true);
            }
        });
        int t = 30;
        at(25, () -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
                boolean book = sp.getInventory().items.stream().anyMatch(i -> i.is(net.minecraft.world.item.Items.WRITTEN_BOOK));
                var rm = server.getRecipeManager();
                KatanasLendarias.LOGGER.info("KLTEST book={} vanguardOre={} astral={} vanilla={}", book,
                    rm.byKey(KatanasLendarias.id("aurum_katana_vanguard")).isPresent(),
                    rm.byKey(KatanasLendarias.id("aurum_katana_astral_forging")).isPresent(),
                    rm.byKey(KatanasLendarias.id("aurum_katana")).isPresent());
            });
        });
        String[] katanas = {"frost_katana", "inferno_katana", "silent_katana"};
        for (String k : katanas) {
            final int base = t;
            at(base, () -> {
                cmd("item replace entity @s weapon.mainhand with katanaslendarias:" + k);
                cmd("tp @s ~ ~ ~ 0 0");
                dummies();
                camera(CameraType.THIRD_PERSON_BACK);
            });
            int[][] plan = {{15, 1}, {45, 2}};
            for (int[] st : plan) {
                final int slot = st[1];
                at(base + st[0], () -> {
                    Minecraft mc = Minecraft.getInstance();
                    MinecraftServer server = mc.getSingleplayerServer();
                    server.execute(() -> com.katanaslendarias.combat.KLPowers.use(server.getPlayerList().getPlayer(mc.player.getUUID()), slot));
                });
                at(base + st[0] + 12, () -> shot(k + "_power" + slot));
            }
            at(base + 66, () -> {
                Minecraft mc = Minecraft.getInstance();
                mc.player.setYRot(70);
                mc.level.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, mc.player.getBoundingBox().inflate(20))
                    .stream().min(java.util.Comparator.comparingDouble(e -> -e.distanceToSqr(mc.player))).ifPresent(e -> KLHud.lockOn(e.getId()));
            });
            at(base + 76, () -> shot(k + "_lock"));
            at(base + 80, KLHud::fireLocked);
            int[] shots = k.startsWith("silent") ? new int[]{60, 200, 400, 490, 505, 540} : new int[]{30, 70, 110, 140, 150, 165, 185};
            for (int sh : shots) {
                at(base + 80 + sh, () -> shot(k + "_ult_" + String.format("%03d", sh)));
            }
            t = base + 80 + (k.startsWith("silent") ? 600 : 230);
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
