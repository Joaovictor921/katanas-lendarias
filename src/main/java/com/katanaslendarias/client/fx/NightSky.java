package com.katanaslendarias.client.fx;

import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Night for the falling moon. Only the sky on this screen changes (the world keeps its real time): the sun races down when it is day,
 * the moon of the game rises, leaves its place in the sky when the ultimate's moon starts to fall, and the real time comes back afterwards.
 */
public final class NightSky {
    /** ticks for the night to fall, and to go away */
    static final int DUSK = 22;
    private static final int DAWN = 45;
    private static final long DAY = 24000;

    private static ClientLevel world;
    private static long from, target;
    private static int age = -1, life;

    private NightSky() {
    }

    /** where the moon stands for a time of day, as a direction from the viewer; follows the tilt of the shader pack's sky */
    private static Vec3 moon(ClientLevel level, long time) {
        double a = level.dimensionType().timeOfDay(time) * Math.PI * 2, t = Math.toRadians(tilt());
        return new Vec3(Math.sin(a), -Math.cos(a) * Math.cos(t), Math.cos(a) * Math.sin(t));
    }

    private static float tilt() {
        try {
            Object mgr = Class.forName("net.irisshaders.iris.Iris").getMethod("getPipelineManager").invoke(null);
            Object pipe = mgr.getClass().getMethod("getPipelineNullable").invoke(mgr);
            if (pipe != null) {
                for (Method m : Class.forName("net.irisshaders.iris.pipeline.WorldRenderingPipeline").getMethods()) {
                    if (m.getName().equals("getSunPathRotation")) {
                        return ((Number) m.invoke(pipe)).floatValue();
                    }
                }
            }
        } catch (ReflectiveOperationException | LinkageError e) {
            // no shader mod: the vanilla sky is not tilted
        }
        return 0;
    }

    /** the time of night the scene is played at: now when the moon already stands well, else the nearest good moment */
    private static long plan(ClientLevel level, long now) {
        double high = moon(level, now).y;
        if (high > 0.42 && high < 0.97) {
            return now;
        }
        long clock = Math.floorMod(now, DAY);
        return now - clock + (clock < 1000 ? 20500 - DAY : clock > 20500 ? 20500 : 15300);
    }

    /** direction in which the moon of this scene hangs or will hang */
    static Vec3 direction() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.dimensionType().hasFixedTime() || !level.dimensionType().hasSkyLight()) {
            return new Vec3(60, 230, -40).normalize();
        }
        return moon(level, active() ? target : plan(level, level.getLevelData().getDayTime()));
    }

    /** start of the scene; returns where the moon hangs in this sky, or null in worlds without a moving moon */
    static Vec3 begin(int untilImpact) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.dimensionType().hasFixedTime() || !level.dimensionType().hasSkyLight()) {
            return null;
        }
        from = active() ? from + age : level.getLevelData().getDayTime();
        age = -1;
        world = level;
        target = plan(level, from);
        // full moon on the way down
        age = 0;
        life = untilImpact + 70;
        return moon(level, target);
    }

    public static boolean active() {
        return age >= 0 && world != null && Minecraft.getInstance().level == world;
    }

    /** the moon of the sky is gone because it is the one falling */
    static boolean detached() {
        return active() && age >= DUSK;
    }

    private static final net.minecraft.resources.ResourceLocation EMPTY = com.katanaslendarias.KatanasLendarias.id("textures/fx/no_moon.png");

    /** the place of the fallen moon stays empty until the day comes back */
    public static net.minecraft.resources.ResourceLocation skyTexture(net.minecraft.resources.ResourceLocation t) {
        return detached() && age < life + DAWN / 2 && t.getPath().endsWith("moon_phases.png") ? EMPTY : t;
    }

    static void tick() {
        if (!active()) {
            age = -1;
            return;
        }
        if (++age > life + DAWN) {
            long real = from + age;
            age = -1;
            world.setDayTime(real);
        }
    }

    /** time shown by the sky instead of the real one */
    public static long time() {
        float k = age < DUSK ? age / (float) DUSK : age > life ? 1 - (age - life) / (float) DAWN : 1;
        k = Mth.clamp(k, 0, 1);
        k = k * k * (3 - 2 * k);
        long t = from + (long) ((target - from) * (double) k) + age;
        long clock = Math.floorMod(t, DAY);
        if (age > DUSK + 12 && age <= life) {
            // shader packs outline even a new moon: the empty one waits on the other side of the sky, behind the camera
            clock = Math.floorMod(36000 - clock, DAY);
        }
        // phase 0 is the full moon; phase 4, the new moon, also keeps shader packs from drawing one
        return k > 0.02F ? clock + (detached() && age < life + DAWN / 2 ? 4 : 8) * DAY : t;
    }
}
