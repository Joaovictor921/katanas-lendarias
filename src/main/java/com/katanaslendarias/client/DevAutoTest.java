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
            Minecraft.getInstance().options.pauseOnLostFocus = false;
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
        String sets = System.getProperty("kl.sets", "");
        if (sets.equals("photo")) {
            photos(t);
            return;
        }
        if (!sets.isEmpty()) {
            samurai(t, sets.split(","));
            return;
        }
        if (Boolean.getBoolean("kl.photo")) {
            at(15, () -> Minecraft.getInstance().getWindow().setWindowed(1920, 1080));
        }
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
            final String[] times = System.getProperty("kl.times", "").split(",");
            final int no = idx - 1;
            at(base, () -> {
                if (!times[0].isEmpty()) {
                    // the sky moves like in a normal world
                    cmd("time set " + times[no % times.length]);
                    cmd("gamerule doDaylightCycle true");
                }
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

    private static void server(java.util.function.Consumer<ServerPlayer> r) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> r.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    /** camera at `deg` around the player (0 = in front), looking at height `look` */
    private static void cam(double deg, double dist, double height, double look, double side) {
        com.katanaslendarias.client.fx.CineCamera.photo = () -> {
            Minecraft mc = Minecraft.getInstance();
            float pt = mc.getTimer().getGameTimeDeltaPartialTick(true);
            var base = mc.player.getPosition(pt);
            double a = Math.toRadians(deg);
            var at = base.add(Math.sin(a) * dist, height, Math.cos(a) * dist);
            var d = base.add(Math.cos(a) * side, look, -Math.sin(a) * side).subtract(at);
            float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90), pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            return new com.katanaslendarias.client.fx.CineCamera.View(at, yaw, pitch, 0);
        };
    }

    private static void wear(String set) {
        for (String[] q : new String[][] {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) {
            cmd("item replace entity @s armor." + q[0] + " with katanaslendarias:" + set + "_" + q[1]);
        }
    }

    /** a flat open spot of the given biome */
    private static void scenery(net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome> biome) {
        server(sp -> {
            var l = sp.server.overworld();
            var hit = l.findClosestBiome3d(b -> b.is(biome), sp.blockPosition(), 6400, 32, 64);
            var c = hit == null ? sp.blockPosition() : hit.getFirst();
            int best = 999, bx = c.getX(), bz = c.getZ();
            for (int dx = -112; dx <= 112; dx += 8) {
                for (int dz = -112; dz <= 112; dz += 8) {
                    int x = c.getX() + dx, z = c.getZ() + dz, lo = 999, hi = -999, trees = 0;
                    for (int i = -9; i <= 9; i += 3) {
                        for (int k = -9; k <= 9; k += 3) {
                            l.getChunk((x + i) >> 4, (z + k) >> 4);
                            int top = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x + i, z + k), solid = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + i, z + k);
                            trees += top > solid ? 4 : 0;
                            lo = Math.min(lo, solid);
                            hi = Math.max(hi, solid);
                        }
                    }
                    int far = 0;
                    for (int q = 0; q < 24; q++) {
                        int fx = x + (int) (Math.cos(q * 0.2618) * 26), fz = z + (int) (Math.sin(q * 0.2618) * 26);
                        l.getChunk(fx >> 4, fz >> 4);
                        far += l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, fx, fz) > l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, fx, fz) ? 1 : 0;
                    }
                    int score = (hi - lo) * 3 + trees + Math.max(0, 10 - far) * 3 + (l.getFluidState(new net.minecraft.core.BlockPos(x, lo - 1, z)).isEmpty() ? 0 : 60);
                    if (score < best) {
                        best = score;
                        bx = x;
                        bz = z;
                    }
                }
            }
            for (int x = bx - 26; x <= bx + 26; x++) {
                for (int z = bz - 26; z <= bz + 26; z++) {
                    int y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    for (int k = 2; k >= 0; k--) {
                        var bp = new net.minecraft.core.BlockPos(x, y + k, z);
                        if (l.getBlockState(bp).is(net.minecraft.tags.BlockTags.REPLACEABLE) && !l.getBlockState(bp).is(net.minecraft.world.level.block.Blocks.PINK_PETALS)) {
                            l.setBlock(bp, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
            KatanasLendarias.LOGGER.info("KLTEST scenery {} score {} at {} {}", biome.location(), best, bx, bz);
            sp.teleportTo(l, bx + 0.5, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), bz + 0.5, 0, 0);
        });
    }

    private static void power(int i) {
        server(sp -> com.katanaslendarias.combat.ArmorPowers.use(sp, i));
    }

    private static void burst(int from, int step, int n, String name) {
        for (int i = 0; i < n; i++) {
            final int k = i;
            at(from + i * step, () -> shot("photo_" + name + "_" + k));
        }
    }

    private static void photos(int t) {
        at(t - 60, () -> {
            Minecraft.getInstance().getWindow().setWindowed(1920, 1080);
            cmd("gamerule sendCommandFeedback false");
            cmd("gamerule mobGriefing false");
            cmd("time set 2600");
            Minecraft.getInstance().options.fov().set(50);
        });
        at(t - 40, () -> scenery(net.minecraft.world.level.biome.Biomes.CHERRY_GROVE));
        t += 420;
        at(t - 20, () -> {
            cmd("kill @e[type=!player]");
            cmd("item replace entity @s weapon.mainhand with katanaslendarias:lunar_katana");
            Minecraft.getInstance().options.hideGui = true;
            Minecraft.getInstance().gui.getChat().clearMessages(true);
            camera(CameraType.THIRD_PERSON_BACK);
            wear("shogun");
            cam(24, 3.4, 1.1, 1.25, 0);
        });
        burst(t + 30, 10, 2, "shogun_portrait");
        at(t + 52, () -> cam(-62, 3.6, 1.3, 1.1, 0));
        burst(t + 60, 10, 1, "sheathed_side");
        at(t + 70, () -> {
            cam(35, 4.2, 1.0, 1.1, 0);
            play(() -> KLAnimations.IAI);
        });
        burst(t + 74, 1, 9, "iai");
        at(t + 100, () -> cam(-28, 3.6, 1.2, 1.1, 0));
        burst(t + 172, 4, 16, "noto");
        t += 250;
        // every armour side by side
        at(t, () -> {
            String[] sets = {"tsubame", "kiri", "kame", "tengu", "shogun", "oni", "kitsune", "ryujin", "tsukuyomi"};
            server(sp -> {
                for (int i = 0; i < 9; i++) {
                    var a = new net.minecraft.world.entity.decoration.ArmorStand(net.minecraft.world.entity.EntityType.ARMOR_STAND, sp.level());
                    double x = sp.getX() + (4 - i) * 1.75, z = sp.getZ() + Math.abs(i - 4) * -0.35;
                    a.setPos(x, sp.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, net.minecraft.util.Mth.floor(x), net.minecraft.util.Mth.floor(z)), z);
                    a.setYRot((i - 4) * -4);
                    a.setNoBasePlate(true);
                    a.setShowArms(true);
                    var set = com.katanaslendarias.armor.ArmorSet.valueOf(sets[i].toUpperCase(java.util.Locale.ROOT));
                    for (var ty : new net.minecraft.world.item.ArmorItem.Type[] {net.minecraft.world.item.ArmorItem.Type.HELMET, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, net.minecraft.world.item.ArmorItem.Type.LEGGINGS, net.minecraft.world.item.ArmorItem.Type.BOOTS}) {
                        a.setItemSlot(ty.getSlot(), com.katanaslendarias.registry.KLArmor.piece(set, ty));
                    }
                    a.setRightArmPose(new net.minecraft.core.Rotations(-8, 0, 8));
                    a.setLeftArmPose(new net.minecraft.core.Rotations(-8, 0, -8));
                    sp.level().addFreshEntity(a);
                }
                sp.teleportTo(sp.serverLevel(), sp.getX(), sp.getY(), sp.getZ() - 14, 0, 0);
            });
        });
        at(t + 5, () -> {
            Minecraft mc = Minecraft.getInstance();
            var eye = mc.player.position();
            com.katanaslendarias.client.fx.CineCamera.photo = () -> new com.katanaslendarias.client.fx.CineCamera.View(new net.minecraft.world.phys.Vec3(eye.x, eye.y + 1.9, eye.z + 14 + 7.6), 180, 5, 0);
        });
        burst(t + 25, 10, 2, "armors_lineup");
        at(t + 46, () -> {
            cmd("kill @e[type=armor_stand]");
            cmd("tp @s ~ ~ ~14 0 0");
        });
        t += 60;
        Object[][] powers = {{"ryujin", 0, 200, 6.5, 2.2, 1.6}, {"tengu", 0, 160, 5.5, 1.6, 1.4}, {"tsubame", 0, 155, 5.0, 1.5, 1.4}, {"tengu", 0, 30, 6.0, 0.8, 1.5}, {"kitsune", 2, 20, 8.0, 2.2, 1.0}, {"tsukuyomi", 2, 25, 9.0, 4.0, 0.8}, {"kame", 0, 25, 5.0, 1.5, 1.0}, {"kitsune", 1, 28, 6.0, 1.6, 1.6}, {"shogun", 0, 150, 12.0, 3.0, 3.6},
            {"ryujin", 2, 160, 14.0, 2.5, 4.5}, {"tsukuyomi", 1, 30, 8.0, 3.4, 0.9}, {"oni", 0, 60, 13.0, 2.6, 2.0}, {"ryujin", 1, 70, 12.0, 2.4, 1.6}, {"shogun", 3, 150, 16.0, 4.0, 5.0}};
        for (Object[] p : powers) {
            final String set = (String) p[0];
            final int i = (Integer) p[1];
            at(t, () -> {
                cmd("kill @e[type=!player]");
                cmd("tp @s ~ ~ ~ 0 " + (set.equals("shogun") && i == 3 ? 18 : 4));
                wear(set);
                cam((Integer) p[2], (Double) p[3], (Double) p[4], (Double) p[5], 0);
            });
            at(t + 25, () -> power(i));
            burst(t + 31, 4, 11, set + i);
            at(t + 80, () -> Minecraft.getInstance().player.setDeltaMovement(0, 0, 0));
            t += 340;
        }
        at(t, () -> Minecraft.getInstance().stop());
    }

    private static int arenas;

    /** a clean grass platform in the open air */
    private static void arena() {
        if (arenas == 0) {
            arenas = 100000 + (int) (System.currentTimeMillis() / 1000 % 5000) * 16;
        }
        int x = arenas;
        server(sp -> {
            var l = sp.server.overworld();
            for (int cx = -2; cx <= 2; cx++) {
                for (int cz = -2; cz <= 3; cz++) {
                    l.getChunk((x >> 4) + cx, (x >> 4) + cz);
                }
            }
            for (int dx = -18; dx <= 18; dx++) {
                for (int dz = -18; dz <= 36; dz++) {
                    for (int y = 150; y < 156; y++) {
                        l.setBlock(new net.minecraft.core.BlockPos(x + dx, y, x + dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
                    }
                    for (int y = 144; y < 150; y++) {
                        l.setBlock(new net.minecraft.core.BlockPos(x + dx, y, x + dz), (y == 149 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState(), 2);
                    }
                }
            }
            sp.teleportTo(l, x + 0.5, 150, x + 0.5, 0, 8);
        });
    }

    /** scabbard, stances and every armour: -Psets=katana,tsubame,... */
    private static void samurai(int t, String[] sets) {
        int spot = 20000 + (int) (System.currentTimeMillis() / 1000 % 5000) * 40;
        at(t - 30, () -> cmd("execute in minecraft:overworld run spreadplayers " + spot + " " + spot + " 0 50 false @s"));
        at(t - 5, () -> {
            cmd("item replace entity @s weapon.mainhand with katanaslendarias:lunar_katana");
            cmd("clear @s minecraft:written_book");
            cmd("kill @e[type=!player]");
            cmd("time set 3000");
            cmd("gamerule sendCommandFeedback false");
            cmd("gamerule mobGriefing false");
            arena();
        });
        t += 160;
        for (String set : sets) {
            final int b = t;
            if (set.equals("veil")) {
                at(b, () -> {
                    arena();
                    wear("kiri");
                    cmd("time set 18000");
                    cmd("gamerule doMobLoot false");
                    cmd("difficulty hard");
                });
                at(b + 10, () -> {
                    for (String m : new String[] {"zombie ^ ^ ^8", "skeleton ^5 ^ ^9", "spider ^-5 ^ ^9", "piglin_brute ^3 ^ ^10 {IsImmuneToZombification:1b}", "vindicator ^-3 ^ ^10", "warden ^ ^ ^14", "creeper ^7 ^ ^7"}) {
                        cmd("summon " + m);
                    }
                    server(sp -> {
                        for (String c : new String[] {"com.vanguard.entity.midas.MidasBoss", "com.vanguard.entity.fallen.FallenMage"}) {
                            try {
                                for (var m : Class.forName(c).getMethods()) {
                                    if (m.getName().equals("spawn")) {
                                        m.invoke(null, sp.serverLevel(), sp.blockPosition().offset(0, 0, 9), 18, true);
                                    }
                                }
                            } catch (ReflectiveOperationException e) {
                                KatanasLendarias.LOGGER.error("KLTEST no boss {}", c, e);
                            }
                        }
                        sp.server.overworld().getEntitiesOfClass(net.minecraft.world.entity.monster.warden.Warden.class, sp.getBoundingBox().inflate(40)).forEach(w -> w.increaseAngerAt(sp, 120, false));
                    });
                });
                at(b + 130, () -> power(1));
                for (int k = 40; k < 330; k += 10) {
                    final int n = k;
                    at(b + k, () -> server(sp -> {
                        StringBuilder o = new StringBuilder();
                        for (var m : sp.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, sp.getBoundingBox().inflate(60))) {
                            if (m.getTarget() == sp) {
                                o.append(m.getType().toShortString()).append(' ');
                            }
                        }
                        KatanasLendarias.LOGGER.info("KLTEST veil t{} hidden={} hp={} armor={} targets: {}", n, com.katanaslendarias.combat.Veil.hidden(sp), sp.getHealth(), sp.getArmorValue(), o);
                    }));
                }
                at(b + 160, () -> shot("veil_on"));
                t = b + 340;
                continue;
            }
            if (set.equals("stats")) {
                for (String st : new String[] {"storm", "crimson", "aurum", "dragon"}) {
                    at(t, () -> cmd("item replace entity @s weapon.mainhand with katanaslendarias:" + st + "_katana"));
                    at(t + 8, () -> server(sp -> KatanasLendarias.LOGGER.info("KLTEST {} damage={}", st, sp.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE))));
                    t += 10;
                }
                at(t, () -> cmd("effect clear @s minecraft:resistance"));
                for (String st : new String[] {"tsubame", "oni", "shogun"}) {
                    at(t, () -> wear(st));
                    at(t + 12, () -> server(sp -> {
                        for (float q : new float[] {10, 30}) {
                            sp.setHealth(20);
                            sp.invulnerableTime = 0;
                            sp.hurt(sp.damageSources().mobAttack(new net.minecraft.world.entity.monster.Zombie(sp.serverLevel())), q);
                            KatanasLendarias.LOGGER.info("KLTEST {} blow {} lost {} armor={}", st, q, 20 - sp.getHealth(), sp.getArmorValue());
                        }
                        sp.setHealth(20);
                    }));
                    t += 20;
                }
                continue;
            }
            if (set.equals("katana")) {
                at(b, () -> camera(CameraType.THIRD_PERSON_FRONT));
                at(b + 20, () -> shot("k_00_sheathed_front"));
                at(b + 21, () -> camera(CameraType.THIRD_PERSON_BACK));
                at(b + 26, () -> shot("k_01_sheathed_back"));
                at(b + 27, () -> camera(CameraType.THIRD_PERSON_FRONT));
                at(b + 30, () -> play(() -> KLAnimations.IAI));
                for (int i = 1; i < 8; i++) {
                    final int n = i;
                    at(b + 30 + i * 2, () -> shot("k_02_iai_" + n));
                }
                at(b + 70, () -> shot("k_03_kamae_front"));
                at(b + 71, () -> camera(CameraType.THIRD_PERSON_BACK));
                at(b + 76, () -> shot("k_04_kamae_back"));
                at(b + 77, () -> camera(CameraType.THIRD_PERSON_FRONT));
                for (int i = 0; i < 26; i++) {
                    final int n = i;
                    at(b + 122 + i * 3, () -> shot(String.format("k_05_noto_%02d", n)));
                }
                at(b + 215, () -> Minecraft.getInstance().options.keyUp.setDown(true));
                at(b + 230, () -> shot("k_06_walk"));
                at(b + 231, () -> Minecraft.getInstance().options.keySprint.setDown(true));
                at(b + 246, () -> shot("k_07_run"));
                at(b + 250, () -> play(() -> KLAnimations.IAI));
                for (int i = 0; i < 12; i++) {
                    final int n = i;
                    at(b + 370 + i * 3, () -> shot(String.format("k_08_quick_%02d", n)));
                }
                at(b + 410, () -> {
                    Minecraft.getInstance().options.keyUp.setDown(false);
                    Minecraft.getInstance().options.keySprint.setDown(false);
                    Minecraft.getInstance().player.getInventory().selected = 4;
                });
                at(b + 430, () -> shot("k_09_other_slot"));
                at(b + 431, () -> {
                    Minecraft.getInstance().player.getInventory().selected = 0;
                    camera(CameraType.FIRST_PERSON);
                });
                at(b + 450, () -> shot("k_10_fp_sheathed"));
                at(b + 451, () -> play(() -> KLAnimations.IAI));
                at(b + 459, () -> shot("k_11_fp_iai"));
                at(b + 490, () -> shot("k_12_fp_drawn"));
                t = b + 500;
                continue;
            }
            at(b, () -> {
                arena();
                for (String[] q : new String[][] {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) {
                    cmd("item replace entity @s armor." + q[0] + " with katanaslendarias:" + set + "_" + q[1]);
                }
                camera(CameraType.THIRD_PERSON_FRONT);
            });
            at(b + 16, () -> shot(set + "_00_front"));
            at(b + 17, () -> camera(CameraType.THIRD_PERSON_BACK));
            at(b + 22, () -> shot(set + "_01_back"));
            at(b + 23, DevAutoTest::dummies);
            int n = com.katanaslendarias.armor.ArmorSet.valueOf(set.toUpperCase(java.util.Locale.ROOT)).powers();
            int[] when = {4, 8, 12, 17, 22, 28, 36, 46};
            for (int q = 0; q < n; q++) {
                final int power = q, start = b + 30 + q * 75;
                at(start - 6, () -> {
                    arena();
                    camera(power % 2 == 0 ? CameraType.THIRD_PERSON_BACK : CameraType.THIRD_PERSON_FRONT);
                    dummies();
                });
                at(start, () -> server(sp -> com.katanaslendarias.combat.ArmorPowers.use(sp, power)));
                for (int i = 0; i < when.length; i++) {
                    final int m = i;
                    at(start + when[i], () -> shot(set + "_p" + power + "_" + m));
                }
            }
            at(b + 25 + n * 75, () -> server(sp -> KatanasLendarias.LOGGER.info("KLTEST {} landed hp={} y={} flying={} fps={}", set, sp.getHealth(), sp.getY(), sp.getAbilities().flying, Minecraft.getInstance().getFps())));
            t = b + 45 + n * 75;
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
            int f = c[1], every = Integer.getInteger("kl.film", 0);
            if (every > 0 && c[0] % every == 0) {
                shot(current + "_f" + String.format("%03d", c[0]));
            }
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
