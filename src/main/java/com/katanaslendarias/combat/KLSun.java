package com.katanaslendarias.combat;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.entity.FallingBladeEntity;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.FxShapes;
import com.katanaslendarias.registry.KLSounds;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ultimate of the golden katana: swords pour on the chosen place without a pause while a sun is born above it, grows and falls.
 * It runs on its own clock, so nothing that interrupts the body animation can leave the sky empty.
 */
final class KLSun {
    /** ticks from the release to the explosion */
    static final int IMPACT = 236;
    private static final int BIRTH = 56, FALL = 206;
    private static final double HEIGHT = 44;
    private static final float RADIUS = 17;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private KLSun() {
    }

    private static void fx(ServerLevel l, int kind, Vec3 pos, Vec3 vec, float a, float b, Theme t, int life) {
        KLUltimates.fx(l, kind, pos, vec, a, b, t, life);
    }

    private static void blade(ServerLevel l, LivingEntity e, Vec3 from, Vec3 to, double speed, float scale, float mult, float radius) {
        l.addFreshEntity(FallingBladeEntity.create(l, e, Theme.AURUM, from, to.subtract(from).normalize().scale(speed), scale, KLEffects.baseDamage(e) * mult, radius));
    }

    static void start(ServerPlayer p, Vec3 c) {
        ServerLevel level = p.serverLevel();
        Vec3 home = p.position(), flat = c.subtract(home).multiply(1, 0, 1), f = flat.lengthSqr() < 1 ? KLEffects.forward(p) : flat.normalize(), side = new Vec3(-f.z, 0, f.x);
        RandomSource r = level.random;
        fx(level, TINT, home, UP, 0.12F, 0, Theme.AURUM, 40);
        fx(level, AURA, home, UP, 1.6F, 0, Theme.AURUM, 60);
        fx(level, RING, home.add(0, 0.1, 0), UP, 9, 0, Theme.AURUM, 18);
        fx(level, PILLAR, home, UP, 26, 1.4F, Theme.AURUM, 26);
        KLUltimates.play(level, home, KLSounds.SUN_RISE.get(), 3, 1);
        // swords leave the ground around the king
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI / 7;
            Vec3 o = home.add(Math.cos(a) * 4.5, 0.5, Math.sin(a) * 4.5);
            at(p, 3 + i / 2, () -> blade(level, p, o, o.add(Math.cos(a) * 2, 12, Math.sin(a) * 2), 1.5, 1.9F, 0.3F, 1.8F));
        }
        at(p, 12, () -> {
            fx(level, GATE, p.position().subtract(f.scale(4)).add(0, 3.5, 0), f, 8, 0, Theme.AURUM, 190);
            KLUltimates.play(level, p.position(), SoundEvents.BEACON_ACTIVATE, 3, 0.8F);
        });
        at(p, 18, () -> fx(level, PORTAL_WALL, c, f, 30, 0, Theme.AURUM, 190));
        // the rain never stops: thicker and thicker until the sun lets go
        for (int t = 22; t < FALL + 14; t += 2) {
            final int now = t;
            at(p, t, () -> {
                int n = now < 60 ? 4 : now < 150 ? 5 : 3;
                for (int i = 0; i < n; i++) {
                    Vec3 from = FxShapes.portalPoint(c, f, 30, r.nextInt(FxShapes.WALL_PORTALS / 3) * 3, FxShapes.WALL_PORTALS);
                    blade(level, p, from, aim(level, p, c, r, 30), 2.9 + r.nextDouble() * 0.8, 1.8F + r.nextFloat(), 0.3F, 1.8F);
                }
                if (now < 120) {
                    // and out of the gate behind the king
                    double a = r.nextDouble() * Math.PI * 2, d = 2 + r.nextDouble() * 5;
                    Vec3 from = p.position().subtract(f.scale(4)).add(side.scale(Math.cos(a) * d)).add(0, 4 + Math.sin(a) * d, 0);
                    blade(level, p, from, aim(level, p, c, r, 22), 3.2, 1.9F, 0.3F, 1.8F);
                }
            });
        }
        for (int t = 22; t < FALL; t += 38) {
            at(p, t, () -> KLUltimates.play(level, c.add(0, 12, 0), KLSounds.SWORD_RAIN.get(), 4, 0.9F + r.nextFloat() * 0.25F));
        }
        // every second a whole circle of swords strikes at once
        for (int w = 0; w < 7; w++) {
            final int ww = w;
            at(p, 48 + w * 22, () -> {
                for (int i = 0; i < 12; i++) {
                    double a = i * Math.PI / 6 + ww * 0.26, d = 5 + (ww % 3) * 5;
                    Vec3 to = KLUltimates.ground(level, c.x + Math.cos(a) * d, c.z + Math.sin(a) * d);
                    blade(level, p, to.add(Math.cos(a) * 8, 26, Math.sin(a) * 8), to, 3.1, 2.8F, 0.35F, 2.2F);
                }
                fx(level, RING, c.add(0, 0.3, 0), UP, 10 + (ww % 3) * 5, 0, Theme.AURUM, 16);
            });
        }
        // ---- the sun
        at(p, BIRTH, () -> {
            fx(level, SOL, c.add(0, HEIGHT, 0), c, RADIUS, (FALL - BIRTH) / (float) (IMPACT - BIRTH), Theme.AURUM, IMPACT - BIRTH);
            fx(level, SPIRAL, c.add(0, HEIGHT, 0), UP, 18, 0, Theme.AURUM, 50);
            KLUltimates.play(level, c.add(0, 18, 0), KLSounds.SUN_ROAR.get(), 5, 1.15F);
        });
        for (int t = BIRTH + 14; t < FALL; t += 10) {
            final float k = (t - BIRTH) / (float) (FALL - BIRTH);
            at(p, t, () -> {
                for (LivingEntity x : KLEffects.enemiesAround(p, c, 12 + 10 * k)) {
                    x.igniteForSeconds(4);
                    KLEffects.hurt(p, x, KLEffects.baseDamage(p) * 0.2F);
                }
                for (int i = 0; i < 3; i++) {
                    // the land gives up its light to the sun
                    Vec3 g = KLUltimates.ground(level, c.x + (r.nextDouble() - 0.5) * 40, c.z + (r.nextDouble() - 0.5) * 40);
                    fx(level, STREAK, g, g.lerp(c.add(0, HEIGHT, 0), 0.8), 0.12F, 0, Theme.AURUM, 9);
                }
                if (r.nextInt(2) == 0) {
                    Vec3 g = KLUltimates.ground(level, c.x + (r.nextDouble() - 0.5) * 34, c.z + (r.nextDouble() - 0.5) * 34);
                    fx(level, LIGHTNING, c.add(0, HEIGHT - RADIUS * k, 0), g, 0, 0, Theme.AURUM, 7);
                }
                fx(level, SHAKE, c, UP, 0.4F + k, 0, Theme.AURUM, 0);
            });
        }
        // ---- giants from every side, then the three colossi
        for (int i = 0; i < 9; i++) {
            final double a = i * 2.4;
            at(p, 92 + i * 7, () -> {
                Vec3 to = aim(level, p, c, r, 24);
                blade(level, p, to.add(Math.cos(a) * 24, 34, Math.sin(a) * 24), to, 3.1, 10 + r.nextFloat() * 4, 1.0F, 4.5F);
                KLUltimates.play(level, to.add(0, 14, 0), SoundEvents.WITHER_SHOOT, 2, 0.6F);
            });
        }
        Vec3[] spots = {c.add(f.scale(9)), c.add(side.scale(11)).subtract(f.scale(4)), c.subtract(side.scale(11)).subtract(f.scale(4))};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            at(p, 146 + i * 9, () -> {
                Vec3 to = KLUltimates.ground(level, spots[k].x, spots[k].z), from = to.add(spots[k].subtract(c).multiply(1, 0, 1).scale(1.6)).add(0, 64, 0);
                blade(level, p, from, to, 2.9, 32, 2.5F, 8);
            });
        }
        // ---- it falls
        at(p, FALL, () -> {
            fx(level, TINT, c, UP, 0.12F, 0, KLUltimates.FIRE, IMPACT - FALL);
            fx(level, RING, c.add(0, HEIGHT, 0), UP, 34, 0, Theme.AURUM, 18);
            KLUltimates.play(level, c.add(0, 10, 0), KLSounds.SUN_FALL.get(), 8, 1.2F);
        });
        for (int t = FALL; t < IMPACT; t += 4) {
            final float k = (t - FALL) / (float) (IMPACT - FALL);
            at(p, t, () -> {
                fx(level, SHAKE, c, UP, 1.5F + 2.5F * k, 0, Theme.AURUM, 0);
                fx(level, RING, c.add(0, 0.4, 0), UP, 30 - 20 * k, 0, KLUltimates.FIRE, 8);
            });
        }
        at(p, IMPACT, () -> nuke(level, p, c));
    }

    /** an event of the scene; it is dropped only when the caster is gone */
    private static void at(ServerPlayer p, int ticks, Runnable r) {
        ServerLevel level = p.serverLevel();
        KLPowers.later(level, ticks, () -> {
            if (p.isAlive() && p.level() == level && !p.hasDisconnected()) {
                r.run();
            }
        });
    }

    private static void fx(ServerLevel l, int kind, Vec3 pos, Vec3 vec, float a, float b, int palette, int life) {
        KLUltimates.fx(l, kind, pos, vec, a, b, palette, life);
    }

    /** most swords look for somebody, the rest cover the land */
    private static Vec3 aim(ServerLevel level, ServerPlayer p, Vec3 c, RandomSource r, double spread) {
        List<LivingEntity> foes = KLEffects.enemiesAround(p, c, 26);
        if (!foes.isEmpty() && r.nextFloat() < 0.55F) {
            LivingEntity t = foes.get(r.nextInt(foes.size()));
            return t.position().add(0, t.getBbHeight() * 0.5, 0);
        }
        double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * spread * 0.5;
        return KLUltimates.ground(level, c.x + Math.cos(a) * d, c.z + Math.sin(a) * d);
    }

    private static void nuke(ServerLevel level, ServerPlayer p, Vec3 c) {
        KLNewUlts.cataclysm(level, p, c, Theme.AURUM);
        fx(level, TINT, c, UP, 0.95F, 0, KLUltimates.WHITE, 3);
        fx(level, DOME, c, UP, 34, 0, KLUltimates.FIRE, 44);
        fx(level, PILLAR, c, UP, 130, 9, KLUltimates.FIRE, 50);
        fx(level, RING, c.add(0, 0.3, 0), UP, 60, 0, KLUltimates.FIRE, 36);
        fx(level, SPARKS, c.add(0, 2, 0), UP, 200, 2.4F, KLUltimates.FIRE, 34);
        fx(level, SHAKE, c, UP, 6, 0, KLUltimates.FIRE, 0);
        KLUltimates.blast(p, c, 26, 7.5F, 2.0);
        KLUltimates.play(level, c, KLSounds.NOVA.get(), 10, 1);
        for (int w = 0; w < 4; w++) {
            final int ww = w;
            KLPowers.later(level, 10 + w * 11, () -> {
                fx(level, RING, c.add(0, 0.4, 0), UP, 36 + ww * 16, 0, KLUltimates.FIRE, 28);
                fx(level, SPARKS, c.add(0, 4, 0), UP, 50, 1.4F, KLUltimates.FIRE, 22);
                fx(level, SHAKE, c, UP, 3 - ww * 0.6F, 0, KLUltimates.FIRE, 0);
                KLUltimates.blast(p, c, 20 + ww * 5, 1.0F, 0.8);
            });
        }
    }

}
