package com.katanaslendarias.client.fx;

import static com.katanaslendarias.client.fx.FxDraw.*;

import com.mojang.blaze3d.vertex.BufferBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** All the mod's hand-made effects. Each one draws procedural glowing geometry; nothing uses vanilla particles. */
public abstract class Fx {
    static final RandomSource RNG = RandomSource.create();

    /** core (white-hot), mid (main colour), halo (deep colour) per theme */
    static final float[][][] PALETTE = {
        {{1.0F, 0.97F, 0.82F}, {1.0F, 0.78F, 0.28F}, {1.0F, 0.48F, 0.06F}},   // aurum
        {{1.0F, 0.80F, 0.80F}, {1.0F, 0.12F, 0.18F}, {0.55F, 0.0F, 0.04F}},   // crimson
        {{0.92F, 1.0F, 1.0F}, {0.45F, 0.90F, 1.0F}, {0.10F, 0.40F, 1.0F}},    // storm
        {{0.96F, 0.86F, 1.0F}, {0.72F, 0.36F, 1.0F}, {0.36F, 0.04F, 0.72F}},  // void
        {{1.0F, 1.0F, 1.0F}, {1.0F, 1.0F, 1.0F}, {1.0F, 1.0F, 1.0F}},         // 4: white (impact frames)
        {{0.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 0.0F}},         // 5: black (impact frames / space)
        {{1.0F, 0.9F, 0.6F}, {1.0F, 0.45F, 0.08F}, {0.85F, 0.18F, 0.02F}},    // 6: fire (meteor / nuke)
        {{0.4F, 0.5F, 0.8F}, {0.05F, 0.06F, 0.16F}, {0.02F, 0.02F, 0.08F}},   // 7: night sky
        {{1.0F, 0.85F, 1.0F}, {0.85F, 0.25F, 0.95F}, {0.35F, 0.1F, 0.95F}},   // 8: purple (hollow purple)
        {{1.0F, 1.0F, 1.0F}, {0.55F, 1.0F, 0.75F}, {0.1F, 0.8F, 0.45F}},     // 9: atomic
        {{1.0F, 1.0F, 1.0F}, {0.6F, 0.9F, 1.0F}, {0.2F, 0.5F, 0.9F}},        // 10: frost
        {{1.0F, 0.95F, 0.6F}, {1.0F, 0.45F, 0.05F}, {0.6F, 0.08F, 0.0F}},     // 11: inferno
        {{1.0F, 1.0F, 1.0F}, {0.8F, 0.85F, 0.95F}, {0.3F, 0.35F, 0.5F}},      // 12: silent gate
        {{0.85F, 0.9F, 1.0F}, {0.3F, 0.4F, 1.0F}, {0.05F, 0.05F, 0.3F}},      // 13: gravity
        {{1.0F, 0.9F, 0.7F}, {0.75F, 0.55F, 0.3F}, {0.3F, 0.2F, 0.1F}},       // 14: terra
        {{1.0F, 1.0F, 0.85F}, {0.95F, 0.75F, 0.35F}, {0.3F, 0.7F, 0.45F}},    // 15: dominion
        {{1.0F, 1.0F, 1.0F}, {0.7F, 1.0F, 0.85F}, {0.3F, 0.6F, 0.45F}},       // 16: wind
        {{0.85F, 1.0F, 1.0F}, {0.15F, 0.55F, 0.95F}, {0.02F, 0.15F, 0.45F}},  // 17: tide
        {{1.0F, 0.75F, 0.4F}, {0.6F, 0.58F, 0.55F}, {0.25F, 0.22F, 0.2F}},     // 18: titan
        {{0.6F, 0.5F, 0.8F}, {0.2F, 0.1F, 0.35F}, {0.02F, 0.0F, 0.05F}},      // 19: shadow
        {{0.85F, 1.0F, 0.6F}, {0.3F, 0.8F, 0.25F}, {0.1F, 0.3F, 0.05F}},      // 20: nature
        {{1.0F, 0.9F, 0.5F}, {1.0F, 0.35F, 0.05F}, {0.5F, 0.05F, 0.0F}},      // 21: dragon
        {{1.0F, 0.9F, 1.0F}, {0.75F, 0.45F, 1.0F}, {0.3F, 0.1F, 0.5F}},       // 22: crystal
        {{0.85F, 1.0F, 0.5F}, {0.45F, 0.9F, 0.1F}, {0.15F, 0.3F, 0.0F}},      // 23: venom
        {{1.0F, 1.0F, 1.0F}, {0.8F, 0.85F, 1.0F}, {0.25F, 0.3F, 0.5F}},       // 24: lunar
    };

    final Vec3 pos;
    final int life;
    final float[] core, mid, halo;
    int age;

    Fx(Vec3 pos, int theme, int life) {
        this.pos = pos;
        this.life = Math.max(1, life);
        float[][] p = PALETTE[Math.floorMod(theme, PALETTE.length)];
        this.core = p[0];
        this.mid = p[1];
        this.halo = p[2];
    }

    boolean tick() {
        return ++this.age < this.life;
    }

    float k(float partial) {
        return Mth.clamp((this.age + partial) / this.life, 0.0F, 1.0F);
    }

    /** additive glow pass */
    void add(BufferBuilder b, Vec3 cam, float partial, Vec3 camUp, Vec3 camLeft) {
    }

    /** normal alpha pass (dark things) */
    void alpha(BufferBuilder b, Vec3 cam, float partial, Vec3 camUp, Vec3 camLeft) {
    }

    boolean hasAlpha() {
        return false;
    }

    // ================================================================ crescent slash
    static final class Slash extends Fx {
        final Vec3 fwd, side;
        final float radius;

        Slash(Vec3 pos, Vec3 dir, float tiltDeg, float radius, int theme, int life) {
            super(pos, theme, life);
            Vec3 f = dir.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : dir.normalize();
            Vec3 s = f.cross(new Vec3(0, 1, 0));
            if (s.lengthSqr() < 1.0E-6) {
                s = new Vec3(1, 0, 0);
            }
            s = s.normalize();
            Vec3 up = s.cross(f).normalize();
            double t = Math.toRadians(tiltDeg);
            this.fwd = f;
            this.side = s.scale(Math.cos(t)).add(up.scale(Math.sin(t)));
            this.radius = radius;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 camUp, Vec3 camLeft) {
            float age = this.age + partial;
            float reveal = Mth.clamp(age / 2.2F, 0, 1);
            float k = k(partial);
            float fade = (float) Math.pow(1 - k, 1.6);
            double r = this.radius * (1 + 0.18 * ease(k));
            double w = this.radius * 0.32 * (1 - 0.5 * k);
            Vec3 c = this.pos.subtract(cam);
            int seg = 28;
            double from = -105, to = 105;
            double head = from + (to - from) * reveal;
            Vec3 pOut = null, pIn = null, pMid = null;
            float pa = 0;
            for (int i = 0; i <= seg; i++) {
                double u = i / (double) seg;
                double ang = from + (to - from) * u;
                if (ang > head) {
                    ang = head;
                }
                double rad = Math.toRadians(ang);
                Vec3 dir = this.fwd.scale(Math.cos(rad)).add(this.side.scale(Math.sin(rad)));
                double prof = Math.pow(Math.sin(Math.PI * u), 0.75);
                Vec3 out = c.add(dir.scale(r));
                Vec3 mid = c.add(dir.scale(r - w * prof * 0.35));
                Vec3 in = c.add(dir.scale(r - w * prof));
                // brighter towards the leading edge
                float a = fade * (float) (0.35 + 0.65 * u) * (float) prof;
                if (pOut != null) {
                    v(b, pOut, this.core, pa);
                    v(b, out, this.core, a);
                    v(b, mid, this.mid, a * 0.9F);
                    v(b, pMid, this.mid, pa * 0.9F);
                    v(b, pMid, this.mid, pa * 0.9F);
                    v(b, mid, this.mid, a * 0.9F);
                    v(b, in, this.halo, 0);
                    v(b, pIn, this.halo, 0);
                }
                pOut = out;
                pIn = in;
                pMid = mid;
                pa = a;
            }
        }
    }

    // ================================================================ impact star + cut line + sparks
    static final class Hit extends Fx {
        final Vec3 cutDir;
        final float size;

        Hit(Vec3 pos, Vec3 attackerFwd, float size, int theme, int life) {
            super(pos, theme, life);
            Vec3 f = attackerFwd.lengthSqr() < 1.0E-6 ? new Vec3(0, 0, 1) : attackerFwd.normalize();
            Vec3 s = f.cross(new Vec3(0, 1, 0)).normalize();
            double t = (RNG.nextDouble() - 0.5) * 1.6;
            this.cutDir = s.scale(Math.cos(t)).add(new Vec3(0, Math.sin(t), 0)).normalize();
            this.size = size;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float k = k(partial);
            float fade = (float) Math.pow(1 - k, 1.2);
            float grow = this.size * (0.7F + 0.5F * ease(k));
            Vec3 c = this.pos.subtract(cam);
            spike(b, c, left, up, grow * 1.1F, grow * 0.05F, this.core, this.mid, fade);
            spike(b, c, up, left, grow * 0.6F, grow * 0.045F, this.core, this.mid, fade);
            Vec3 d1 = left.add(up).normalize();
            Vec3 d2 = left.subtract(up).normalize();
            spike(b, c, d1, d2, grow * 0.32F, grow * 0.03F, this.core, this.mid, fade * 0.7F);
            spike(b, c, d2, d1, grow * 0.32F, grow * 0.03F, this.core, this.mid, fade * 0.7F);
            glow(b, c, left, up, grow * 0.35F, this.mid, fade * 0.55F);
            // the cut itself: a razor line through the target that snaps open and thins out
            float cutLen = this.size * 1.6F * ease(Math.min(1, k * 3));
            float cutW = this.size * 0.07F * (1 - k);
            line(b, c.subtract(this.cutDir.scale(cutLen)), c.add(this.cutDir.scale(cutLen)), cutW + 0.01F, this.core, this.mid, fade, fade);
        }
    }

    // ================================================================ big crossing cuts (crimson finale)
    static final class CutX extends Fx {
        final Vec3 a1, a2;
        final float size;

        CutX(Vec3 pos, float size, int theme, int life) {
            super(pos, theme, life);
            double t = RNG.nextDouble() * Math.PI;
            this.a1 = new Vec3(Math.cos(t), 0.9, Math.sin(t)).normalize();
            this.a2 = new Vec3(-Math.sin(t), -0.9, Math.cos(t)).normalize();
            this.size = size;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float k = k(partial);
            float fade = (float) Math.pow(1 - k, 1.3);
            Vec3 c = this.pos.subtract(cam);
            float open1 = ease(Math.min(1, k * 4));
            float open2 = ease(Mth.clamp(k * 4 - 0.4F, 0, 1));
            float w = this.size * 0.09F * (1 - k * 0.8F);
            line(b, c.subtract(this.a1.scale(this.size * open1)), c.add(this.a1.scale(this.size * open1)), w, this.core, this.mid, fade, fade);
            if (open2 > 0) {
                line(b, c.subtract(this.a2.scale(this.size * open2)), c.add(this.a2.scale(this.size * open2)), w, this.core, this.mid, fade, fade);
            }
            glow(b, c, left, up, this.size * 0.55F * (1 - k), this.mid, fade * 0.6F);
            glow(b, c, left, up, this.size * 0.25F, this.core, fade * 0.8F);
        }
    }

    // ================================================================ shockwave ring
    static final class Ring extends Fx {
        final Vec3 u, w;
        final float radius;

        Ring(Vec3 pos, Vec3 normal, float radius, int theme, int life) {
            super(pos, theme, life);
            Vec3 n = normal.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : normal.normalize();
            this.u = perp(n);
            this.w = n.cross(this.u).normalize();
            this.radius = radius;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float k = k(partial);
            float fade = (float) Math.pow(1 - k, 1.4);
            double r = this.radius * ease(k);
            double th = (0.15 + this.radius * 0.08) * (1 - 0.6 * k) + 0.05;
            Vec3 c = this.pos.subtract(cam);
            ring(b, c, this.u, this.w, r, th, this.halo, this.core, 0.9F * fade, 64);
            ring(b, c, this.u, this.w, r * 0.82, th * 2.2, this.halo, this.mid, 0.35F * fade, 48);
        }
    }

    // ================================================================ pillar of light
    static final class Pillar extends Fx {
        final float height, radius;

        Pillar(Vec3 pos, float height, float radius, int theme, int life) {
            super(pos, theme, life);
            this.height = height;
            this.radius = radius;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float k = k(partial);
            float fade = Mth.clamp(Math.min(k * 6, (1 - k) * 3), 0, 1);
            float pulse = 0.85F + 0.15F * Mth.sin((this.age + partial) * 0.9F);
            Vec3 c = this.pos.subtract(cam);
            double r = this.radius * pulse * (0.6 + 0.4 * ease(Math.min(1, k * 5)));
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 4;
                Vec3 s = new Vec3(Math.cos(a) * r, 0, Math.sin(a) * r);
                Vec3 top = c.add(0, this.height, 0);
                v(b, c.subtract(s), this.halo, 0);
                v(b, c, this.core, fade);
                v(b, top, this.mid, 0);
                v(b, top.subtract(s), this.halo, 0);
                v(b, c, this.core, fade);
                v(b, c.add(s), this.halo, 0);
                v(b, top.add(s), this.halo, 0);
                v(b, top, this.mid, 0);
            }
            glow(b, c.add(0, 0.05, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), (float) r * 4, this.mid, fade * 0.6F);
        }
    }

    // ================================================================ the golden gate (rune circle with sword portals)
    static final class Gate extends Fx {
        final float radius;
        final Vec3 bu, bw;
        final double[] glyphs = new double[96];

        Gate(Vec3 pos, Vec3 normal, float radius, int theme, int life) {
            super(pos, theme, life);
            this.radius = radius;
            Vec3 n = normal.lengthSqr() < 1.0E-6 ? new Vec3(0, 1, 0) : normal.normalize();
            this.bu = perp(n);
            this.bw = n.cross(this.bu).normalize();
            for (int i = 0; i < this.glyphs.length; i++) {
                this.glyphs[i] = RNG.nextDouble();
            }
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float age = this.age + partial;
            float appear = ease(Math.min(1, age / 10F));
            float fade = Mth.clamp((this.life - age) / 10F, 0, 1);
            float a = fade;
            double R = this.radius * appear;
            Vec3 c = this.pos.subtract(cam);
            double rot = age * 0.012;
            Vec3 ux = this.bu.scale(Math.cos(rot)).add(this.bw.scale(Math.sin(rot)));
            Vec3 uz = this.bu.scale(-Math.sin(rot)).add(this.bw.scale(Math.cos(rot)));
            Vec3 vx = this.bu.scale(Math.cos(-rot * 1.6)).add(this.bw.scale(Math.sin(-rot * 1.6)));
            Vec3 vz = this.bu.scale(-Math.sin(-rot * 1.6)).add(this.bw.scale(Math.cos(-rot * 1.6)));
            // underglow
            disc(b, c, ux, uz, R * 1.15, this.halo, 0.25F * a, 48);
            // rings
            ring(b, c, ux, uz, R, 0.22, this.halo, this.core, a, 96);
            ring(b, c, ux, uz, R * 0.9, 0.12, this.halo, this.mid, a, 96);
            ring(b, c, vx, vz, R * 0.62, 0.16, this.halo, this.core, a, 80);
            ring(b, c, vx, vz, R * 0.55, 0.08, this.halo, this.mid, a * 0.8F, 64);
            ring(b, c, ux, uz, R * 0.22, 0.14, this.halo, this.core, a, 40);
            // rune glyphs between R*0.9 and R
            int n = this.glyphs.length / 2;
            for (int i = 0; i < n; i++) {
                double ang = i * Math.PI * 2 / n;
                double g = this.glyphs[i * 2];
                double h = this.glyphs[i * 2 + 1];
                Vec3 radial = ux.scale(Math.cos(ang)).add(uz.scale(Math.sin(ang)));
                Vec3 tang = ux.scale(-Math.sin(ang)).add(uz.scale(Math.cos(ang)));
                Vec3 base = c.add(radial.scale(R * 0.95));
                double sz = R * 0.035;
                Vec3 p0 = base.add(radial.scale(-sz)).add(tang.scale((g - 0.5) * sz * 2));
                Vec3 p1 = base.add(radial.scale(sz)).add(tang.scale((h - 0.5) * sz * 2));
                line(b, p0, p1, 0.035F, this.core, this.mid, a, a);
                if (g > 0.5) {
                    line(b, base.add(tang.scale(-sz)), base.add(tang.scale(sz)), 0.03F, this.core, this.mid, a * 0.8F, a * 0.8F);
                }
            }
            // spokes
            for (int i = 0; i < 24; i++) {
                double ang = i * Math.PI * 2 / 24;
                Vec3 d = vx.scale(Math.cos(ang)).add(vz.scale(Math.sin(ang)));
                line(b, c.add(d.scale(R * 0.22)), c.add(d.scale(R * 0.55)), 0.04F, this.core, this.mid, a * 0.9F, a * 0.3F);
            }
            // hexagram
            for (int tri = 0; tri < 2; tri++) {
                for (int i = 0; i < 3; i++) {
                    double a0 = tri * Math.PI / 3 + i * Math.PI * 2 / 3;
                    double a1 = tri * Math.PI / 3 + (i + 1) * Math.PI * 2 / 3;
                    Vec3 p0 = c.add(vx.scale(Math.cos(a0) * R * 0.6)).add(vz.scale(Math.sin(a0) * R * 0.6));
                    Vec3 p1 = c.add(vx.scale(Math.cos(a1) * R * 0.6)).add(vz.scale(Math.sin(a1) * R * 0.6));
                    line(b, p0, p1, 0.06F, this.core, this.mid, a, a);
                }
            }
            // sword portals: glowing discs with ripples
            for (int i = 0; i < 16; i++) {
                double ang = i * Math.PI * 2 / 16 + 0.2;
                Vec3 pc = c.add(ux.scale(Math.cos(ang) * R * 0.76)).add(uz.scale(Math.sin(ang) * R * 0.76));
                float pr = (float) (R * 0.06);
                disc(b, pc, ux, uz, pr * 1.6, this.core, 0.9F * a, 16);
                float rip = ((age * 0.08F) + i * 0.137F) % 1F;
                ring(b, pc, ux, uz, pr * (1.2 + rip * 2.2), 0.08, this.halo, this.mid, a * (1 - rip), 20);
                ring(b, pc, ux, uz, pr * 1.25, 0.06, this.halo, this.core, a, 20);
            }
        }
    }

    // ================================================================ light streak (iai lines, flight trails)
    static final class Streak extends Fx {
        final Vec3 to;
        final float width;

        Streak(Vec3 from, Vec3 to, float width, int theme, int life) {
            super(from, theme, life);
            this.to = to;
            this.width = width;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float k = k(partial);
            float fade = (float) Math.pow(1 - k, 1.5);
            Vec3 p0 = this.pos.subtract(cam);
            Vec3 p1 = this.to.subtract(cam);
            float w = this.width * (1 - 0.7F * k);
            line(b, p0, p1, w * 3.5F, this.mid, this.halo, fade * 0.35F, fade * 0.35F);
            line(b, p0, p1, w, this.core, this.mid, fade * 0.3F, fade);
        }
    }

    // ================================================================ lightning bolt
    static final class Lightning extends Fx {
        final Vec3 to;
        List<Vec3> pts = new ArrayList<>();
        List<List<Vec3>> branches = new ArrayList<>();
        int built = -1;

        Lightning(Vec3 from, Vec3 to, int theme, int life) {
            super(from, theme, life);
            this.to = to;
        }

        void build() {
            this.pts.clear();
            this.branches.clear();
            Vec3 d = this.to.subtract(this.pos);
            Vec3 s1 = perp(d.normalize());
            Vec3 s2 = d.normalize().cross(s1);
            int n = 18;
            for (int i = 0; i <= n; i++) {
                double u = i / (double) n;
                double amp = (i == 0 || i == n) ? 0 : 0.9 * Math.sin(Math.PI * u);
                Vec3 p = this.pos.add(d.scale(u)).add(s1.scale((RNG.nextDouble() - 0.5) * 2 * amp)).add(s2.scale((RNG.nextDouble() - 0.5) * 2 * amp));
                this.pts.add(p);
                if (i > 2 && i < n - 2 && RNG.nextFloat() < 0.18F) {
                    List<Vec3> br = new ArrayList<>();
                    Vec3 q = p;
                    Vec3 dir = d.normalize().scale(0.6).add(s1.scale(RNG.nextDouble() - 0.5)).add(s2.scale(RNG.nextDouble() - 0.5));
                    br.add(q);
                    for (int j = 0; j < 4; j++) {
                        q = q.add(dir.scale(0.6 + RNG.nextDouble() * 0.6)).add(s1.scale((RNG.nextDouble() - 0.5) * 0.5));
                        br.add(q);
                    }
                    this.branches.add(br);
                }
            }
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            if (this.built != this.age / 2) {
                this.built = this.age / 2;
                build();
            }
            float k = k(partial);
            float flick = (this.age % 3 == 1) ? 0.55F : 1.0F;
            float fade = (1 - k) * flick;
            draw(b, this.pts, cam, 0.12F, fade);
            for (List<Vec3> br : this.branches) {
                draw(b, br, cam, 0.06F, fade * 0.7F);
            }
            glow(b, this.to.subtract(cam).add(0, 0.1, 0), left, up, 2.2F, this.mid, fade * 0.6F);
        }

        private void draw(BufferBuilder b, List<Vec3> p, Vec3 cam, float w, float a) {
            for (int i = 1; i < p.size(); i++) {
                Vec3 p0 = p.get(i - 1).subtract(cam);
                Vec3 p1 = p.get(i).subtract(cam);
                line(b, p0, p1, w * 4, this.mid, this.halo, a * 0.4F, a * 0.4F);
                line(b, p0, p1, w, this.core, this.mid, a, a);
            }
        }
    }

    // ================================================================ black hole
    static final class BlackHole extends Fx {
        final float radius;
        final double[] seeds = new double[48];

        BlackHole(Vec3 pos, float radius, int theme, int life) {
            super(pos, theme, life);
            this.radius = radius;
            for (int i = 0; i < this.seeds.length; i++) {
                this.seeds[i] = RNG.nextDouble();
            }
        }

        float scale(float partial) {
            float age = this.age + partial;
            float grow = ease(Math.min(1, age / 6F));
            float shrink = Mth.clamp((this.life - age) / 5F, 0, 1);
            return grow * shrink;
        }

        @Override
        boolean hasAlpha() {
            return true;
        }

        @Override
        void alpha(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float s = scale(partial);
            if (s <= 0.01F) {
                return;
            }
            Vec3 c = this.pos.subtract(cam);
            float[] black = {0.01F, 0.0F, 0.03F};
            double r = this.radius * s;
            int lat = 10, lon = 18;
            for (int i = 0; i < lat; i++) {
                double t0 = Math.PI * i / lat - Math.PI / 2;
                double t1 = Math.PI * (i + 1) / lat - Math.PI / 2;
                for (int j = 0; j < lon; j++) {
                    double p0 = Math.PI * 2 * j / lon;
                    double p1 = Math.PI * 2 * (j + 1) / lon;
                    v(b, c.add(sph(t0, p0, r)), black, 0.97F);
                    v(b, c.add(sph(t0, p1, r)), black, 0.97F);
                    v(b, c.add(sph(t1, p1, r)), black, 0.97F);
                    v(b, c.add(sph(t1, p0, r)), black, 0.97F);
                }
            }
        }

        static Vec3 sph(double t, double p, double r) {
            return new Vec3(Math.cos(t) * Math.cos(p) * r, Math.sin(t) * r, Math.cos(t) * Math.sin(p) * r);
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float s = scale(partial);
            if (s <= 0.01F) {
                return;
            }
            float age = this.age + partial;
            Vec3 c = this.pos.subtract(cam);
            double r = this.radius * s;
            // photon ring facing the camera
            ring(b, c, left, up, r * 1.06, r * 0.25, this.halo, this.core, 0.95F, 48);
            ring(b, c, left, up, r * 1.35, r * 0.4, this.halo, this.mid, 0.45F, 48);
            // tilted accretion disk
            double tilt = Math.toRadians(18);
            Vec3 du = new Vec3(1, 0, 0);
            Vec3 dw = new Vec3(0, Math.sin(tilt), Math.cos(tilt));
            double spin = age * 0.25;
            Vec3 su = du.scale(Math.cos(spin)).add(dw.scale(Math.sin(spin)));
            Vec3 sw = du.scale(-Math.sin(spin)).add(dw.scale(Math.cos(spin)));
            ring(b, c, su, sw, r * 2.0, r * 0.7, this.halo, this.mid, 0.6F, 64);
            ring(b, c, su, sw, r * 1.6, r * 0.3, this.halo, this.core, 0.7F, 64);
            // matter spiralling in
            for (int i = 0; i < this.seeds.length; i++) {
                double ph = (this.seeds[i] + age * 0.035) % 1.0;
                double ang = this.seeds[i] * Math.PI * 2 + ph * 5.0;
                double rr = r * (1.1 + (1 - ph) * 4.5);
                double y = (this.seeds[(i * 7) % this.seeds.length] - 0.5) * r * 1.5 * (1 - ph);
                Vec3 p0 = c.add(Math.cos(ang) * rr, y, Math.sin(ang) * rr);
                Vec3 p1 = c.add(Math.cos(ang - 0.25) * rr * 1.08, y * 1.08, Math.sin(ang - 0.25) * rr * 1.08);
                line(b, p1, p0, 0.05F, this.core, this.mid, 0, (float) ph);
            }
        }
    }

    // ================================================================ expanding light dome
    static final class Dome extends Fx {
        final float radius;

        Dome(Vec3 pos, float radius, int theme, int life) {
            super(pos, theme, life);
            this.radius = radius;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float k = k(partial);
            double r = this.radius * ease(k);
            float a = (float) Math.pow(1 - k, 2.0) * 0.7F;
            Vec3 c = this.pos.subtract(cam);
            int lat = 8, lon = 24;
            for (int i = 0; i < lat; i++) {
                double t0 = Math.PI / 2 * i / lat;
                double t1 = Math.PI / 2 * (i + 1) / lat;
                for (int j = 0; j < lon; j++) {
                    double p0 = Math.PI * 2 * j / lon;
                    double p1 = Math.PI * 2 * (j + 1) / lon;
                    float a0 = a * (float) (1 - i / (double) lat * 0.6);
                    float a1 = a * (float) (1 - (i + 1) / (double) lat * 0.6);
                    v(b, c.add(BlackHole.sph(t0, p0, r)), this.mid, a0);
                    v(b, c.add(BlackHole.sph(t0, p1, r)), this.mid, a0);
                    v(b, c.add(BlackHole.sph(t1, p1, r)), this.core, a1);
                    v(b, c.add(BlackHole.sph(t1, p0, r)), this.core, a1);
                }
            }
            ring(b, c.add(0, 0.1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), r, 0.6 + r * 0.15, this.halo, this.core, a * 1.3F, 64);
            glow(b, c.add(0, r * 0.3, 0), left, up, (float) r * 0.5F, this.core, a);
        }
    }

    // ================================================================ sparks (self-simulated light streaks)
    static final class Sparks extends Fx {
        final List<double[]> s = new ArrayList<>();

        Sparks(Vec3 pos, int count, float speed, int theme, int life) {
            super(pos, theme, life);
            for (int i = 0; i < count; i++) {
                double yaw = RNG.nextDouble() * Math.PI * 2;
                double pitch = (RNG.nextDouble() - 0.3) * Math.PI * 0.7;
                double sp = speed * (0.4 + RNG.nextDouble() * 0.8);
                this.s.add(new double[]{pos.x, pos.y, pos.z, Math.cos(yaw) * Math.cos(pitch) * sp, Math.sin(pitch) * sp, Math.sin(yaw) * Math.cos(pitch) * sp});
            }
        }

        @Override
        boolean tick() {
            for (double[] p : this.s) {
                p[0] += p[3];
                p[1] += p[4];
                p[2] += p[5];
                p[3] *= 0.86;
                p[4] = p[4] * 0.86 - 0.025;
                p[5] *= 0.86;
            }
            return super.tick();
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float fade = 1 - k(partial);
            for (double[] p : this.s) {
                Vec3 h = new Vec3(p[0] + p[3] * partial, p[1] + p[4] * partial, p[2] + p[5] * partial).subtract(cam);
                Vec3 t = h.subtract(p[3] * 2.2, p[4] * 2.2, p[5] * 2.2);
                line(b, t, h, 0.035F, this.core, this.mid, 0, fade);
            }
        }
    }

    // ================================================================ rising aura
    static final class Aura extends Fx {
        final float radius;

        Aura(Vec3 pos, float radius, int theme, int life) {
            super(pos, theme, life);
            this.radius = radius;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float age = this.age + partial;
            float fade = Mth.clamp(Math.min(age / 4F, (this.life - age) / 6F), 0, 1);
            Vec3 c = this.pos.subtract(cam);
            for (int i = 0; i < 18; i++) {
                double ph = ((age * 0.04) + i * 0.0557) % 1.0;
                double ang = i * 2.399 + age * 0.15;
                double r = this.radius * (1 - ph * 0.5);
                Vec3 p0 = c.add(Math.cos(ang) * r, ph * 2.6, Math.sin(ang) * r);
                Vec3 p1 = p0.add(0, 0.45, 0);
                line(b, p0, p1, 0.05F, this.core, this.mid, 0, fade * (float) (1 - ph));
            }
            ring(b, c.add(0, 0.05, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 1), this.radius, 0.25, this.halo, this.mid, fade * 0.8F, 40);
        }
    }

    // ================================================================ giant sun / blood moon / falling star
    static final class Sun extends Fx {
        final Vec3 to;
        final float radius, travel;

        Sun(Vec3 pos, Vec3 to, float radius, float travel, int theme, int life) {
            super(pos, theme, life);
            this.to = to.lengthSqr() < 1.0E-6 ? null : to;
            this.radius = radius;
            this.travel = travel <= 0 ? 0 : travel;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float age = this.age + partial;
            float appear = ease(Math.min(1, age / 8F));
            float fade = Mth.clamp((this.life - age) / 6F, 0, 1);
            Vec3 p = this.pos;
            if (this.to != null && this.travel > 0) {
                float k = Mth.clamp(age / (this.life * this.travel), 0, 1);
                p = this.pos.add(this.to.subtract(this.pos).scale(k * k));
            }
            Vec3 c = p.subtract(cam);
            float r = this.radius * appear * (0.96F + 0.04F * Mth.sin(age * 0.6F));
            float a = fade;
            glow(b, c, left, up, r * 3.2F, this.halo, 0.35F * a);
            glow(b, c, left, up, r * 1.9F, this.mid, 0.6F * a);
            disc(b, c, left, up, r, this.core, a, 32);
            disc(b, c, left, up, r * 0.7, this.core, a, 24);
            ring(b, c, left, up, r * 1.08, r * 0.18, this.halo, this.core, a, 48);
            double rot = age * 0.03;
            for (int i = 0; i < 16; i++) {
                double ang = rot + i * Math.PI * 2 / 16;
                Vec3 d = left.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
                Vec3 s = left.scale(-Math.sin(ang)).add(up.scale(Math.cos(ang)));
                float len = r * (i % 2 == 0 ? 2.6F : 1.8F);
                spike(b, c.add(d.scale(r * 0.9)), d, s, len, r * 0.06F, this.core, this.mid, a * 0.8F);
            }
            if (this.to != null) {
                // comet tail back towards where it came from
                Vec3 back = this.pos.subtract(p);
                if (back.lengthSqr() > 1.0E-4) {
                    line(b, c, c.add(back.normalize().scale(r * 6)), r * 0.7F, this.core, this.mid, a, 0);
                }
            }
        }
    }

    // ================================================================ the sky filling with portals (TikTok)
    static final int WALL_PORTALS = com.katanaslendarias.net.FxShapes.WALL_PORTALS;

    static final class PortalWall extends Fx {
        final Vec3 fwd;
        final float radius;
        final Vec3[] pts = new Vec3[WALL_PORTALS];

        PortalWall(Vec3 pos, Vec3 fwd, float radius, int theme, int life) {
            super(pos, theme, life);
            this.fwd = fwd;
            this.radius = radius;
            for (int i = 0; i < WALL_PORTALS; i++) {
                this.pts[i] = com.katanaslendarias.net.FxShapes.portalPoint(pos, fwd, radius, i, WALL_PORTALS);
            }
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float age = this.age + partial;
            float fade = Mth.clamp((this.life - age) / 10F, 0, 1);
            for (int i = 0; i < WALL_PORTALS; i++) {
                float born = i / (float) WALL_PORTALS * 22F;
                float k = Mth.clamp((age - born) / 5F, 0, 1);
                if (k <= 0) {
                    continue;
                }
                Vec3 p = this.pts[i];
                Vec3 n = this.pos.add(0, 1.5, 0).subtract(p).normalize();
                Vec3 u = perp(n);
                Vec3 w = n.cross(u).normalize();
                Vec3 c = p.subtract(cam);
                float r = 1.4F * ease(k);
                float a = fade * k;
                disc(b, c, u, w, r * 1.3, this.core, 0.95F * a, 12);
                ring(b, c, u, w, r * 1.45, 0.12, this.halo, this.mid, a, 16);
                float rip = ((age * 0.07F) + i * 0.173F) % 1F;
                ring(b, c, u, w, r * (1.6 + rip * 1.6), 0.1, this.halo, this.mid, a * (1 - rip) * 0.7F, 16);
            }
        }
    }

    // ================================================================ golden vortex
    static final class Spiral extends Fx {
        final float radius;

        Spiral(Vec3 pos, float radius, int theme, int life) {
            super(pos, theme, life);
            this.radius = radius;
        }

        @Override
        void add(BufferBuilder b, Vec3 cam, float partial, Vec3 up, Vec3 left) {
            float age = this.age + partial;
            float fade = Mth.clamp(Math.min(age / 5F, (this.life - age) / 6F), 0, 1);
            Vec3 c = this.pos.subtract(cam);
            double spin = age * 0.22;
            for (int arm = 0; arm < 4; arm++) {
                Vec3 prev = null;
                for (int i = 0; i <= 40; i++) {
                    double t = i / 40.0;
                    double ang = spin + arm * Math.PI / 2 + t * 7.0;
                    double r = this.radius * (1 - t) * (0.9 + 0.1 * Math.sin(age * 0.3 + arm));
                    Vec3 p = c.add(Math.cos(ang) * r, -t * this.radius * 0.25, Math.sin(ang) * r);
                    if (prev != null) {
                        line(b, prev, p, 0.08F + (float) (0.18 * (1 - t)), this.core, this.mid, fade * (float) t, fade * (float) t);
                    }
                    prev = p;
                }
            }
            for (int i = 0; i < 60; i++) {
                double ph = ((age * 0.05) + i * 0.0613) % 1.0;
                double ang = spin * 1.4 + i * 2.399;
                double r = this.radius * (1 - ph);
                Vec3 p0 = c.add(Math.cos(ang) * r, -ph * this.radius * 0.25, Math.sin(ang) * r);
                Vec3 p1 = c.add(Math.cos(ang - 0.3) * r * 1.05, -ph * this.radius * 0.25, Math.sin(ang - 0.3) * r * 1.05);
                line(b, p1, p0, 0.05F, this.core, this.mid, 0, fade * (float) ph);
            }
            glow(b, c, left, up, this.radius * 0.35F, this.core, fade * 0.8F);
        }
    }
}
