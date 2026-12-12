package com.katanaslendarias.client.fx;

import static com.katanaslendarias.client.fx.Real.*;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** The realistic effects: falling moon and rocks, explosions up to a mushroom cloud, tsunami, tornado, black hole, spikes, storm. */
final class RealFx {
    private RealFx() {
    }

    /** 0 angle, 1 phase, 2 radius (area-uniform), 3 uniform, 4 rotation, 5 frame, 6 size, 7 gaussian */
    private static float[][] seeds(RandomSource rnd, int n) {
        float[][] o = new float[n][];
        for (int i = 0; i < n; i++) {
            o[i] = new float[] {rnd.nextFloat() * Mth.TWO_PI, rnd.nextFloat() * Mth.TWO_PI, (float) Math.sqrt(rnd.nextFloat()), rnd.nextFloat(), rnd.nextFloat() * Mth.TWO_PI,
                rnd.nextInt(16), 0.7F + rnd.nextFloat() * 0.65F, (float) rnd.nextGaussian()};
        }
        return o;
    }

    private static float sat(double v) {
        return (float) Mth.clamp(v, 0, 1);
    }

    // ================================================================== falling bodies: moon, meteors, boulders, plasma orbs
    static final class Body extends Obj {
        enum Kind { MOON, METEOR, ROCK, BLOODMOON, ORB }

        final Kind kind;
        final Vec3 to;
        final float radius;
        final double travel;
        final boolean hero;
        final Style style;
        final float[] tint;
        final float[][] fx;

        Body(Kind kind, Vec3 pos, Vec3 to, float radius, float travelFraction, int palette, int life) {
            super(pos, life);
            this.kind = kind;
            this.to = to.lengthSqr() < 1.0E-6 || travelFraction <= 0 ? null : to;
            this.radius = radius;
            this.travel = Math.max(1, this.life * Math.min(1, travelFraction));
            this.hero = this.to != null && kind != Kind.ORB && radius >= 3;
            this.style = Real.style(kind == Kind.MOON ? 24 : kind == Kind.METEOR ? 25 : palette);
            this.tint = kind == Kind.ORB ? Fx.PALETTE[Math.floorMod(palette, Fx.PALETTE.length)][1] : kind == Kind.BLOODMOON ? rgb(1, 0.2, 0.15) : rgb(1, 1, 1);
            this.fx = seeds(rnd, kind == Kind.MOON ? 620 : kind == Kind.ORB ? 46 : radius > 3 ? 280 : 70);
        }

        boolean travelling(float partial) {
            return this.to != null && this.age + partial <= this.travel;
        }

        Vec3 centre(float age) {
            if (this.to == null) {
                return this.pos;
            }
            if (this.kind == Kind.MOON) {
                // it leaves the sky when the night has fallen and grows evenly in the eye, from a disc to the whole sky
                double k = Mth.clamp((age - NightSky.DUSK) / (this.travel - NightSky.DUSK), 0, 1), q = Math.exp(-1.7);
                return this.to.add(this.pos.subtract(this.to).scale((Math.exp(-1.7 * k) - q) / (1 - q)));
            }
            double k = Mth.clamp(age / this.travel, 0, 1);
            return this.pos.add(this.to.subtract(this.pos).scale(Math.pow(k, 1.35)));
        }

        boolean gone(float age) {
            return this.to != null && age > this.travel + 1;
        }

        @Override
        void solid(Ctx c) {
            float age = t(c);
            if (gone(age)) {
                return;
            }
            Vec3 p = centre(age).subtract(c.cam);
            float in = sat(age / 8F), out = this.to == null ? sat((this.life - age) / 6F) : 1;
            switch (this.kind) {
                case MOON -> {
                    if (NightSky.active() && !NightSky.detached()) {
                        return;
                    }
                    // lit from over the camera's shoulder so the craters always read; the second pass brings it to sunlight brightness
                    Vec3 sun = c.left.scale(0.75).add(c.up.scale(0.55)).add(c.fwd.scale(-0.55)).normalize();
                    ball(c, MOON, p, this.radius, 56, 112, 0.6F + age * 0.0025F, sun, 0.1F, rgb(1, 1, 1), 1, 0, false);
                    ball(c, MOON, p, this.radius * 1.004, 56, 112, 0.6F + age * 0.0025F, sun, 0, rgb(1, 0.98, 0.94), 1, 1, true);
                }
                case BLOODMOON -> ball(c, MOON, p, this.radius * (0.3F + 0.7F * in), 40, 80, age * 0.002F, null, 1, this.tint, in * out * 0.97F, 0, true);
                case METEOR -> blob(c, LAVA, p, new Vec3(this.radius, this.radius * 0.88, this.radius), 22, 40, age * 0.09F, null, 1, this.tint, 1, 0, false, 0.13F, this.radius * 7);
                case ROCK -> blob(c, ROCK, p, new Vec3(this.radius, this.radius * 0.9, this.radius).scale(0.4 + 0.6 * in), 24, 44, age * 0.05F, c.sun, 0.3F, dayTint(c, 1.35), 1, 0, false,
                    0.12F, 5);
                default -> {
                    float r = this.radius * (0.25F + 0.75F * in) * out;
                    ball(c, PLASMA, p, r * 0.93, 26, 52, age * 0.05F, null, 1, this.tint, 1, 0, false);
                    ball(c, PLASMA, p, r, 26, 52, -age * 0.07F, null, 1, rgb(0.35 + this.tint[0] * 0.65, 0.35 + this.tint[1] * 0.65, 0.35 + this.tint[2] * 0.65), 0.85F, 1, true);
                }
            }
        }

        @Override
        void volume(Ctx c) {
            float age = t(c);
            if (this.kind == Kind.BLOODMOON || gone(age)) {
                return;
            }
            Vec3 p = centre(age);
            if (this.kind == Kind.ORB) {
                float s = sat(age / 8F) * (this.to == null ? sat((this.life - age) / 6F) : 1);
                for (float[] f : this.fx) {
                    double ph = (f[3] + age * 0.03) % 1.0, y = Mth.clamp(f[7] * 0.5, -1, 1), q = Math.sqrt(1 - y * y), r = this.radius * (0.9 + ph * 0.8);
                    float a = f[0] + age * 0.06F;
                    c.puff(p.x + Math.cos(a) * q * r, p.y + y * r, p.z + Math.sin(a) * q * r, this.radius * 0.55 * f[6] * s, f[4] + age * 0.03F, (int) f[5], true, this.tint[0], this.tint[1],
                        this.tint[2], (float) (0.34 * (1 - ph)) * s);
                }
                return;
            }
            if (this.to == null) {
                // dust raining off a rock held in the air
                for (float[] f : this.fx) {
                    double ph = (f[3] + age * 0.025) % 1.0;
                    c.hot(p.x + Math.cos(f[0]) * this.radius * f[2], p.y - this.radius * (0.6 + ph * 2), p.z + Math.sin(f[0]) * this.radius * f[2], this.radius * 0.35 * f[6], f[4], (int) f[5], 0,
                        this.style, 0.6F, (float) (0.3 * (1 - ph)));
                }
                return;
            }
            // re-entry: plasma builds on the leading face and streams back into a burning smoke tail
            double k = Mth.clamp(age / this.travel, 0, 1);
            float burn = this.kind == Kind.ROCK ? 0.25F : this.kind == Kind.MOON ? sat((k - 0.55) / 0.4) : 1;
            if (burn <= 0) {
                return;
            }
            Vec3 dir = this.to.subtract(this.pos).normalize();
            Vec3 s1 = dir.cross(Math.abs(dir.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), s2 = dir.cross(s1);
            double tail = this.kind == Kind.MOON ? 3.2 : 9;
            for (float[] f : this.fx) {
                // around the moon only the rim burns: its face stays in sight
                double ph = (f[3] + age * 0.045) % 1.0, th = (this.kind == Kind.MOON ? 0.36 + ph * 0.64 : ph) * 2.2, along, rad;
                if (th < 1) {
                    along = Math.cos(th * Math.PI / 2) * 1.04;
                    rad = Math.sin(th * Math.PI / 2) * 1.06;
                } else {
                    double q = (th - 1) / 1.2;
                    along = -q * tail;
                    rad = 1.06 - q * 0.45 + Math.sin(f[1] + q * 5) * 0.14;
                }
                Vec3 at = p.add(dir.scale(along * this.radius)).add(s1.scale(Math.cos(f[0]) * rad * this.radius)).add(s2.scale(Math.sin(f[0]) * rad * this.radius));
                float heat = (float) (1.08 - ph * 1.25) * (0.75F + 0.25F * burn) * (this.kind == Kind.ROCK ? 0.3F : 1);
                float a = (float) ((th < 1 ? 0.5 : 0.62) * (1 - ph * ph * ph)) * burn * (this.kind == Kind.ROCK ? 1.6F : 1);
                if (this.kind == Kind.MOON) {
                    float cold = (float) Math.max(0, 0.7 - ph * 0.9);
                    c.hot(at.x, at.y, at.z, this.radius * (0.13 + ph * 0.42) * f[6], f[4] + age * 0.02F, (int) f[5], cold, this.style, 0.5F + 0.4F * f[2], a * 0.42F);
                    continue;
                }
                c.hot(at.x, at.y, at.z, this.radius * (0.3 + ph * 0.75) * f[6], f[4] + age * 0.02F, (int) f[5], Math.max(0, heat), this.style, 0.35F + 0.5F * f[2], Math.min(a, 0.7F));
            }
        }
    }

    // ================================================================== the sun of the golden katana
    static final class Sol extends Obj {
        final Vec3 to;
        final float radius, fall;
        final float[][] fx;

        Sol(Vec3 pos, Vec3 to, float radius, float fall, int life) {
            super(pos, life);
            this.to = to;
            this.radius = radius;
            this.fall = fall * life;
            this.fx = seeds(rnd, 520);
        }

        Vec3 centre(float age) {
            double k = Mth.clamp((age - this.fall) / Math.max(1, this.life - this.fall), 0, 1);
            return this.pos.add(this.to.subtract(this.pos).scale(k * k * (0.55 + 0.45 * k)));
        }

        float size(float age) {
            float k = sat(age / (this.fall * 0.92));
            return this.radius * (0.06F + 0.94F * (float) Math.pow(k, 0.8)) * (1 + 0.018F * Mth.sin(age * 0.5F));
        }

        @Override
        void solid(Ctx c) {
            float age = t(c), r = size(age);
            Vec3 p = centre(age).subtract(c.cam);
            ball(c, PLASMA, p, r * 0.97, 40, 80, age * 0.012F, null, 1, rgb(1, 0.66, 0.2), 1, 0, false);
            ball(c, PLASMA, p, r, 40, 80, -age * 0.019F, null, 1, rgb(1, 0.78, 0.36), 0.85F, 1, true);
        }

        @Override
        void volume(Ctx c) {
            float age = t(c), r = size(age), in = sat(age / 10F), drop = sat((age - this.fall) / Math.max(1, this.life - this.fall));
            Vec3 p = centre(age);
            for (int i = 0; i < this.fx.length; i++) {
                float[] f = this.fx[i];
                double y = Mth.clamp(f[7] * 0.5, -1, 1), q = Math.sqrt(1 - y * y), ph = (f[3] + age * (0.012 + 0.012 * f[2])) % 1.0;
                Vec3 n = new Vec3(Math.cos(f[0] + age * 0.01) * q, y, Math.sin(f[0] + age * 0.01) * q);
                if (i < 300) {
                    // corona licking off the surface; it trails behind when the sun falls
                    double d = r * (1.0 + ph * 0.42);
                    c.hot(p.x + n.x * d, p.y + n.y * d + drop * ph * r * 2.2, p.z + n.z * d, r * (0.16 + 0.2 * ph) * f[6], f[4] + age * 0.03F, (int) f[5], (float) (0.98 - ph * 0.6), Real.style(0), 0.6F,
                        (float) (0.42 * Math.sin(Math.PI * Math.min(1, ph + 0.08))) * in);
                } else if (i < 450) {
                    // prominences: arcs of plasma rising and falling back
                    int arc = i % 10;
                    double az = arc * 0.628 + 0.4 * Math.sin(arc * 7.1), tilt = Math.sin(arc * 3.7) * 1.1, u = ((i / 10) / 15.0 + age * 0.016) % 1.0, h = 0.35 + 0.25 * Math.sin(arc * 5.3 + age * 0.05);
                    Vec3 a = new Vec3(Math.cos(az) * Math.cos(tilt), Math.sin(tilt), Math.sin(az) * Math.cos(tilt)), b = new Vec3(-Math.sin(az), 0, Math.cos(az));
                    Vec3 at = a.scale(Math.cos((u - 0.5) * 0.9)).add(b.scale(Math.sin((u - 0.5) * 0.9))).normalize().scale(r * (1 + h * Math.sin(Math.PI * u)));
                    c.hot(p.x + at.x, p.y + at.y, p.z + at.z, r * 0.11 * f[6], f[4], (int) f[5], 0.7F, Real.style(0), 0.6F, 0.6F * in);
                } else {
                    // embers and heat pouring down on the land
                    double fall = ph * (p.y - this.to.y);
                    c.hot(p.x + n.x * r * (0.7 + ph), p.y - r * 0.6 - fall, p.z + n.z * r * (0.7 + ph), r * 0.06 * f[6], f[4] + age * 0.05F, (int) f[5], (float) (0.85 - ph * 0.5), Real.style(0), 0.6F,
                        (float) (0.5 * (1 - ph)) * in);
                }
            }
        }
    }

    private static float[] dayTint(Ctx c, double k) {
        return rgb(c.day * k, c.day * k, c.day * k);
    }

    // ================================================================== explosions, up to a full mushroom cloud
    static final class Blast extends Obj {
        final double r;
        final int tier;
        final Style s;
        final float[][] cap, stem, surge, burst;
        final double[][] rocks;
        final boolean burning;
        final float[] rockTint;

        Blast(Vec3 pos, double r, int tier, int palette) {
            super(pos, tier == 3 ? 380 : tier == 2 ? 190 : 70);
            this.r = r;
            this.tier = tier;
            this.s = Real.style(palette);
            this.cap = seeds(rnd, tier == 3 ? 900 : 0);
            this.stem = seeds(rnd, tier == 3 ? 300 : 0);
            this.surge = seeds(rnd, tier == 3 ? 460 : tier == 2 ? 190 : r > 2 ? 34 : 16);
            this.burst = seeds(rnd, tier == 3 ? 260 : tier == 2 ? 340 : r > 2 ? 56 : 26);
            this.burning = palette == 6 || palette == 11 || palette == 21 || palette == 9 || palette == 0;
            this.rockTint = palette == 24 ? rgb(1.75, 1.75, 1.85) : palette == 10 ? rgb(1.1, 1.3, 1.6) : palette == 22 ? rgb(1.2, 0.8, 1.6) : palette == 17 ? rgb(0.7, 0.9, 1.1) : rgb(1.2, 1.15, 1.05);
            this.rocks = new double[tier == 3 ? 46 : tier == 2 ? 26 : r > 2 ? 7 : 0][];
            for (int i = 0; i < this.rocks.length; i++) {
                double a = rnd.nextDouble() * Math.PI * 2, v = Math.sqrt(r) * (3.2 + rnd.nextDouble() * 4.2), el = 0.65 + rnd.nextDouble() * 0.7;
                this.rocks[i] = new double[] {Math.cos(a) * Math.cos(el) * v, Math.sin(el) * v, Math.sin(a) * Math.cos(el) * v, r * (0.018 + rnd.nextDouble() * 0.035) + 0.12,
                    rnd.nextDouble() * 9};
            }
        }

        @Override
        void solid(Ctx c) {
            float t = t(c) / 20F;
            for (double[] q : this.rocks) {
                double y = q[1] * t - 10 * t * t;
                if (y < -this.r * 0.35 || t > 9) {
                    continue;
                }
                Vec3 p = this.pos.add(q[0] * t, y, q[2] * t).subtract(c.cam);
                boolean lava = this.burning && t < 4;
                float[] tint = lava ? rgb(1, 1, 1) : rgb(this.rockTint[0] * c.day, this.rockTint[1] * c.day, this.rockTint[2] * c.day);
                blob(c, lava ? LAVA : ROCK, p, new Vec3(q[3], q[3] * 0.8, q[3] * 1.1), 7, 11, (float) (t * 4 + q[4]), lava ? null : c.sun, 0.3F, tint, 1, 0, false, 0.2F, (float) q[4]);
            }
        }

        @Override
        void volume(Ctx c) {
            float t = t(c) / 20F, end = this.life / 20F, fade = sat((end - t) / (end * 0.35F));
            if (this.tier == 3) {
                mushroom(c, t, fade);
            }
            surge(c, t, end);
            burst(c, t, end);
            trails(c, t);
        }

        private void mushroom(Ctx c, float t, float fade) {
            double x0 = this.pos.x, y0 = this.pos.y, z0 = this.pos.z, R = this.r * 0.64;
            double rise = 1 - Math.exp(-t * 0.42);
            double H = R * (0.35 + 2.5 * rise);
            double A = R * (0.22 + 0.72 * (1 - Math.exp(-t * 0.5)));
            double B = R * (0.3 + 0.2 * (1 - Math.exp(-t * 0.6)));
            double cool = Math.exp(-t * 0.27);
            for (float[] f : this.cap) {
                // puffs roll around the vortex ring: up through the middle, over the top and down the outside
                double phi = f[1] + t * (1.5 * Math.exp(-t * 0.16) + 0.15) * (1.1 - f[2] * 0.4);
                double rho = B * (0.35 + 0.65 * f[2]);
                double rr = A - Math.cos(phi) * rho, yy = Math.sin(phi) * rho * 0.82;
                if (f[3] > 0.72F) {
                    // fills the dome above the ring
                    double q = (f[3] - 0.72) / 0.28;
                    rr = A * q * 0.9;
                    yy = B * (0.72 + 0.25 * Math.cos(q * Math.PI / 2)) * (0.6 + 0.4 * f[2]);
                }
                double ca = Math.cos(f[0]), sa = Math.sin(f[0]);
                double inner = Mth.clamp((Math.cos(phi) + 0.35) / 1.35, 0, 1);
                float heat = sat(cool * (1.15 + 0.5 * inner) - 0.12 - 0.35 * f[2] * (1 - cool));
                float shade = (float) (0.6 + yy / B * 0.42 + f[7] * 0.07 + 0.14 * (ca * c.sun.x + sa * c.sun.z));
                c.hot(x0 + ca * rr, y0 + H + yy, z0 + sa * rr, R * (0.2 + 0.09 * rise) * f[6], f[4] + t * 0.12F, (int) f[5], heat, this.s, Mth.clamp(shade, 0.04F, 1), 0.86F * fade * sat(t * 5));
            }
            for (float[] f : this.stem) {
                double h = (f[3] + t * 0.16) % 1.0;
                double flare = 0.13 + 0.2 * Math.pow(1 - h, 5) + 0.1 * h * h * h;
                double a = f[0] + t * 0.4 + h * 2, rr = R * flare * (0.55 + 0.6 * f[2]);
                c.hot(x0 + Math.cos(a) * rr, y0 + h * H, z0 + Math.sin(a) * rr, R * 0.13 * f[6] * (1 + 0.7 * Math.pow(1 - h, 4)), f[4] + t * 0.2F, (int) f[5],
                    sat(cool * 1.2 * (0.45 + 0.6 * h) - 0.16), this.s, 0.4F + 0.2F * f[2] + 0.1F * f[7], 0.82F * fade * sat(Math.min(h, 1 - h) * 9) * sat(t * 2.5));
            }
            // thin condensation collar around the rising head
            if (t < 2.6F) {
                double cr = R * (0.6 + 1.5 * t);
                float a = (float) (0.07 * Math.sin(Math.PI * t / 2.6));
                for (int i = 0; i < 180; i++) {
                    double q = i * Math.PI / 90;
                    c.puff(x0 + Math.cos(q) * cr, y0 + H * 0.82, z0 + Math.sin(q) * cr, R * 0.26, i, i * 7, false, c.day, c.day, c.day, a);
                }
            }
        }

        /** ground-hugging dust rolling outwards */
        private void surge(Ctx c, float t, float end) {
            double R = this.r;
            double reach = R * (this.tier == 3 ? 0.45 + 2.0 * (1 - Math.exp(-t * 0.95)) : 0.3 + 1.5 * (1 - Math.exp(-t * 1.6)));
            float fade = sat((end * 0.85F - t) / (end * 0.45F)) * sat(t * 6) * (this.tier == 3 ? 0.55F : 0.6F);
            for (float[] f : this.surge) {
                double rr = reach * (0.45 + 0.55 * f[2]);
                double lift = R * (0.03 + 0.15 * f[3] * Math.min(1.6, t * 0.6)) * (1.15 - f[2] * 0.5);
                float l = Mth.clamp(0.55F + f[3] * 0.5F + f[7] * 0.08F, 0.2F, 1.05F) * c.day;
                c.puff(this.pos.x + Math.cos(f[0]) * rr, this.pos.y + lift, this.pos.z + Math.sin(f[0]) * rr, R * (this.tier == 3 ? 0.17 : 0.24) * f[6] * (0.6 + 0.4 * Math.min(1, t)),
                    f[4] + t * 0.25F, (int) f[5], false, this.s.dust()[0] * l, this.s.dust()[1] * l, this.s.dust()[2] * l, fade);
            }
        }

        /** the first violent burst */
        private void burst(Ctx c, float t, float end) {
            float bl = this.tier == 3 ? 2.6F : end;
            if (t >= bl) {
                return;
            }
            double R = this.r;
            float fade = sat((bl - t) / (bl * 0.6F)) * 0.8F;
            double ex = 1 - Math.exp(-t * (this.tier == 3 ? 2.6 : 3.2)), cool = Math.exp(-t * (this.tier == 3 ? 1.1 : this.tier == 2 ? 1.5 : 2.6));
            for (float[] f : this.burst) {
                double el = Math.asin(f[3]), d = R * (this.tier == 3 ? 0.85 : 1.05) * ex * (0.25 + 0.75 * f[2]) + R * 0.05;
                double y = Math.sin(el) * d * (this.tier == 2 ? 1.35 : 1) + (this.tier == 1 ? 0.5 * t : R * 0.2 * t);
                c.hot(this.pos.x + Math.cos(f[0]) * Math.cos(el) * d, this.pos.y + y, this.pos.z + Math.sin(f[0]) * Math.cos(el) * d, R * (0.15 + 0.17 * ex) * f[6], f[4] + t * 0.3F, (int) f[5],
                    sat(cool * 1.3 - 0.2 * f[2]), this.s, 0.42F + 0.6F * f[3] + 0.07F * f[7], fade);
            }
        }

        /** smoking trails of the thrown rocks */
        private void trails(Ctx c, float t) {
            for (double[] q : this.rocks) {
                for (int i = 0; i < 9; i++) {
                    double tt = t - i * 0.07;
                    if (tt < 0.02 || tt > 5) {
                        break;
                    }
                    double y = q[1] * tt - 10 * tt * tt;
                    if (y > -2) {
                        c.hot(this.pos.x + q[0] * tt, this.pos.y + y, this.pos.z + q[2] * tt, q[3] * (1.2 + i * 0.35), i + (float) q[4], i + (int) q[4],
                            (float) Math.max(0, (this.burning ? 0.75 : 0) - i * 0.12 - t * 0.12), this.s, 0.45F, 0.42F * (1 - i / 9F) * sat(5 - t));
                    }
                }
            }
        }
    }

    // ================================================================== tsunami
    static final class Wave extends Obj {
        final Vec3 to, dir, side;
        final double half, height;
        final float[][] spray;

        Wave(Vec3 pos, Vec3 to, double half, double height, int life) {
            super(pos, life);
            this.to = to;
            this.half = half;
            this.height = height;
            Vec3 d = new Vec3(to.x - pos.x, 0, to.z - pos.z);
            this.dir = d.lengthSqr() < 1.0E-4 ? new Vec3(1, 0, 0) : d.normalize();
            this.side = new Vec3(-this.dir.z, 0, this.dir.x);
            this.spray = seeds(rnd, 700);
        }

        Vec3 base(float age) {
            double u = Mth.clamp(age / (this.life * 0.82), 0, 1);
            return this.pos.add(this.to.subtract(this.pos).scale(u * (0.4 + 0.6 * u)));
        }

        Vec3 crest(float age) {
            return base(age).add(0, this.height * 0.7 * rise(age), 0);
        }

        double rise(float age) {
            double u = Mth.clamp(age / 16F, 0, 1), crash = Mth.clamp((age - this.life * 0.82) / (this.life * 0.18), 0, 1);
            return u * u * (3 - 2 * u) * (1 - crash * crash);
        }

        /** back slope, crest and curl; w along the crest, s from the back foot (0) over the crest (0.62) to the tip (1) */
        Vec3 point(double w, double s, float age) {
            double e = Math.max(0, Math.sin(Math.PI * w));
            double h = this.height * rise(age) * (0.22 + 0.78 * Math.pow(e, 0.7)) * (1 + 0.09 * Math.sin(w * 13 + age * 0.16) + 0.05 * Math.sin(w * 31 - age * 0.21));
            double curl = 0.25 + 0.35 * Mth.clamp(age / this.life, 0, 1) + 0.1 * Math.sin(w * 9 + age * 0.1), x, y;
            if (s < 0.62) {
                double q = s / 0.62;
                x = -2.6 * h * Math.pow(1 - q, 1.5);
                y = h * q * q * (3 - 2 * q);
            } else {
                double q = (s - 0.62) / 0.38, a = q * Math.PI * 1.02;
                x = Math.sin(a) * h * curl + q * h * 0.08;
                y = h * (1 - (1 - Math.cos(a)) * 0.29);
            }
            return base(age).add(this.dir.scale(x - (1 - e) * this.height * 0.6)).add(this.side.scale((w - 0.5) * 2 * this.half)).add(0, y, 0);
        }

        /** the concave face below the curl, down to the trough */
        Vec3 face(double w, double s, float age) {
            Vec3 b = base(age);
            double h = point(w, 0.62, age).y - b.y, e = Math.max(0, Math.sin(Math.PI * w));
            return b.add(this.side.scale((w - 0.5) * 2 * this.half)).add(this.dir.scale(h * (0.95 * Math.pow(s, 2.4) - 0.08 * Math.sin(s * Math.PI)) - (1 - e) * this.height * 0.6))
                .add(0, h * (1 - s), 0);
        }

        @Override
        void solid(Ctx c) {
            float age = t(c);
            if (rise(age) > 0.02) {
                sheet(c, age, false);
                sheet(c, age, true);
            }
        }

        private void sheet(Ctx c, float age, boolean face) {
            int ws = 72, ss = face ? 14 : 24;
            Vec3[][] g = new Vec3[ws + 1][ss + 1];
            double[][][] col = new double[ws + 1][ss + 1][];
            for (int i = 0; i <= ws; i++) {
                for (int j = 0; j <= ss; j++) {
                    g[i][j] = (face ? face(i / (double) ws, j / (double) ss, age) : point(i / (double) ws, j / (double) ss, age)).subtract(c.cam);
                }
            }
            for (int i = 0; i <= ws; i++) {
                for (int j = 0; j <= ss; j++) {
                    Vec3 a = g[Math.min(ws, i + 1)][j].subtract(g[Math.max(0, i - 1)][j]), e = g[i][Math.min(ss, j + 1)].subtract(g[i][Math.max(0, j - 1)]);
                    Vec3 n = a.cross(e).normalize(), v = g[i][j].scale(-1).normalize();
                    if (n.dot(v) < 0) {
                        n = n.scale(-1);
                    }
                    double diff = 0.45 + 0.55 * Math.max(0, n.dot(c.sun)), fres = Math.pow(1 - Math.max(0, n.dot(v)), 3);
                    double spec = Math.pow(Math.max(0, n.dot(v.add(c.sun).normalize())), 40);
                    double s = j / (double) ss;
                    double foam = face ? Math.pow(Mth.clamp(1 - s * 3.2, 0, 1), 1.5) * 0.6 + Math.pow(s, 6) * 0.8 : Mth.clamp((s - 0.5) * 2.6, 0, 1);
                    foam = Mth.clamp(foam * (0.65 + 0.35 * Math.sin(i * 0.9 + age * 0.2)), 0, 1);
                    double thin = face ? 1 - s : s, k = c.day * 1.45;
                    col[i][j] = new double[] {Mth.lerp(foam, (0.03 + 0.10 * thin) * diff + fres * 0.32 + spec, 0.95) * k, Mth.lerp(foam, (0.22 + 0.42 * thin) * diff + fres * 0.42 + spec, 0.98) * k,
                        Mth.lerp(foam, (0.36 + 0.36 * thin) * diff + fres * 0.5 + spec, 1.0) * k};
                }
            }
            mesh(c, WATER, true, 0, (b, pt) -> {
                for (int i = 0; i < ws; i++) {
                    for (int j = 0; j < ss; j++) {
                        for (int[] q : new int[][] {{0, 0}, {1, 0}, {1, 1}, {0, 1}}) {
                            Vec3 p = g[i + q[0]][j + q[1]];
                            double[] x = col[i + q[0]][j + q[1]];
                            vert(b, pt, p.x, p.y, p.z, (i + q[0]) / (double) ws * 5, (j + q[1]) / (double) ss * (face ? 1.5 : 2.5) + age * (face ? -0.03 : 0.02), x[0], x[1], x[2], 0.985);
                        }
                    }
                }
            });
        }

        @Override
        void volume(Ctx c) {
            float age = t(c), in = sat(age / 14F);
            double up = rise(age), crash = Mth.clamp((age - this.life * 0.8) / (this.life * 0.2), 0, 1), h = this.height;
            for (float[] f : this.spray) {
                double ph = (f[3] + age * 0.035) % 1.0, w = f[0] / Mth.TWO_PI;
                float l = (0.8F + 0.2F * f[2]) * c.day;
                if (f[2] < 0.86F) {
                    // spindrift blown off the crest
                    Vec3 p = point(w, 0.7 + 0.4 * f[2], age);
                    double x = (ph * 0.6 - 1.2 * ph * ph) * h;
                    c.puff(p.x + this.dir.x * x, p.y + (ph * 0.5 - ph * ph * 0.35) * h, p.z + this.dir.z * x, h * (0.05 + 0.1 * ph) * f[6], f[4] + age * 0.05F, (int) f[5], false, l, l, l,
                        (float) (0.5 * (1 - ph) * up) * in);
                } else {
                    // white water churning at the foot
                    Vec3 p = face(w, 1, age);
                    double x = ph * h * (0.3 + crash * 1.7);
                    c.puff(p.x + this.dir.x * x, p.y + Math.sin(ph * Math.PI) * h * (0.1 + crash * 0.6), p.z + this.dir.z * x, h * (0.08 + 0.09 * ph + 0.3 * crash) * f[6], f[4] + age * 0.06F, (int) f[5],
                        false, l, l, l, (float) (0.66 * Math.sin(Math.PI * Mth.clamp(ph + 0.12, 0, 1)) * (1 - Math.pow(crash, 4))) * in);
                }
            }
        }
    }

    // ================================================================== tornado
    static final class Tornado extends Obj {
        final double height, top;
        final float[][] dust, junk;

        Tornado(Vec3 pos, double height, double top, int life) {
            super(pos, life);
            this.height = height;
            this.top = top;
            this.dust = seeds(rnd, 2100);
            this.junk = seeds(rnd, 34);
        }

        double radius(double h) {
            return this.top * (0.1 + 0.1 * h + 0.8 * Math.pow(h, 2.6)) + 1.1 * Math.exp(-h * 18);
        }

        Vec3 axis(double h, float age) {
            double w = this.top * 0.55 * h;
            return this.pos.add(Math.sin(h * 3.1 + age * 0.045) * w * 0.6, h * this.height, Math.cos(h * 2.4 + age * 0.038) * w * 0.5);
        }

        float env(float age) {
            return sat(age / 24F) * sat((this.life - age) / 18F);
        }

        @Override
        void solid(Ctx c) {
            float age = t(c), e = env(age);
            for (float[] j : this.junk) {
                double m = 1 + j[2] * 0.7, h = (j[3] + age * 0.006 * m) % 0.8, a = j[0] + age * 0.32 / m, r = radius(h) * m + 1.5, s = (0.2 + j[6] * 0.35) * e;
                Vec3 p = axis(h, age).add(Math.cos(a) * r, 0, Math.sin(a) * r).subtract(c.cam);
                blob(c, ROCK, p, new Vec3(s, s * 0.7, s * 1.2), 6, 9, age * 0.3F + j[4], c.sun, 0.35F, dayTint(c, 1.1), 1, 0, false, 0.2F, j[4]);
            }
        }

        @Override
        void volume(Ctx c) {
            float age = t(c), e = env(age);
            double reach = Mth.clamp(age / 24F, 0, 1);
            for (int i = 0; i < this.dust.length; i++) {
                float[] f = this.dust[i];
                if (i < 1450) {
                    double h = (f[3] + age * 0.0075) % 1.0;
                    if (h < 1 - reach) {
                        continue; // the funnel reaches down from the cloud
                    }
                    double rad = radius(h), a = f[0] + age * 0.42 * Math.pow(this.top * 0.22 / Math.max(rad, this.top * 0.16), 0.75) + h * 7, r = rad * (0.86 + 0.08 * f[7]);
                    Vec3 p = axis(h, age).add(Math.cos(a) * r, 0, Math.sin(a) * r);
                    float g = (float) (0.36 + 0.3 * Math.max(0, Math.cos(a) * c.sun.x + Math.sin(a) * c.sun.z) + 0.1 * f[2] + 0.12 * h) * c.day, brown = (float) Math.pow(1 - h, 3);
                    c.puff(p.x, p.y, p.z, (rad * 0.4 + 0.5) * f[6], (float) -a, (int) f[5], false, g * (1 + 0.12F * brown), g * (0.98F - 0.1F * brown), g * (1 - 0.34F * brown),
                        0.5F * e * sat(h * 14) * sat((1 - h) * 10));
                } else if (i < 1800) {
                    // dust skirt torn off the ground
                    double q = (f[3] + age * 0.02) % 1.0, a = f[0] + age * (0.38 - 0.18 * q), r = this.top * (0.22 + 0.75 * q);
                    float g = (0.42F + 0.22F * f[2]) * c.day;
                    c.puff(this.pos.x + Math.cos(a) * r, this.pos.y + 0.4 + Math.sin(q * Math.PI) * 4 * f[2], this.pos.z + Math.sin(a) * r, this.top * (0.1 + 0.15 * q) * f[6], (float) a, (int) f[5],
                        false, g * 1.12F, g * 0.95F, g * 0.74F, (float) (0.5 * Math.sin(Math.PI * Mth.clamp(q + 0.08, 0, 1))) * e);
                } else {
                    // wall cloud above
                    double r = this.top * (0.4 + 2.6 * f[2]), a = f[0] + age * 0.05 / (0.5 + f[2]);
                    Vec3 x = axis(1, age);
                    float g = (0.15F + 0.16F * f[3]) * c.day;
                    c.puff(x.x + Math.cos(a) * r, x.y + 1 + f[3] * 6 - 4 * Math.exp(-f[2] * 5), x.z + Math.sin(a) * r, this.top * 0.62 * f[6], f[4] + age * 0.01F, (int) f[5], false, g, g * 1.03F,
                        g * 1.1F, 0.72F * e);
                }
            }
        }
    }

    // ================================================================== black hole with accretion disc
    static final class Hole extends Obj {
        final double r, grow;
        final float[][] in;
        final float[] tint;

        Hole(Vec3 pos, double r, double grow, int palette, int life) {
            super(pos, life);
            this.r = r;
            this.grow = grow;
            this.tint = palette == 13 ? rgb(0.72, 0.85, 1.25) : palette == 3 ? rgb(1.05, 0.72, 1.35) : rgb(1, 1, 1);
            this.in = seeds(rnd, r > 1 ? 460 : 80);
        }

        double size(float age) {
            return this.r + this.grow * age / this.life;
        }

        float env(float age) {
            return sat(age / Math.min(10F, this.life * 0.3F)) * sat((this.life - age) / Math.min(6F, this.life * 0.3F));
        }

        @Override
        void solid(Ctx c) {
            float age = t(c);
            double rr = size(age) * env(age);
            if (rr < 0.05) {
                return;
            }
            Vec3 p = this.pos.subtract(c.cam), v = p.scale(-1).normalize();
            ball(c, ROCK, p, rr, 24, 40, 0, null, 1, rgb(0, 0, 0), 1, 0, false);
            Vec3 n = new Vec3(0.28, 0.93, 0.2).normalize(), a = n.cross(new Vec3(0, 0, 1)).normalize();
            ring(c, p, a, n.cross(a), rr * 1.35, rr * 4.2, age * 0.05, v, 0.95F, true);
            // light bent around the shadow: the far side of the disc seen above and below the hole
            Vec3 s = v.cross(n).normalize();
            ring(c, p, s, v.cross(s).normalize(), rr * 1.06, rr * 1.75, -age * 0.06, v, 0.85F, false);
        }

        private void ring(Ctx c, Vec3 p, Vec3 a, Vec3 b2, double r0, double r1, double spin, Vec3 v, float alpha, boolean disc) {
            mesh(c, DISC, false, 1, (b, pt) -> {
                int seg = 72, rad = 5;
                for (int i = 0; i < seg; i++) {
                    for (int j = 0; j < rad; j++) {
                        for (int[] q : new int[][] {{0, 0}, {1, 0}, {1, 1}, {0, 1}}) {
                            double t = (i + q[0]) * Math.PI * 2 / seg, k = (j + q[1]) / (double) rad, ur = (0.37 + 0.62 * k) * 0.5, h = 1.15 - 0.55 * k;
                            // the side of the disc turning towards you is brighter
                            Vec3 vel = a.scale(-Math.sin(t)).add(b2.scale(Math.cos(t)));
                            double dop = disc ? Math.pow(1 + 0.6 * vel.dot(v), 2.2) : 1;
                            Vec3 x = p.add(a.scale(Math.cos(t)).add(b2.scale(Math.sin(t))).scale(r0 + (r1 - r0) * k));
                            vert(b, pt, x.x, x.y, x.z, 0.5 + Math.cos(t - spin) * ur, 0.5 + Math.sin(t - spin) * ur, this.tint[0] * h * dop, this.tint[1] * h * dop, this.tint[2] * h * dop,
                                alpha * Math.min(1, dop) * (disc ? 1 : 1 - k));
                        }
                    }
                }
            });
        }

        @Override
        void volume(Ctx c) {
            float age = t(c), e = env(age);
            double hr = size(age);
            for (float[] f : this.in) {
                double q = (f[3] + age * 0.016) % 1.0, r = hr * (1.2 + 6.5 * Math.pow(1 - q, 1.4)), a = f[0] + 5 * q + age * 0.05;
                float heat = (float) (q * q);
                c.puff(this.pos.x + Math.cos(a) * r, this.pos.y + f[7] * hr * 0.5 * (1 - q) - Math.cos(a) * r * 0.3, this.pos.z + Math.sin(a) * r, hr * (0.34 - 0.2 * q) * f[6],
                    f[4] + age * 0.05F, (int) f[5], heat > 0.3F, this.tint[0] * (0.3F + heat * 0.7F), this.tint[1] * (0.26F + heat * 0.55F), this.tint[2] * (0.3F + heat * 0.5F), 0.3F * e * sat(q * 6));
            }
        }
    }

    // ================================================================== spikes of rock, ice, crystal or roots bursting out of the ground
    static final class Spike extends Obj {
        final double h, r, lean, yaw, seed;
        final int kind;
        final float[][] dust;
        final Style s;

        Spike(Vec3 pos, double h, double r, int palette, int life) {
            super(pos, Math.max(14, life));
            this.h = h;
            this.r = r;
            this.kind = palette == 10 ? 1 : palette == 22 ? 2 : palette == 20 ? 3 : palette == 19 ? 4 : 0;
            this.s = Real.style(palette);
            this.yaw = rnd.nextDouble() * Math.PI * 2;
            this.lean = 0.1 + rnd.nextDouble() * (this.kind == 3 ? 0.5 : 0.22);
            this.seed = rnd.nextDouble() * 10;
            this.dust = seeds(rnd, 9);
        }

        @Override
        void solid(Ctx c) {
            float age = t(c);
            double g = (1 - Math.pow(1 - sat(age / 5F), 3)) * sat((this.life - age) / 8F) * this.h;
            Vec3 o = this.pos.subtract(c.cam);
            float[] tint = this.kind == 1 ? rgb(0.82, 1.0, 1.15) : this.kind == 2 ? rgb(0.85, 0.5, 1.2) : this.kind == 3 ? rgb(0.75, 0.72, 0.4) : this.kind == 4 ? rgb(0.2, 0.15, 0.3) : rgb(1.15, 1.05, 0.95);
            boolean glass = this.kind == 1 || this.kind == 2;
            int sides = this.kind == 3 ? 9 : 6, rows = this.kind == 3 ? 12 : 5;
            Vec3[][] p = new Vec3[rows + 1][sides + 1];
            for (int i = 0; i <= rows; i++) {
                double k = i / (double) rows, bend = this.kind == 3 ? Math.sin(k * 3 + this.seed) * 0.5 + k * k * 1.2 : k;
                double w = this.r * (this.kind == 3 ? 1 - k * 0.85 : glass ? 1 - k : Math.pow(1 - k, 0.75) * (1 + 0.25 * Math.sin(i * 2.7 + this.seed)));
                Vec3 m = o.add(Math.cos(this.yaw) * bend * this.lean * this.h, g * k, Math.sin(this.yaw) * bend * this.lean * this.h);
                for (int j = 0; j <= sides; j++) {
                    double a = j % sides * Math.PI * 2 / sides + this.seed + (this.kind == 3 ? k * 2 : 0);
                    p[i][j] = m.add(Math.cos(a) * w, 0, Math.sin(a) * w);
                }
            }
            mesh(c, glass ? ICE : ROCK, true, 0, (b, pt) -> {
                for (int i = 0; i < rows; i++) {
                    for (int j = 0; j < sides; j++) {
                        Vec3 n = p[i][j + 1].subtract(p[i][j]).cross(p[i + 1][j].subtract(p[i][j])).normalize();
                        double l = 0.38 + 0.62 * Math.abs(n.dot(c.sun)) + (glass ? 0.25 * Math.pow(Math.abs(n.dot(p[i][j].normalize())), 4) : 0);
                        l *= 0.35 + 0.65 * c.day;
                        for (int[] q : new int[][] {{0, 0}, {0, 1}, {1, 1}, {1, 0}}) {
                            Vec3 x = p[i + q[0]][j + q[1]];
                            double m = l * (q[0] == 1 ? 1.15 : 1);
                            vert(b, pt, x.x, x.y, x.z, (j + q[1]) / (double) sides, (i + q[0]) / (double) rows, tint[0] * m, tint[1] * m, tint[2] * m, glass ? 0.93 : 1);
                        }
                    }
                }
            });
        }

        @Override
        void volume(Ctx c) {
            float age = t(c);
            if (age > 26) {
                return;
            }
            double q = 1 - Math.exp(-age * 0.16);
            for (float[] f : this.dust) {
                double d = this.r * (0.8 + 2.2 * q * (0.4 + f[3]));
                c.puff(this.pos.x + Math.cos(f[0]) * d, this.pos.y + 1 + f[3] * q * 2, this.pos.z + Math.sin(f[0]) * d, this.r * (0.7 + q), f[4] + age * 0.03F, (int) f[5], false,
                    this.s.dust()[0] * c.day, this.s.dust()[1] * c.day, this.s.dust()[2] * c.day, 0.5F * (1 - age / 26F));
            }
        }
    }

    // ================================================================== storm clouds overhead / rolling mist on the ground
    static final class Mist extends Obj {
        final double r, h;
        final boolean storm, embers;
        final Style s;
        final float[][] f;

        Mist(Vec3 pos, double r, double h, int palette, int life) {
            super(pos, life);
            this.r = r;
            this.h = h;
            this.storm = h > 12;
            this.embers = palette == 11 || palette == 21 || palette == 6;
            this.s = Real.style(palette);
            this.f = seeds(rnd, this.storm ? 520 : 260);
        }

        @Override
        void volume(Ctx c) {
            float age = t(c), e = sat(age / 25F) * sat((this.life - age) / 25F);
            float strobe = this.storm && Mth.sin(age * 0.9F) * Mth.sin(age * 0.37F) > 0.72F ? 1 : 0;
            float[] dk = this.s.dark(), lt = this.s.light();
            for (float[] q : this.f) {
                double a = q[0] + age * (this.storm ? 0.006 : 0.022) * (1.4 - q[2]), d = this.r * q[2];
                double x = this.pos.x + Math.cos(a) * d, z = this.pos.z + Math.sin(a) * d;
                if (this.storm) {
                    float g = (0.13F + 0.2F * q[3]) * c.day + strobe * (q[2] < 0.45F ? 0.5F : 0.12F);
                    c.puff(x, this.pos.y + this.h + (q[3] - 0.5) * this.r * 0.22 - (1 - q[2]) * this.r * 0.08, z, this.r * 0.2 * q[6], q[4] + age * 0.004F, (int) q[5], false, g, g * 1.04F, g * 1.16F,
                        0.8F * e);
                    continue;
                }
                float l = 0.55F + 0.45F * q[3];
                c.puff(x, this.pos.y + 0.4 + q[3] * this.h * (0.5 + 0.5 * Math.sin(age * 0.03 + q[4])), z, this.r * 0.15 * q[6], q[4] + age * 0.012F, (int) q[5], false,
                    Mth.lerp(l, dk[0], lt[0]) * c.day, Mth.lerp(l, dk[1], lt[1]) * c.day, Mth.lerp(l, dk[2], lt[2]) * c.day, 0.28F * e);
                if (this.embers && q[3] > 0.4F) {
                    double u = (q[3] * 7 + age * 0.02) % 1.0;
                    c.puff(this.pos.x + Math.cos(a * 1.7) * d * 1.1, this.pos.y + u * 14, this.pos.z + Math.sin(a * 1.7) * d * 1.1, 0.14, q[4], (int) q[5], true, 1, 0.5F, 0.12F, (float) (1 - u) * e);
                }
            }
        }
    }
}
