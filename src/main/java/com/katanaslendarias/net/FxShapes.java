package com.katanaslendarias.net;

import net.minecraft.world.phys.Vec3;

/** Geometry shared by server and client so summoned swords leave from the portals the players see. */
public final class FxShapes {
    public static final int WALL_PORTALS = 240;

    private FxShapes() {
    }

    public static Vec3 portalPoint(Vec3 centre, Vec3 fwd, double radius, int i, int n) {
        double u = (i + 0.5) / n;
        double elev = Math.toRadians(4 + 46 * Math.sqrt(u));
        double az = Math.toRadians(((i * 137.508) % 220.0) - 110.0);
        Vec3 f = new Vec3(fwd.x, 0, fwd.z).normalize();
        Vec3 side = new Vec3(-f.z, 0, f.x);
        Vec3 dir = f.scale(Math.cos(az)).add(side.scale(Math.sin(az)));
        return centre.add(dir.scale(Math.cos(elev) * radius)).add(0, Math.sin(elev) * radius, 0);
    }
}
