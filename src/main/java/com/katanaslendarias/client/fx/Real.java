package com.katanaslendarias.client.fx;

import com.katanaslendarias.KatanasLendarias;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Core of the realistic effects: textured, lit 3D meshes and volumetric smoke/fire made of depth-sorted puffs.
 * The effects themselves live in {@link RealFx}. All textures are the mod's own.
 */
public final class Real {
    static final List<Obj> OBJS = new ArrayList<>();
    private static final int MAX_PUFFS = 14000, STRIDE = 10;
    private static final float[] PUFF = new float[MAX_PUFFS * STRIDE];
    private static final long[] KEYS = new long[MAX_PUFFS];
    private static int count;

    static final ResourceLocation MOON = tex("moon"), ROCK = tex("rock"), LAVA = tex("lava"), PLASMA = tex("plasma"), SCALES = tex("scales"),
        WATER = tex("water"), DISC = tex("disc"), PUFFS = tex("puffs"), PLANET = tex("planet"), ICE = tex("ice");

    private Real() {
    }

    private static ResourceLocation tex(String n) {
        return KatanasLendarias.id("textures/fx/" + n + ".png");
    }

    static float[] rgb(double r, double g, double b) {
        return new float[] {(float) r, (float) g, (float) b};
    }

    // ------------------------------------------------------------------ frame context

    static final class Ctx {
        Vec3 cam, up, left, fwd, sun;
        float partial, day;
        RenderLevelStageEvent event;

        /** smoke or flame sprite at a world position */
        void puff(double x, double y, double z, double size, float rot, int frame, boolean fire, float r, float g, float b, float a) {
            if (a < 0.012F || size <= 0.01 || count >= MAX_PUFFS) {
                return;
            }
            double dx = x - cam.x, dy = y - cam.y, dz = z - cam.z;
            if (dx * fwd.x + dy * fwd.y + dz * fwd.z < -size) {
                return;
            }
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            // puffs about to cover the lens fade out
            a *= (float) Mth.clamp((dist - size * 0.35) / (size * 0.9 + 0.5), 0, 1);
            if (a < 0.012F) {
                return;
            }
            int i = count * STRIDE;
            PUFF[i] = (float) dx;
            PUFF[i + 1] = (float) dy;
            PUFF[i + 2] = (float) dz;
            PUFF[i + 3] = (float) size;
            PUFF[i + 4] = rot;
            PUFF[i + 5] = (frame & 15) + (fire ? 16 : 0);
            PUFF[i + 6] = r;
            PUFF[i + 7] = g;
            PUFF[i + 8] = b;
            PUFF[i + 9] = a;
            KEYS[count] = (long) Math.max(0, (4000 - dist) * 400) << 32 | count;
            count++;
        }

        /** a puff whose colour follows its temperature: 1 white-hot, 0.5 orange, 0.2 dark red, 0 smoke lit by `shade` */
        void hot(double x, double y, double z, double size, float rot, int frame, float heat, Style s, float shade, float a) {
            float l = Mth.clamp(shade, 0, 1);
            float sr = Mth.lerp(l, s.dark[0], s.light[0]) * day, sg = Mth.lerp(l, s.dark[1], s.light[1]) * day, sb = Mth.lerp(l, s.dark[2], s.light[2]) * day;
            float r, g, b;
            if (heat <= 0.001F) {
                r = sr;
                g = sg;
                b = sb;
            } else if (heat > 0.75F) {
                float k = Math.min(1, (heat - 0.75F) * 4);
                r = Mth.lerp(k, s.hot[0], 1);
                g = Mth.lerp(k, s.hot[1], 0.97F);
                b = Mth.lerp(k, s.hot[2], 0.88F);
            } else if (heat > 0.4F) {
                float k = (heat - 0.4F) / 0.35F;
                r = Mth.lerp(k, s.warm[0], s.hot[0]);
                g = Mth.lerp(k, s.warm[1], s.hot[1]);
                b = Mth.lerp(k, s.warm[2], s.hot[2]);
            } else {
                float k = heat / 0.4F;
                r = Mth.lerp(k, sr, s.warm[0]);
                g = Mth.lerp(k, sg, s.warm[1]);
                b = Mth.lerp(k, sb, s.warm[2]);
            }
            puff(x, y, z, size, rot, frame, heat > 0.22F, r, g, b, a);
        }
    }

    /** colours of an explosion: flame (hot/warm), the smoke it leaves (dark/light) and ground dust */
    record Style(float[] hot, float[] warm, float[] dark, float[] light, float[] dust) {
    }

    static Style style(int palette) {
        float[] dust = rgb(0.55, 0.47, 0.37);
        return switch (palette) {
            case 0 -> new Style(rgb(1, 0.86, 0.45), rgb(0.95, 0.5, 0.08), rgb(0.2, 0.15, 0.08), rgb(0.78, 0.66, 0.44), rgb(0.7, 0.58, 0.36));
            case 1 -> new Style(rgb(1, 0.4, 0.3), rgb(0.75, 0.04, 0.03), rgb(0.09, 0.02, 0.02), rgb(0.42, 0.17, 0.15), rgb(0.42, 0.27, 0.23));
            case 2 -> new Style(rgb(0.75, 0.92, 1), rgb(0.2, 0.5, 1), rgb(0.1, 0.12, 0.17), rgb(0.52, 0.58, 0.68), dust);
            case 3, 13 -> new Style(rgb(0.8, 0.6, 1), rgb(0.35, 0.1, 0.85), rgb(0.04, 0.03, 0.08), rgb(0.3, 0.26, 0.4), rgb(0.36, 0.33, 0.42));
            case 8 -> new Style(rgb(1, 0.6, 1), rgb(0.65, 0.1, 0.85), rgb(0.1, 0.05, 0.13), rgb(0.45, 0.35, 0.5), rgb(0.45, 0.39, 0.47));
            case 9 -> new Style(rgb(1, 0.93, 0.66), rgb(0.98, 0.5, 0.12), rgb(0.17, 0.15, 0.13), rgb(0.82, 0.77, 0.7), rgb(0.66, 0.59, 0.49));
            case 10 -> new Style(rgb(0.92, 0.98, 1), rgb(0.7, 0.88, 1), rgb(0.55, 0.66, 0.78), rgb(0.97, 0.99, 1), rgb(0.9, 0.95, 1));
            case 12 -> new Style(rgb(1, 1, 1), rgb(0.75, 0.8, 0.95), rgb(0.14, 0.15, 0.18), rgb(0.68, 0.7, 0.76), rgb(0.6, 0.6, 0.62));
            case 14, 15, 18 -> new Style(rgb(1, 0.7, 0.35), rgb(0.7, 0.28, 0.06), rgb(0.2, 0.16, 0.12), rgb(0.66, 0.56, 0.45), rgb(0.6, 0.5, 0.38));
            case 16 -> new Style(rgb(0.95, 1, 0.97), rgb(0.8, 0.86, 0.82), rgb(0.3, 0.29, 0.26), rgb(0.75, 0.73, 0.67), rgb(0.63, 0.56, 0.45));
            case 17 -> new Style(rgb(1, 1, 1), rgb(0.82, 0.93, 1), rgb(0.42, 0.55, 0.66), rgb(0.95, 0.98, 1), rgb(0.8, 0.9, 0.96));
            case 19 -> new Style(rgb(0.5, 0.35, 0.75), rgb(0.2, 0.08, 0.35), rgb(0.015, 0.01, 0.025), rgb(0.13, 0.11, 0.17), rgb(0.2, 0.18, 0.23));
            case 20 -> new Style(rgb(0.85, 1, 0.5), rgb(0.4, 0.6, 0.15), rgb(0.16, 0.17, 0.08), rgb(0.5, 0.52, 0.32), rgb(0.45, 0.4, 0.26));
            case 22 -> new Style(rgb(1, 0.85, 1), rgb(0.75, 0.45, 1), rgb(0.32, 0.22, 0.42), rgb(0.86, 0.76, 0.94), rgb(0.75, 0.66, 0.82));
            case 23 -> new Style(rgb(0.8, 1, 0.35), rgb(0.35, 0.65, 0.05), rgb(0.07, 0.1, 0.02), rgb(0.36, 0.45, 0.16), rgb(0.4, 0.42, 0.24));
            // moon: dust and stone, white-blue where it burns
            case 24 -> new Style(rgb(0.93, 0.96, 1), rgb(0.6, 0.7, 0.95), rgb(0.26, 0.27, 0.31), rgb(0.86, 0.87, 0.92), rgb(0.72, 0.72, 0.75));
            case 25 -> new Style(rgb(1, 0.82, 0.5), rgb(0.95, 0.36, 0.08), rgb(0.15, 0.14, 0.14), rgb(0.74, 0.71, 0.68), rgb(0.64, 0.6, 0.55));
            default -> new Style(rgb(1, 0.78, 0.36), rgb(0.95, 0.3, 0.05), rgb(0.1, 0.09, 0.085), rgb(0.5, 0.46, 0.42), dust);
        };
    }

    // ------------------------------------------------------------------ objects

    abstract static class Obj {
        final Vec3 pos;
        final int life;
        final RandomSource rnd;
        int age;

        Obj(Vec3 pos, int life) {
            this.pos = pos;
            this.life = Math.max(1, life);
            this.rnd = RandomSource.create(pos.hashCode() * 31L + life);
        }

        boolean tick() {
            return ++this.age < this.life;
        }

        float t(Ctx c) {
            return this.age + c.partial;
        }

        /** opaque meshes */
        void solid(Ctx c) {
        }

        /** smoke, fire, spray */
        void volume(Ctx c) {
        }
    }

    static void add(Obj o) {
        if (OBJS.size() < 160) {
            OBJS.add(o);
        }
    }

    static void tick() {
        OBJS.removeIf(o -> !o.tick());
    }

    /** the big falling body or the wave the camera can follow, or null */
    public static Vec3 tracked(float partial) {
        for (int i = OBJS.size() - 1; i >= 0; i--) {
            if (OBJS.get(i) instanceof RealFx.Body b && b.hero && b.travelling(partial)) {
                return b.centre(b.age + partial);
            }
            if (OBJS.get(i) instanceof RealFx.Wave w) {
                return w.crest(w.age + partial);
            }
        }
        return null;
    }

    /** the sun of the golden katana, or null */
    static Vec3 sun(float partial) {
        for (Obj o : OBJS) {
            if (o instanceof RealFx.Sol s) {
                return s.centre(s.age + partial);
            }
        }
        return null;
    }

    public static float trackedRadius() {
        for (int i = OBJS.size() - 1; i >= 0; i--) {
            if (OBJS.get(i) instanceof RealFx.Body b && b.hero) {
                return b.radius;
            }
        }
        return 4;
    }

    static boolean blastNear(Vec3 p, double r) {
        for (Obj o : OBJS) {
            if (o instanceof RealFx.Blast b && b.age < 30 && b.r > r * 0.5 && b.pos.distanceTo(p) < b.r + r) {
                return true;
            }
        }
        return false;
    }

    /** terrain height on the client, or the fallback where the chunk is not loaded */
    public static double groundY(double x, double z, double fallback) {
        var l = Minecraft.getInstance().level;
        if (l == null || !l.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) {
            return fallback;
        }
        return l.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
    }

    // ------------------------------------------------------------------ rendering

    static void vert(BufferBuilder b, boolean particle, double x, double y, double z, double u, double v, double r, double g, double bl, double a) {
        var vc = b.addVertex((float) x, (float) y, (float) z).setUv((float) u, (float) v).setColor(Mth.clamp((float) r, 0, 1), Mth.clamp((float) g, 0, 1),
            Mth.clamp((float) bl, 0, 1), Mth.clamp((float) a, 0, 1));
        if (particle) {
            vc.setLight(0xF000F0);
        }
    }

    /** blending: 0 normal, 1 additive, 2 normal drawn over everything (sky backdrop) */
    static void mesh(Ctx c, ResourceLocation tex, boolean depthWrite, int blend, BiConsumer<BufferBuilder, Boolean> build) {
        Minecraft mc = Minecraft.getInstance();
        boolean particle = false;
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, particle ? DefaultVertexFormat.PARTICLE : DefaultVertexFormat.POSITION_TEX_COLOR);
        build.accept(b, particle);
        MeshData m = b.build();
        if (m == null) {
            return;
        }
        ShaderInstance shader = particle ? GameRenderer.getParticleShader() : GameRenderer.getPositionTexColorShader();
        mc.getTextureManager().getTexture(tex).setFilter(true, false);
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        if (particle) {
            mc.gameRenderer.lightTexture().turnOnLightLayer();
        }
        shader.setDefaultUniforms(VertexFormat.Mode.QUADS, c.event.getModelViewMatrix(), c.event.getProjectionMatrix(), mc.getWindow());
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, blend == 1 ? GlStateManager.DestFactor.ONE : GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        if (blend == 2) {
            RenderSystem.disableDepthTest();
        } else {
            RenderSystem.enableDepthTest();
        }
        RenderSystem.depthMask(depthWrite);
        RenderSystem.disableCull();
        shader.apply();
        BufferUploader.draw(m);
        shader.clear();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        float space = CineCamera.space();
        if (OBJS.isEmpty() && space <= 0) {
            return;
        }
        Camera cam = event.getCamera();
        Ctx c = new Ctx();
        c.event = event;
        c.cam = cam.getPosition();
        c.up = new Vec3(cam.getUpVector());
        c.left = new Vec3(cam.getLeftVector());
        c.fwd = new Vec3(cam.getLookVector());
        c.partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        c.day = mc.level == null ? 1 : Mth.clamp(0.1F + mc.level.getSkyDarken(c.partial) * 0.95F, 0.42F, 1);
        float a = mc.level == null ? 0 : mc.level.getSunAngle(c.partial);
        Vec3 sun = new Vec3(-Math.sin(a), Math.cos(a), 0.35);
        c.sun = (sun.y < 0.1 ? new Vec3(-sun.x, 0.5, 0.5) : sun).normalize();
        if (space > 0) {
            space(c, space);
        }
        for (Obj o : OBJS) {
            o.solid(c);
        }
        count = 0;
        for (Obj o : OBJS) {
            o.volume(c);
        }
        if (count > 0) {
            Arrays.sort(KEYS, 0, count);
            mesh(c, PUFFS, false, 0, (b, pt) -> {
                for (int k = 0; k < count; k++) {
                    puffQuad(c, b, pt, (int) (KEYS[k] & 0xFFFFFFFFL) * STRIDE);
                }
            });
        }
    }

    private static void puffQuad(Ctx c, BufferBuilder b, boolean pt, int i) {
        float s = PUFF[i + 3], rot = PUFF[i + 4];
        int f = (int) PUFF[i + 5];
        double u0 = ((f & 3) + (f >= 16 ? 4 : 0)) / 8.0, v0 = ((f & 15) >> 2) / 4.0;
        float cs = Mth.cos(rot) * s, sn = Mth.sin(rot) * s;
        double ax = c.left.x * cs + c.up.x * sn, ay = c.left.y * cs + c.up.y * sn, az = c.left.z * cs + c.up.z * sn;
        double bx = c.up.x * cs - c.left.x * sn, by = c.up.y * cs - c.left.y * sn, bz = c.up.z * cs - c.left.z * sn;
        float x = PUFF[i], y = PUFF[i + 1], z = PUFF[i + 2], r = PUFF[i + 6], g = PUFF[i + 7], bl = PUFF[i + 8], a = PUFF[i + 9];
        vert(b, pt, x + ax + bx, y + ay + by, z + az + bz, u0, v0, r, g, bl, a);
        vert(b, pt, x + ax - bx, y + ay - by, z + az - bz, u0, v0 + 0.25, r, g, bl, a);
        vert(b, pt, x - ax - bx, y - ay - by, z - az - bz, u0 + 0.125, v0 + 0.25, r, g, bl, a);
        vert(b, pt, x - ax + bx, y - ay + by, z - az + bz, u0 + 0.125, v0, r, g, bl, a);
    }

    // ------------------------------------------------------------------ outer space backdrop

    private static float[] stars;

    private static void space(Ctx c, float k) {
        if (stars == null) {
            RandomSource r = RandomSource.create(42);
            stars = new float[1500 * 5];
            for (int i = 0; i < 1500; i++) {
                double z = r.nextDouble() * 2 - 1, a = r.nextDouble() * Math.PI * 2, q = Math.sqrt(1 - z * z);
                stars[i * 5] = (float) (q * Math.cos(a));
                stars[i * 5 + 1] = (float) z;
                stars[i * 5 + 2] = (float) (q * Math.sin(a));
                stars[i * 5 + 3] = 0.09F + (float) Math.pow(r.nextFloat(), 8) * 0.5F;
                stars[i * 5 + 4] = r.nextFloat();
            }
        }
        // black over the world, then the stars, then the planet
        double su = 0.5625, sv = 0.125;
        mesh(c, PUFFS, false, 2, (b, pt) -> {
            Vec3 m = c.fwd.scale(60), l = c.left.scale(260), u = c.up.scale(260);
            for (int[] q : new int[][] {{1, 1}, {1, -1}, {-1, -1}, {-1, 1}}) {
                Vec3 p = m.add(l.scale(q[0])).add(u.scale(q[1]));
                vert(b, pt, p.x, p.y, p.z, su, sv, 0, 0, 0.012, k);
            }
        });
        mesh(c, PUFFS, false, 2, (b, pt) -> {
            for (int i = 0; i < 1500; i++) {
                Vec3 p = new Vec3(stars[i * 5], stars[i * 5 + 1], stars[i * 5 + 2]).scale(60);
                float s = stars[i * 5 + 3], w = stars[i * 5 + 4];
                Vec3 a = c.left.scale(s), e = c.up.scale(s);
                double r = 0.75 + 0.25 * w, bl = 1 - 0.3 * w;
                for (int[] q : new int[][] {{1, 1}, {1, -1}, {-1, -1}, {-1, 1}}) {
                    vert(b, pt, p.x + a.x * q[0] + e.x * q[1], p.y + a.y * q[0] + e.y * q[1], p.z + a.z * q[0] + e.z * q[1],
                        0.5625 - q[0] * 0.05, 0.125 - q[1] * 0.1, r, 0.9, bl, k);
                }
            }
        });
        Vec3 sun = new Vec3(0.75, 0.45, -0.3).normalize();
        Vec3 pc = new Vec3(0, -47, 0).add(c.fwd.x * 9, 0, c.fwd.z * 9);
        onSide = true;
        ball(c, PLANET, pc, 40, 40, 80, c.event.getRenderTick() * 0.0006F, sun, 0.03F, rgb(1.15, 1.15, 1.2), k, 2, true);
        onSide = false;
        // blue rim of the atmosphere
        mesh(c, PUFFS, false, 2, (b, pt) -> {
            Vec3 n = pc.scale(-1).normalize();
            Vec3 a = n.cross(new Vec3(1, 0, 0)).normalize(), e = n.cross(a);
            double d = pc.length(), rr = 40 * Math.sqrt(1 - 1600 / (d * d));
            Vec3 ring = pc.add(n.scale(1600 / d));
            for (int i = 0; i < 72; i++) {
                double t0 = i * Math.PI / 36, t1 = (i + 1) * Math.PI / 36;
                Vec3 d0 = a.scale(Math.cos(t0)).add(e.scale(Math.sin(t0))), d1 = a.scale(Math.cos(t1)).add(e.scale(Math.sin(t1)));
                double l0 = 0.12 + 0.88 * Math.max(0, d0.dot(sun)), l1 = 0.12 + 0.88 * Math.max(0, d1.dot(sun));
                Vec3 p0 = ring.add(d0.scale(rr * 0.985)), p1 = ring.add(d1.scale(rr * 0.985)), p2 = ring.add(d1.scale(rr * 1.06)), p3 = ring.add(d0.scale(rr * 1.06));
                vert(b, pt, p0.x, p0.y, p0.z, su, sv, 0.4, 0.7, 1, l0 * 0.8 * k);
                vert(b, pt, p1.x, p1.y, p1.z, su, sv, 0.4, 0.7, 1, l1 * 0.8 * k);
                vert(b, pt, p2.x, p2.y, p2.z, su, sv, 0.2, 0.45, 1, 0);
                vert(b, pt, p3.x, p3.y, p3.z, su, sv, 0.2, 0.45, 1, 0);
            }
        });
    }

    // ------------------------------------------------------------------ shapes

    /** camera-relative textured sphere, lit by `sun` (null = glows by itself) */
    static void ball(Ctx c, ResourceLocation tex, Vec3 p, double r, int lat, int lon, float spin, Vec3 sun, float ambient, float[] tint, float alpha, int blend,
                     boolean frontOnly) {
        blob(c, tex, p, new Vec3(r, r, r), lat, lon, spin, sun, ambient, tint, alpha, blend, frontOnly, 0, 0);
    }

    /** poles to the sides instead of up and down (the planet is seen from above its equator) */
    private static boolean onSide;

    /** a sphere squashed by r and made irregular by `lump` */
    static void blob(Ctx c, ResourceLocation tex, Vec3 p, Vec3 r, int lat, int lon, float spin, Vec3 sun, float ambient, float[] tint, float alpha, int blend,
                     boolean frontOnly, float lump, float seed) {
        double[][][] g = new double[lat + 1][lon + 1][];
        for (int i = 0; i <= lat; i++) {
            double th = Math.PI / 2 - Math.PI * i / lat;
            for (int j = 0; j <= lon; j++) {
                double ph = Math.PI * 2 * j / lon;
                double bx = Math.cos(th) * Math.cos(ph), y = Math.sin(th), bz = Math.cos(th) * Math.sin(ph);
                double x = Math.cos(th) * Math.cos(ph + spin), z = Math.cos(th) * Math.sin(ph + spin);
                if (onSide) {
                    double swap = x;
                    x = y;
                    y = -swap;
                }
                double k = lump == 0 ? 1 : 1 + lump * (Math.sin(bx * 3.1 + seed) * Math.cos(y * 2.7 + seed * 2) + 0.55 * Math.sin(bz * 5.3 + y * 4.1 + seed * 3)
                    + 0.3 * Math.sin(bx * 9.7 - bz * 8.3 + seed));
                double l = 1;
                if (sun != null) {
                    double d = x * sun.x + y * sun.y + z * sun.z;
                    l = ambient + (1 - ambient) * Math.pow(Mth.clamp((d + 0.08) / 1.08, 0, 1), 0.8);
                }
                g[i][j] = new double[] {p.x + x * r.x * k, p.y + y * r.y * k, p.z + z * r.z * k, l, x, y, z};
            }
        }
        mesh(c, tex, alpha > 0.98F && blend == 0, blend, (b, pt) -> {
            for (int i = 0; i < lat; i++) {
                for (int j = 0; j < lon; j++) {
                    if (frontOnly && away(g[i][j]) && away(g[i + 1][j + 1]) && away(g[i][j + 1]) && away(g[i + 1][j])) {
                        continue;
                    }
                    corner(b, pt, g[i][j], j / (double) lon, i / (double) lat, tint, alpha);
                    corner(b, pt, g[i][j + 1], (j + 1) / (double) lon, i / (double) lat, tint, alpha);
                    corner(b, pt, g[i + 1][j + 1], (j + 1) / (double) lon, (i + 1) / (double) lat, tint, alpha);
                    corner(b, pt, g[i + 1][j], j / (double) lon, (i + 1) / (double) lat, tint, alpha);
                }
            }
        });
    }

    private static boolean away(double[] v) {
        return v[4] * v[0] + v[5] * v[1] + v[6] * v[2] > 0;
    }

    private static void corner(BufferBuilder b, boolean pt, double[] v, double u, double w, float[] tint, float alpha) {
        vert(b, pt, v[0], v[1], v[2], u, w, tint[0] * v[3], tint[1] * v[3], tint[2] * v[3], alpha);
    }
}
