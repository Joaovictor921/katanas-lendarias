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
    private static String current = "";
    private static boolean wasFilm;
    private static int after = -5;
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

    private static int idxOf(String k) {
        return java.util.Arrays.asList(System.getProperty("kl.katanas", "lunar").split(",")).indexOf(k.replace("_katana", ""));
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
            cmd("gamemode survival");
            cmd("effect give @s minecraft:saturation 9999 10 true");
            cmd("effect give @s minecraft:resistance infinite 4 true");
            cmd("time set 6000");
            cmd("weather clear");
            cmd("gamerule doDaylightCycle false");
            cmd("gamerule doMobSpawning false");
            cmd("spreadplayers 3000 3000 0 1 false @s");
            cmd("effect give @s minecraft:fire_resistance 9999 0 true");
            Minecraft.getInstance().options.hideGui = false;
        });
        at(20, () -> {
            LocalPlayerPatch patch = EpicFightCapabilities.getEntityPatch(Minecraft.getInstance().player, LocalPlayerPatch.class);
            if (patch != null) {
                patch.toEpicFightMode(true);
            }
        });
        int t = 90;
        at(25, () -> {
            Minecraft mc = Minecraft.getInstance();
            MinecraftServer server = mc.getSingleplayerServer();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
                boolean book = sp.getInventory().items.stream().anyMatch(i -> i.is(net.minecraft.world.item.Items.WRITTEN_BOOK));
                var rm = server.getRecipeManager();
                KatanasLendarias.LOGGER.info("KLTEST book={} t1vanguard={} t3astral={} core={} vanillaHidden={}", book,
                    rm.byKey(KatanasLendarias.id("storm_katana_vanguard")).isPresent(),
                    rm.byKey(KatanasLendarias.id("legendary_core")).isPresent(),
                    rm.byKey(KatanasLendarias.id("aurum_katana_astral_forging")).isPresent(),
                    rm.byKey(KatanasLendarias.id("aurum_katana")).isPresent());
            });
        });
        String[] katanas = System.getProperty("kl.katanas", "lunar").split(",");
        for (int i = 0; i < katanas.length; i++) {
            katanas[i] += "_katana";
        }
        int idx = 0;
        for (String k : katanas) {
            final int base = t;
            final int spot = 20000 + (int) (System.currentTimeMillis() / 1000 % 5000) * 40 + (idx++) * 400;
            String dim = System.getProperty("kl.dimension", "");
double ring = idxOf(k) * Math.PI / 4 + 0.4;
            String at = dim.isEmpty() ? spot + " " + spot : (int) (640 * Math.cos(ring)) + " " + (int) (640 * Math.sin(ring));
            at(base - 30, () -> cmd("execute in " + (dim.isEmpty() ? "minecraft:overworld" : dim) + " run spreadplayers " + at + " 0 50 false @s"));
            if (k.equals(katanas[0])) {
                // control pictures: the same place without any effect
                at(base + 2, () -> shot("control_ground"));
                at(base + 3, () -> cmd("tp @s ~ ~70 ~ 0 50"));
                at(base + 8, () -> shot("control_down"));
                at(base + 9, () -> cmd("tp @s ~ ~ ~ 0 5"));
                at(base + 12, () -> shot("control_far"));
                at(base + 13, () -> cmd("spreadplayers ~ ~ 0 10 false @s"));
            }
            final String item = k.contains("#") ? k.substring(0, k.indexOf('#')) : k;
            at(base, () -> {
                cmd("item replace entity @s weapon.mainhand with katanaslendarias:" + item);
                cmd("tp @s ~ ~ ~ 0 0");
                cmd("clear @s minecraft:written_book");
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
            final com.katanaslendarias.item.Theme theme = com.katanaslendarias.item.Theme.valueOf(item.replace("_katana", "").toUpperCase(java.util.Locale.ROOT));
            at(base + 58, () -> {
                if (com.katanaslendarias.combat.KLAnimations.INNATE.containsKey(theme)) {
                    play(() -> com.katanaslendarias.combat.KLAnimations.INNATE.get(theme));
                }
            });
            at(base + 68, () -> shot(k + "_innate_a"));
            at(base + 84, () -> shot(k + "_innate_b"));
            at(base + 90, DevAutoTest::dummies);
            at(base + 100, () -> {
                Minecraft mc = Minecraft.getInstance();
                MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> {
                    ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
                    com.katanaslendarias.combat.KLUltimates.setCharge(sp, 100);
                    com.katanaslendarias.combat.KLUltimates.tryUltimate(sp);
                });
            });
            for (int up = 150; up < 330; up += 5) {
                at(base + up, () -> Minecraft.getInstance().player.setXRot(-22));
            }
            at(base + 200, () -> {
                Minecraft mc = Minecraft.getInstance();
                MinecraftServer server = mc.getSingleplayerServer();
                server.execute(() -> KatanasLendarias.LOGGER.info("KLTEST dragons={}", server.overworld().getEntities(net.minecraft.world.entity.EntityType.ENDER_DRAGON, e -> true).size()));
            });
            for (int lg : new int[]{340}) {
                at(base + lg, () -> {
                    Minecraft mc = Minecraft.getInstance();
                    MinecraftServer server = mc.getSingleplayerServer();
                    server.execute(() -> {
                        ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
                        KatanasLendarias.LOGGER.info("KLTEST {} t+{} fugaPhase={} y={}", k, lg,
                            com.katanaslendarias.compat.GodWandPresence.loaded() ? com.katanaslendarias.compat.GodWandCompat.fugaPhase(sp) : -9, sp.getY());
                    });
                });
            }
            at(base + 132, () -> KatanasLendarias.LOGGER.info("KLTEST {} aiming={} y={}", k, KLHud.aiming(), Minecraft.getInstance().player.getY()));
            at(base + 100, () -> current = k.replace("#", "_"));
            at(base + 145, KLHud::release);
            if (com.katanaslendarias.compat.GodWandPresence.loaded()) {
                for (int sh = 180; sh < 900; sh += 50) {
                    final int n = sh;
                    at(base + sh, () -> shot(k + "_gw_" + n));
                }
            }
            at(base + 440, () -> KatanasLendarias.LOGGER.info("KLTEST {} landed hp={} y={}", k, Minecraft.getInstance().player.getHealth(), Minecraft.getInstance().player.getY()));
            t = base + (item.startsWith("aurum") || item.startsWith("atomic") || item.startsWith("purple") ? 740 : 470);
            if (com.katanaslendarias.compat.GodWandPresence.loaded()) {
                t = base + 960;
            }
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
        if (com.katanaslendarias.client.fx.CineCamera.active()) {
            int[] c = com.katanaslendarias.client.fx.CineCamera.clock();
            int f = c[1];
            if (c[2] < 0 && (c[0] == 12 || c[0] == f * 35 / 100 || c[0] == f * 55 / 100 || c[0] == f * 80 / 100 || c[0] == f - 8)
                || c[2] == 2 || c[2] == 12 || c[2] == 32 || c[2] == 60 || c[2] == 95) {
                KatanasLendarias.LOGGER.info("KLTEST {} fps={} film={}/{}", current, mc.getFps(), c[0], c[2]);
                shot(current + (c[2] < 0 ? "_a" : "_b") + String.format("%03d", c[2] < 0 ? c[0] : c[2]));
            }
            wasFilm = true;
        } else if (wasFilm) {
            wasFilm = false;
            after = tick + 25;
        }
        if (tick == after) {
            shot(current + "_c");
        }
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
