package com.katanaslendarias.client.fx;

import static com.katanaslendarias.client.fx.Real.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Three giant serpents around the target of the Venom ultimate; they strike in the same rhythm as the server's bites. */
final class RealHydra extends Real.Obj {
    RealHydra(Vec3 pos, int life) {
        super(pos, life);
    }

    /** negative = coiling back, 1 = jaws on the target */
    private static double strike(int k, float age) {
        double best = 0;
        for (int n = k; n < 8; n += 3) {
            double d = age - (29 + n * 22.8);
            if (d > -9 && d < 0) {
                best = -0.35 * Math.sin((d + 9) / 9 * Math.PI);
            } else if (d >= 0 && d < 16) {
                best = d < 3.5 ? d / 3.5 : 1 - Math.pow((d - 3.5) / 12.5, 1.5);
            }
        }
        return best;
    }

    @Override
    void solid(Ctx c) {
        float age = t(c);
        double up = Mth.clamp(age / 16F, 0, 1), e = up * up * (3 - 2 * up) * Mth.clamp((this.life - age) / 14F, 0, 1);
        if (e < 0.02) {
            return;
        }
        for (int k = 0; k < 3; k++) {
            neck(c, age, k, e);
        }
    }

    private void neck(Ctx c, float age, int k, double e) {
        double a = k * Math.PI * 2 / 3 + 0.4, st = strike(k, age), s = Math.max(0, st), sway = Math.sin(age * 0.09 + k * 2) * 1.6;
        Vec3 out = new Vec3(Math.cos(a), 0, Math.sin(a)), side = new Vec3(-out.z, 0, out.x);
        Vec3 base = this.pos.add(out.scale(9)).add(0, -2, 0);
        Vec3 rest = this.pos.add(out.scale(7.5 - Math.min(0, st) * 6)).add(side.scale(sway)).add(0, 11 + Math.sin(age * 0.07 + k) * 0.8, 0);
        Vec3 hit = this.pos.add(out.scale(1.2)).add(0, 1.4, 0);
        Vec3 head = base.lerp(rest.lerp(hit, s * s * (3 - 2 * s)), e);
        Vec3 c1 = base.add(out.scale(3)).add(side.scale(sway * -1.5)).add(0, 8 * e, 0), c2 = head.add(out.scale(6 - 2 * s)).add(0, 3.5 * e, 0);
        int rows = 30, seg = 14;
        float lum = 0.35F + 0.65F * c.day;
        Vec3[] line = new Vec3[rows + 1];
        for (int i = 0; i <= rows; i++) {
            double u = i / (double) rows, v = 1 - u;
            line[i] = base.scale(v * v * v).add(c1.scale(3 * v * v * u)).add(c2.scale(3 * v * u * u)).add(head.scale(u * u * u));
        }
        Vec3[][] p = new Vec3[rows + 1][seg + 1], n = new Vec3[rows + 1][seg + 1];
        for (int i = 0; i <= rows; i++) {
            Vec3 d = line[Math.min(rows, i + 1)].subtract(line[Math.max(0, i - 1)]).normalize(), n1 = d.cross(side).normalize(), n2 = d.cross(n1);
            double w = (1.75 - 0.95 * i / rows) * (1 + 0.05 * Math.sin(i * 0.9 - age * 0.2));
            for (int j = 0; j <= seg; j++) {
                double q = j * Math.PI * 2 / seg;
                n[i][j] = n1.scale(Math.cos(q)).add(n2.scale(Math.sin(q)));
                p[i][j] = line[i].add(n[i][j].scale(w)).subtract(c.cam);
            }
        }
        mesh(c, SCALES, true, 0, (b, pt) -> {
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < seg; j++) {
                    for (int[] q : new int[][] {{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
                        int x = i + q[0], y = j + q[1];
                        double l = (0.4 + 0.75 * Math.max(0, n[x][y].dot(c.sun))) * lum, belly = Math.pow(Math.max(0, n[x][y].dot(out.scale(-1))), 2);
                        vert(b, pt, p[x][y].x, p[x][y].y, p[x][y].z, y / (double) seg * 2, x * 0.55, (0.2 + 0.5 * belly) * l, (0.46 + 0.36 * belly) * l, (0.1 + 0.2 * belly) * l, 1);
                    }
                }
            }
        });
        Vec3 look = (s > 0.1 ? head.subtract(line[rows - 2]) : this.pos.add(0, 1, 0).subtract(head)).normalize();
        skull(c, head, look, Mth.clamp(0.2 + Math.abs(st) * 1.2 + 0.1 * Math.sin(age * 0.2 + k), 0, 1), lum);
    }

    private static void skull(Ctx c, Vec3 head, Vec3 f, double open, float lum) {
        Vec3 r = f.cross(Math.abs(f.y) > 0.98 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), u = r.cross(f).normalize();
        double a = open * 0.55, h = a * 0.45;
        Vec3 fu = f.scale(Math.cos(h)).add(u.scale(Math.sin(h))), uu = u.scale(Math.cos(h)).subtract(f.scale(Math.sin(h)));
        Vec3 fl = f.scale(Math.cos(a)).subtract(u.scale(Math.sin(a))), ul = u.scale(Math.cos(a)).add(f.scale(Math.sin(a)));
        Vec3 top = head.add(u.scale(0.25)), low = head.subtract(u.scale(0.45));
        jaw(c, top, fu, uu, r, 3.2, 1.35, 1.0, rgb(0.2 * lum, 0.5 * lum, 0.1 * lum));
        jaw(c, low, fl, ul, r, 2.7, 1.1, 0.5, rgb(0.16 * lum, 0.38 * lum, 0.09 * lum));
        for (int s = -1; s <= 1; s += 2) {
            ball(c, PLASMA, head.add(fu.scale(0.9)).add(uu.scale(0.85)).add(r.scale(0.85 * s)).subtract(c.cam), 0.27, 8, 12, 0, null, 1, rgb(1.6, 1.3, 0.15), 1, 0, false);
            fang(c, top.add(fu.scale(2.35)).add(r.scale(0.5 * s)).subtract(c.cam), uu.scale(-1.3), r, f, lum);
            fang(c, low.add(fl.scale(2.1)).add(r.scale(0.42 * s)).subtract(c.cam), ul.scale(0.7), r, f, lum);
        }
    }

    private static void fang(Ctx c, Vec3 p, Vec3 d, Vec3 r, Vec3 f, float lum) {
        Vec3 t = p.add(d);
        Vec3[] q = {p.add(r.scale(0.16)), p.add(f.scale(0.16)), p.subtract(r.scale(0.16)), p.subtract(f.scale(0.16))};
        mesh(c, PUFFS, true, 0, (b, pt) -> {
            for (int i = 0; i < 4; i++) {
                double l = (0.78 + 0.07 * i) * lum;
                for (Vec3 x : new Vec3[] {q[i], q[(i + 1) % 4], t, t}) {
                    vert(b, pt, x.x, x.y, x.z, 0.5625, 0.125, l, l * 0.96, l * 0.82, 1);
                }
            }
        });
    }

    /** a tapered half-ellipsoid: upper or lower jaw */
    private static void jaw(Ctx c, Vec3 o, Vec3 f, Vec3 u, Vec3 r, double len, double w, double h, float[] tint) {
        ResourceLocation tex = SCALES;
        int rows = 12, seg = 16;
        Vec3[][] p = new Vec3[rows + 1][seg + 1], n = new Vec3[rows + 1][seg + 1];
        for (int i = 0; i <= rows; i++) {
            double k = i / (double) rows, z = -0.9 + (len + 0.9) * k, s = Math.sqrt(Math.max(0, 1 - Math.pow(2 * k - 1, 6))) * (k < 0.4 ? 1 : 1 - (k - 0.4) * 0.78);
            for (int j = 0; j <= seg; j++) {
                double q = j * Math.PI * 2 / seg;
                Vec3 d = r.scale(Math.cos(q) * w * s).add(u.scale(Math.sin(q) * h * s * (Math.sin(q) < 0 ? 0.45 : 1)));
                n[i][j] = d.lengthSqr() < 1.0E-6 ? f : d.normalize();
                p[i][j] = o.add(f.scale(z)).add(d).subtract(c.cam);
            }
        }
        mesh(c, tex, true, 0, (b, pt) -> {
            for (int i = 0; i < rows; i++) {
                for (int j = 0; j < seg; j++) {
                    for (int[] q : new int[][] {{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
                        int x = i + q[0], y = j + q[1];
                        double l = 0.5 + 0.8 * Math.max(0, n[x][y].dot(c.sun));
                        vert(b, pt, p[x][y].x, p[x][y].y, p[x][y].z, y / (double) seg * 2, x * 0.2, tint[0] * l, tint[1] * l, tint[2] * l, 1);
                    }
                }
            }
        });
    }

    @Override
    void volume(Ctx c) {
        float age = t(c), out = (float) Mth.clamp((this.life - age) / 14F, 0, 1);
        float[] l = Real.style(23).light();
        for (int i = 0; i < 90; i++) {
            double a = i * 2.399 + age * 0.01, d = 9 + (i % 7 - 3) * 0.7, ph = (i * 0.137 + age * 0.012) % 1.0;
            c.puff(this.pos.x + Math.cos(a) * d, this.pos.y + ph * 2.4, this.pos.z + Math.sin(a) * d, 1.6, i, i, false, l[0] * c.day, l[1] * c.day, l[2] * c.day,
                (float) (0.4 * Math.sin(ph * Math.PI)) * out);
        }
    }
}
