package com.katanaslendarias.client.fx;

import com.mojang.blaze3d.vertex.BufferBuilder;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Geometry helpers. All positions are already camera-relative. */
public final class FxDraw {
    private FxDraw() {
    }

    public static void v(BufferBuilder b, Vec3 p, float[] c, float a) {
        b.addVertex((float) p.x, (float) p.y, (float) p.z).setColor(c[0], c[1], c[2], Mth.clamp(a, 0.0F, 1.0F));
    }

    public static void v(BufferBuilder b, double x, double y, double z, float[] c, float a) {
        b.addVertex((float) x, (float) y, (float) z).setColor(c[0], c[1], c[2], Mth.clamp(a, 0.0F, 1.0F));
    }

    /** Quad with per-edge alpha: p0,p1 at alpha a0 and p2,p3 at alpha a1. */
    public static void quad(BufferBuilder b, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float[] c0, float a0, float[] c1, float a1) {
        v(b, p0, c0, a0);
        v(b, p1, c0, a0);
        v(b, p2, c1, a1);
        v(b, p3, c1, a1);
    }

    /** Camera-facing glowing line with a bright core and soft edges (3 rows). */
    public static void line(BufferBuilder b, Vec3 p0, Vec3 p1, float width, float[] core, float[] halo, float a0, float a1) {
        Vec3 d = p1.subtract(p0);
        Vec3 mid = p0.add(p1).scale(0.5);
        Vec3 side = d.cross(mid);
        double l = side.length();
        if (l < 1.0E-6) {
            return;
        }
        side = side.scale(width / l);
        v(b, p0.add(side), halo, 0.0F);
        v(b, p1.add(side), halo, 0.0F);
        v(b, p1, core, a1);
        v(b, p0, core, a0);
        v(b, p0, core, a0);
        v(b, p1, core, a1);
        v(b, p1.subtract(side), halo, 0.0F);
        v(b, p0.subtract(side), halo, 0.0F);
    }

    /** Vanguard-style four-point star spike. */
    public static void spike(BufferBuilder b, Vec3 c, Vec3 dir, Vec3 side, float len, float w, float[] core, float[] halo, float a) {
        Vec3 d = dir.scale(len);
        Vec3 s = side.scale(w);
        v(b, c.add(d), halo, 0.0F);
        v(b, c.add(s), core, a);
        v(b, c.subtract(d), halo, 0.0F);
        v(b, c.subtract(s), core, a);
    }

    /** Soft round glow (diamond-shaped quad pair with bright centre). */
    public static void glow(BufferBuilder b, Vec3 c, Vec3 x, Vec3 y, float r, float[] col, float a) {
        int seg = 12;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg;
            double a1 = (i + 1) * Math.PI * 2 / seg;
            Vec3 p0 = c.add(x.scale(Math.cos(a0) * r)).add(y.scale(Math.sin(a0) * r));
            Vec3 p1 = c.add(x.scale(Math.cos(a1) * r)).add(y.scale(Math.sin(a1) * r));
            v(b, c, col, a);
            v(b, c, col, a);
            v(b, p1, col, 0.0F);
            v(b, p0, col, 0.0F);
        }
    }

    /** Ring in the plane (u, w) around c: soft inner edge, bright middle, soft outer edge. */
    public static void ring(BufferBuilder b, Vec3 c, Vec3 u, Vec3 w, double r, double th, float[] in, float[] mid, float a, int seg) {
        double ri = Math.max(0, r - th);
        double ro = r + th * 0.5;
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg;
            double a1 = (i + 1) * Math.PI * 2 / seg;
            Vec3 d0 = u.scale(Math.cos(a0)).add(w.scale(Math.sin(a0)));
            Vec3 d1 = u.scale(Math.cos(a1)).add(w.scale(Math.sin(a1)));
            v(b, c.add(d0.scale(ri)), in, 0.0F);
            v(b, c.add(d1.scale(ri)), in, 0.0F);
            v(b, c.add(d1.scale(r)), mid, a);
            v(b, c.add(d0.scale(r)), mid, a);
            v(b, c.add(d0.scale(r)), mid, a);
            v(b, c.add(d1.scale(r)), mid, a);
            v(b, c.add(d1.scale(ro)), in, 0.0F);
            v(b, c.add(d0.scale(ro)), in, 0.0F);
        }
    }

    /** Filled disc with bright centre fading to the edge. */
    public static void disc(BufferBuilder b, Vec3 c, Vec3 u, Vec3 w, double r, float[] col, float a, int seg) {
        for (int i = 0; i < seg; i++) {
            double a0 = i * Math.PI * 2 / seg;
            double a1 = (i + 1) * Math.PI * 2 / seg;
            v(b, c, col, a);
            v(b, c, col, a);
            v(b, c.add(u.scale(Math.cos(a1) * r)).add(w.scale(Math.sin(a1) * r)), col, 0.0F);
            v(b, c.add(u.scale(Math.cos(a0) * r)).add(w.scale(Math.sin(a0) * r)), col, 0.0F);
        }
    }

    public static Vec3 perp(Vec3 n) {
        Vec3 a = Math.abs(n.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        return n.cross(a).normalize();
    }

    public static float ease(float k) {
        float y = 1 - Mth.clamp(k, 0, 1);
        return 1 - y * y * y;
    }
}
