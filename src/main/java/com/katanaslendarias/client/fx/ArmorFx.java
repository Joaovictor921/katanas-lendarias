package com.katanaslendarias.client.fx;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import com.katanaslendarias.client.armor.SamuraiModels;
import com.katanaslendarias.client.fx.Real.Ctx;
import com.katanaslendarias.client.fx.Real.Obj;
import com.katanaslendarias.client.fx.Real.Style;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import yesman.epicfight.registry.entries.EpicFightParticles;

/** Effects of the armour powers and of the inverted gravity. */
final class ArmorFx {
    private static final ResourceLocation HEX = KatanasLendarias.id("textures/fx/hex.png");

    private ArmorFx() {
    }

    private static float sat(double v) {
        return (float) Mth.clamp(v, 0, 1);
    }

    private static Vec3 follow(int id, Vec3 fallback, float partial) {
        var level = Minecraft.getInstance().level;
        Entity e = level == null || id < 0 ? null : level.getEntity(id);
        return e == null ? fallback : e.getPosition(partial);
    }

    // ================================================================== vanishing and appearing
    static final class Ghost extends Obj {
        final Vec3 dir;
        final ArmorSet set;
        final boolean leaving;
        final float[][] s = new float[46][];
        final float[] tint;

        Ghost(Vec3 pos, Vec3 dir, int entity, ArmorSet set, int palette, int life) {
            super(pos, life);
            this.dir = dir.lengthSqr() < 1.0E-4 ? Vec3.ZERO : dir.normalize();
            this.set = set;
            this.leaving = entity >= 0;
            this.tint = Fx.PALETTE[Math.floorMod(palette, Fx.PALETTE.length)][1];
            for (int i = 0; i < this.s.length; i++) {
                this.s[i] = new float[] {rnd.nextFloat() * Mth.TWO_PI, rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat() * Mth.TWO_PI, rnd.nextInt(16), 0.7F + rnd.nextFloat() * 0.6F};
            }
            var level = Minecraft.getInstance().level;
            if (this.leaving && level != null && level.getEntity(entity) != null) {
                // Epic Fight keeps the silhouette of the body for a moment
                level.addParticle((ParticleOptions) EpicFightParticles.WHITE_AFTERIMAGE.get(), pos.x, pos.y, pos.z, Double.longBitsToDouble(entity), 0, 0);
            }
        }

        @Override
        void volume(Ctx c) {
            boolean own = this.life == 9;
            float k = sat(t(c) / this.life), grow = this.leaving ? k : 1 - k;
            boolean mist = this.set == ArmorSet.KIRI, fire = this.set == ArmorSet.KITSUNE;
            for (float[] f : this.s) {
                double y = f[1] * 1.9, a = f[0] + grow * (2.5 + f[2] * 2), r = 0.18 + f[2] * 0.35 + grow * (mist ? 1.5 : 0.8);
                Vec3 drift = this.dir.scale(grow * grow * (mist ? 1.0 : 2.4) * f[2]);
                float al = (float) Math.pow(1 - k, 1.4) * (mist ? 0.5F : 0.42F) * (this.leaving ? 1 : own ? 0.16F : 0.4F);
                float sh = mist ? 0.85F : 1;
                c.puff(this.pos.x + Math.cos(a) * r + drift.x, this.pos.y + 0.1 + y + grow * (fire ? 0.9 : 0.25) + drift.y, this.pos.z + Math.sin(a) * r + drift.z,
                    (own ? 0.22 : mist ? 0.75 : 0.42) * f[5] * (0.5 + grow), f[3] + k * 2, (int) f[4], !mist, this.tint[0] * sh, this.tint[1] * sh, this.tint[2] * sh, al);
            }
        }
    }

    // ================================================================== hexagon shell of the tortoise
    static final class Shell extends Obj {
        final int entity;
        final double r;
        final float[] tint;

        Shell(Vec3 pos, int entity, double r, int palette, int life) {
            super(pos, life);
            this.entity = entity;
            this.r = r;
            this.tint = Fx.PALETTE[Math.floorMod(palette, Fx.PALETTE.length)][1];
        }

        @Override
        void solid(Ctx c) {
            float age = t(c), in = sat(age / 7F), out = sat((this.life - age) / 8F);
            Vec3 p = follow(this.entity, this.pos, c.partial).add(0, 0.95, 0).subtract(c.cam);
            double size = this.r * (1.5 - 0.5 * in) * (1 + 0.25 * (1 - out));
            float pulse = 0.5F + 0.12F * Mth.sin(age * 0.22F);
            float near = sat(p.length() / (size * 1.15) - 0.55);
            Real.blob(c, HEX, p, new Vec3(size, size * 1.12, size), 22, 44, age * 0.006F, null, 1, this.tint, pulse * in * out * (0.25F + 0.75F * near), 1, false, 0, 0);
        }
    }

    // ================================================================== the giant behind the shogun
    static final class Specter extends Obj {
        private static final Set<String> PARTS = Set.of("head", "body", "right_arm", "left_arm");
        private static final double SIZE = 5.2 / 16;
        private static List<SamuraiModels.Quad> quads;
        final int entity;
        final boolean guard;
        Vec3 face;
        final float[][] s = new float[130][];

        Specter(Vec3 pos, Vec3 face, int entity, boolean guard, int life) {
            super(pos, life);
            this.entity = entity;
            this.guard = guard;
            this.face = face.multiply(1, 0, 1).normalize();
            for (int i = 0; i < this.s.length; i++) {
                this.s[i] = new float[] {rnd.nextFloat() * Mth.TWO_PI, rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat() * Mth.TWO_PI, rnd.nextInt(16), 0.7F + rnd.nextFloat() * 0.6F};
            }
        }

        private static float lerp(float a, float b, float k) {
            return a + (b - a) * k;
        }

        /** angles of the arms and of the chest: 0 armX, 1 armZ, 2 leftX, 3 leftZ, 4 lean, 5 twist */
        private float[] pose(float age) {
            if (this.guard) {
                float b = Mth.sin(age * 0.09F) * 0.04F;
                return new float[] {-1.25F + b, -0.55F, -1.25F - b, 0.55F, 0.12F + b, 0};
            }
            float up = sat(age / 10F), cut = sat((age - 14) / 4.5F), rest = sat((age - 24) / 12F);
            up = up * up * (3 - 2 * up);
            cut = cut * cut;
            float x = lerp(lerp(-0.4F, -2.95F, up), -0.55F, cut), lean = lerp(lerp(0, -0.22F, up), 0.5F, cut);
            return new float[] {x, lerp(0.1F, -0.18F, cut), x * 0.96F, lerp(-0.1F, 0.35F, up), lean * (1 - rest * 0.6F), lerp(0.25F * up, -0.2F, cut)};
        }

        private float env(float age) {
            return sat(age / 8F) * sat((this.life - age) / 10F);
        }

        private Matrix4f base(Ctx c, float age) {
            Vec3 p = follow(this.entity, this.pos, c.partial).add(this.face.scale(this.guard ? 0.2 : 2.4));
            float[] a = pose(age);
            double rise = this.guard ? 5.4 : 6.1;
            // model space is y down, facing -z; its neck hangs at `rise` above the ground
            float yaw = (float) Math.atan2(this.face.x, this.face.z);
            return new Matrix4f().translate((float) (p.x - c.cam.x), (float) (p.y - c.cam.y + rise - (1 - env(age)) * 1.5), (float) (p.z - c.cam.z)).rotateY(yaw + a[5]).scale(-(float) SIZE, -(float) SIZE, -(float) SIZE)
                .scale(-1, 1, 1).scale(-1, 1, 1).translate(0, 12, 0).rotateX(a[4]).translate(0, -12, 0);
        }

        @Override
        void solid(Ctx c) {
            if (quads == null) {
                quads = SamuraiModels.quads(ArmorSet.SHOGUN, PARTS);
            }
            float age = t(c), k = env(age);
            if (k <= 0.01F) {
                return;
            }
            float[] a = pose(age);
            Matrix4f body = base(c, age);
            float[] pr = SamuraiModels.pivot("right_arm"), pl = SamuraiModels.pivot("left_arm");
            Matrix4f right = new Matrix4f(body).translate(pr[0], pr[1], pr[2]).rotateZ(a[1]).rotateX(a[0]), left = new Matrix4f(body).translate(pl[0], pl[1], pl[2]).rotateZ(a[3]).rotateX(a[2]);
            Matrix4f head = new Matrix4f(body).rotateX(-a[4] * 0.7F);
            ResourceLocation tex = KatanasLendarias.id("textures/models/armor/shogun.png");
            float flick = 0.94F + 0.06F * Mth.sin(age * 0.7F);
            for (int pass = 0; pass < 2; pass++) {
                final boolean glow = pass == 1;
                final float al = glow ? 0.30F * k * flick : 0.62F * k;
                Real.mesh(c, tex, !glow, glow ? 1 : 0, (b, pt) -> {
                    Vector3f v = new Vector3f();
                    for (SamuraiModels.Quad q : quads) {
                        Matrix4f m = q.part().equals("right_arm") ? right : q.part().equals("left_arm") ? left : q.part().equals("head") ? head : body;
                        for (int i = 0; i < 4; i++) {
                            m.transformPosition(q.at()[i], v);
                            float shade = glow ? 1 : 0.8F + 0.25F * sat((v.y + c.cam.y - this.pos.y) / 8);
                            // what comes close to the lens fades, the player behind it stays visible
                            float near = sat((v.length() - 2.2) / 3.2);
                            Real.vert(b, pt, v.x, v.y, v.z, q.u()[i], q.v()[i], 0.50 * shade, 0.82 * shade, shade, al * near);
                        }
                    }
                });
            }
            if (!this.guard) {
                blade(c, right, k);
            }
        }

        /** a blade of light in the right hand */
        private void blade(Ctx c, Matrix4f hand, float k) {
            Matrix4f m = new Matrix4f(hand).translate(-1, 9.5F, 0).rotateX(-1.45F);
            for (int pass = 0; pass < 2; pass++) {
                final float w = pass == 0 ? 0.55F : 1.5F, al = pass == 0 ? 0.95F * k : 0.28F * k;
                Real.mesh(c, Real.PLASMA, false, 1, (b, pt) -> {
                    Vector3f v = new Vector3f();
                    for (int side = 0; side < 2; side++) {
                        float[][] p = new float[9][];
                        for (int i = 0; i <= 8; i++) {
                            float y = i / 8F, bend = y * y * 2.6F, hw = w * (i == 8 ? 0.05F : 1 - y * 0.35F);
                            p[i] = new float[] {side == 0 ? hw : 0, -5 + y * 34, bend, side == 0 ? 0 : hw};
                        }
                        for (int i = 0; i < 8; i++) {
                            float[] l = p[i], h = p[i + 1];
                            float[][] q = {{-l[0], l[1], l[2] - l[3]}, {l[0], l[1], l[2] + l[3]}, {h[0], h[1], h[2] + h[3]}, {-h[0], h[1], h[2] - h[3]}};
                            for (int j = 0; j < 4; j++) {
                                m.transformPosition(q[j][0], q[j][1], q[j][2], v);
                                Real.vert(b, pt, v.x, v.y, v.z, j == 0 || j == 3 ? 0.2 : 0.3, 0.1 + (i + (j > 1 ? 1 : 0)) * 0.08, 0.75, 0.93, 1, al);
                            }
                        }
                    }
                });
            }
        }

        @Override
        void volume(Ctx c) {
            float age = t(c), k = env(age);
            Vec3 p = follow(this.entity, this.pos, c.partial).add(this.face.scale(this.guard ? 0.2 : 2.4));
            for (float[] f : this.s) {
                double ph = (f[1] + age * 0.02) % 1.0, r = 1.0 + f[2] * 2.0 * (1 - ph * 0.5);
                c.puff(p.x + Math.cos(f[0] + ph) * r, p.y + ph * 4.6, p.z + Math.sin(f[0] + ph) * r, (0.8 + ph * 1.0) * f[5], f[3] + age * 0.02F, (int) f[4], ph < 0.5, 0.42F, 0.74F, 1,
                    (float) (0.26 * Math.sin(Math.PI * ph)) * k);
            }
        }
    }

    // ================================================================== inverted gravity: the ground floats, then everything comes down at once
    static final class Upheaval extends Obj {
        private static final int FALL = 6;
        final double r, height;
        final float[][] rocks = new float[34][];
        final float[][] dust = new float[320][];
        final double[] ground;
        final Style style = Real.style(16);

        Upheaval(Vec3 pos, double r, double height, int life) {
            super(pos, life);
            this.r = r;
            this.height = height;
            this.ground = new double[this.rocks.length];
            for (int i = 0; i < this.rocks.length; i++) {
                double d = Math.sqrt((i + 0.5) / this.rocks.length) * r, a = i * 2.39996 + rnd.nextFloat() * 0.4;
                float size = (float) (Mth.clamp(r / 14, 0.28, 1.1) * (0.7 + Math.pow(rnd.nextFloat(), 2.2) * 2.9)) * (d < r * 0.35 ? 1.25F : 1);
                this.rocks[i] = new float[] {(float) (Math.cos(a) * d), (float) (Math.sin(a) * d), size, 0.35F + rnd.nextFloat() * 0.65F, rnd.nextFloat() * 6.28F, rnd.nextFloat() * Math.min(22, life * 0.2F),
                    (rnd.nextFloat() - 0.5F) * 0.05F, rnd.nextFloat() * 50};
                this.ground[i] = Math.min(pos.y + 4, Math.max(pos.y - 6, Real.groundY(pos.x + this.rocks[i][0], pos.z + this.rocks[i][1], pos.y)));
            }
            for (int i = 0; i < this.dust.length; i++) {
                this.dust[i] = new float[] {rnd.nextFloat() * Mth.TWO_PI, (float) Math.sqrt(rnd.nextFloat()), rnd.nextFloat(), rnd.nextFloat() * Mth.TWO_PI, rnd.nextInt(16), 0.7F + rnd.nextFloat() * 0.7F};
            }
        }

        /** height of rock i above the ground */
        private double lift(float[] q, float age) {
            float start = q[5], k = sat((age - start) / (this.life * 0.62F));
            double up = this.height * q[3] * (1 - Math.pow(1 - k, 2.2)) + Math.sin(age * 0.06 + q[4]) * 0.5 * k;
            float fall = sat((age - (this.life - FALL)) / FALL);
            return up * (1 - fall * fall);
        }

        @Override
        void solid(Ctx c) {
            float age = t(c);
            float[] tint = {Math.max(0.55F, c.day) * 1.25F, Math.max(0.55F, c.day) * 1.22F, Math.max(0.6F, c.day) * 1.3F};
            for (int i = 0; i < this.rocks.length; i++) {
                float[] q = this.rocks[i];
                double y = lift(q, age);
                if (age < q[5]) {
                    continue;
                }
                double spin = age * 0.004 * q[3], ca = Math.cos(spin), sa = Math.sin(spin);
                Vec3 p = new Vec3(this.pos.x + q[0] * ca - q[1] * sa, this.ground[i] + y - q[2] * 0.5 * sat(1 - y / 2), this.pos.z + q[0] * sa + q[1] * ca);
                if (p.distanceTo(c.cam) < q[2] * 1.7 + 0.5) {
                    continue;
                }
                boolean big = q[2] > 2;
                Real.blob(c, Real.ROCK, p.subtract(c.cam), new Vec3(q[2], q[2] * (0.62 + 0.3 * q[3]), q[2] * 0.9), big ? 18 : 10, big ? 30 : 16, q[4] + age * q[6], c.sun, 0.38F, tint, 1, 0, false, 0.17F, q[7]);
            }
        }

        @Override
        void volume(Ctx c) {
            float age = t(c), in = sat(age / 14F), fall = sat((age - (this.life - FALL)) / FALL);
            for (float[] f : this.dust) {
                double ph = (f[2] + age * 0.011) % 1.0, a = f[0] + age * 0.006, d = f[1] * this.r * (1.05 - 0.2 * ph);
                c.hot(this.pos.x + Math.cos(a) * d, this.pos.y + ph * this.height * 1.15 * (1 - fall), this.pos.z + Math.sin(a) * d, (0.7 + ph * 1.7) * f[5], f[3] + age * 0.01F, (int) f[4], 0, this.style,
                    0.75F, (float) (0.34 * Math.sin(Math.PI * Math.min(1, ph * 1.1))) * in);
            }
            // crumbs trailing under the bigger pieces
            for (int i = 0; i < this.rocks.length; i++) {
                float[] q = this.rocks[i];
                double y = lift(q, age);
                if (y < 1 || q[2] < 1.2) {
                    continue;
                }
                for (int j = 0; j < 5; j++) {
                    double ph = (j / 5.0 + age * 0.02 + q[4]) % 1.0;
                    c.hot(this.pos.x + q[0] + Math.cos(j * 2.4 + q[4]) * q[2] * 0.6, this.ground[i] + y - q[2] * 0.5 - ph * Math.min(6, y), this.pos.z + q[1] + Math.sin(j * 2.4 + q[4]) * q[2] * 0.6,
                        q[2] * (0.25 + ph * 0.4), q[4] + j, j * 3, 0, this.style, 0.6F, (float) (0.35 * (1 - ph)));
                }
            }
        }
    }
}
