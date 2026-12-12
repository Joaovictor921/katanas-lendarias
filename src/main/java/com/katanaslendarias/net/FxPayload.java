package com.katanaslendarias.net;

import com.katanaslendarias.KatanasLendarias;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** One visual effect, spawned on every nearby client. Everything visual in the mod goes through this. */
public record FxPayload(int kind, Vec3 pos, Vec3 vec, float a, float b, int theme, int life) implements CustomPacketPayload {
    public static final int SLASH = 1;      // crescent slash: pos=centre, vec=forward, a=tilt deg, b=radius
    public static final int HIT = 2;        // impact star + cut line + sparks: vec=attacker forward
    public static final int CUT_X = 3;      // two huge crossing cut lines on a target, a=size
    public static final int RING = 4;       // shockwave: vec=normal, a=max radius
    public static final int PILLAR = 5;     // light pillar: a=height, b=radius
    public static final int GATE = 6;       // rune gate in the sky: a=radius
    public static final int STREAK = 7;     // light streak from pos to vec, a=width
    public static final int LIGHTNING = 8;  // bolt from pos (sky) to vec (ground)
    public static final int BLACK_HOLE = 9; // a=radius
    public static final int DOME = 10;      // expanding light dome, a=radius
    public static final int SPARKS = 11;    // a=count, b=speed
    public static final int FLASH = 12;     // screen flash for nearby players, a=strength
    public static final int SHAKE = 13;     // camera shake for nearby players, a=strength
    public static final int AURA = 14;      // swirling rising aura around pos, a=radius
    public static final int SUN = 15;       // giant glowing orb at pos, travels to vec over b*life if vec != 0, a=radius
    public static final int TINT = 16;      // screen tint for nearby players, a=strength, life=ticks
    public static final int PORTAL_WALL = 17; // hundreds of sword portals filling the sky: pos=centre, vec=forward, a=radius
    public static final int SHATTER = 18;   // the screen cracks like glass (nearby players)
    public static final int SPIRAL = 19; // golden vortex: a=radius
    /** solid 3D moon / meteor / boulder: pos=start, vec=end (or zero), a=radius, b=fraction of life spent falling */
    public static final int MOON = 20;
    /** tsunami wave: pos=start, vec=end, a=half width, b=height */
    public static final int WAVE = 21;
    /** tornado funnel: pos=base, a=height, b=top radius */
    public static final int TORNADO = 22;
    /** realistic explosion: a=radius, b=tier (3 = mushroom cloud) */
    public static final int BLAST = 23;
    /** mist on the ground or, above 12 blocks, storm clouds: a=radius, b=height */
    public static final int MIST = 24;
    /** three giant serpents around pos */
    public static final int HYDRA = 25;
    /** film camera, only sent to the caster: b=stage 0 start / 1 impact / 2 end, a=impact radius, theme=ordinal, life=ticks to the impact */
    public static final int CINE = 26;
    /** somebody vanishes or appears: vec=direction, a=entity id for the afterimage or -1, b=armour set */
    public static final int GHOST = 27;
    /** giant spectral samurai behind entity a: vec=facing, b=0 strikes / 1 guards */
    public static final int SPECTER = 28;
    /** hexagon shell around entity a: b=radius */
    public static final int SHELL = 29;
    /** the ground torn loose and floating: a=radius, b=height; it crashes down at the end of its life */
    public static final int UPHEAVAL = 30;
    /** a sun: pos=where it is born, vec=where it falls, a=full radius, b=fraction of its life at which it lets go */
    public static final int SOL = 31;

    public static final Type<FxPayload> TYPE = new Type<>(KatanasLendarias.id("fx"));

    public static final StreamCodec<ByteBuf, FxPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeByte(p.kind);
        buf.writeDouble(p.pos.x);
        buf.writeDouble(p.pos.y);
        buf.writeDouble(p.pos.z);
        buf.writeFloat((float) p.vec.x);
        buf.writeFloat((float) p.vec.y);
        buf.writeFloat((float) p.vec.z);
        buf.writeFloat(p.a);
        buf.writeFloat(p.b);
        buf.writeByte(p.theme);
        buf.writeShort(p.life);
    }, buf -> new FxPayload(buf.readByte(), new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()),
        new Vec3(buf.readFloat(), buf.readFloat(), buf.readFloat()), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readShort()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
