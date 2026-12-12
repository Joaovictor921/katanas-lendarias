package com.katanaslendarias.client.fx;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.FxPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Film camera of the ultimates: leaves the player, cuts between shots written for each katana (space, chase, crane, ground)
 * and goes to a wide shot when the server reports the impact. Only the caster sees it; sneaking skips it.
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID, value = Dist.CLIENT)
public final class CineCamera {
    private interface Move {
        Vec3 at(double u, float t);
    }

    /** from/to in ticks, camera position, look target, field of view at both ends, outer space backdrop, keep above the terrain */
    private record Shot(float from, float to, Move pos, Move look, double fov0, double fov1, double space, boolean clear, boolean near) {
    }

    private static final List<Shot> SHOTS = new ArrayList<>();
    private static boolean active;
    private static int filmEnd, impactIn, age, impactAt, impactLife, endAt, sneak;
    private static Theme theme = Theme.AURUM;
    private static Vec3 target = Vec3.ZERO, dir = new Vec3(0, 0, 1), side = new Vec3(1, 0, 0);
    private static Shot current;
    private static double lift, fov = 70, space;
    /** in caves and tight places the camera stays on the open side of the walls */
    private static boolean pulled;
    private static float turn;
    private static float fade;

    private CineCamera() {
    }

    public static boolean active() {
        return active;
    }

    /** for the automatic test: {age, expected impact, ticks since the impact or -1} */
    public static int[] clock() {
        return new int[] {age, impactIn, impactAt < 0 ? -1 : age - impactAt};
    }

    static float space() {
        return active ? (float) space : 0;
    }

    // ------------------------------------------------------------------ control from the server

    /** stage (b): 0 start, 1 impact, 2 end; a = impact radius; life = ticks until the impact */
    static void cue(FxPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        switch ((int) p.b()) {
            case 0 -> start(mc, Theme.byId(p.theme()), p.pos(), p.life(), p.a() > 0);
            case 1 -> {
                if (active && impactAt < 0) {
                    impact(p.pos(), p.a());
                }
            }
            default -> finish();
        }
    }

    private static void finish() {
        if (active && endAt < 0) {
            endAt = age;
        }
    }

    private static Vec3 eye(Minecraft mc, float partial) {
        return mc.player.getEyePosition(partial);
    }

    private static void start(Minecraft mc, Theme t, Vec3 at, int untilImpact, boolean godWand) {
        theme = t;
        target = at;
        Vec3 d = new Vec3(at.x - mc.player.getX(), 0, at.z - mc.player.getZ());
        dir = d.lengthSqr() < 1 ? Vec3.directionFromRotation(0, mc.player.getYRot()) : d.normalize();
        side = new Vec3(-dir.z, 0, dir.x);
        active = true;
        age = 0;
        impactAt = -1;
        endAt = -1;
        sneak = 0;
        current = null;
        fade = 1;
        SHOTS.clear();
        filmEnd = godWand ? untilImpact : 760;
        impactIn = untilImpact;
        script(mc, untilImpact, godWand);
    }

    // ------------------------------------------------------------------ shots

    private static void shot(double from, double to, Move pos, Move look, double fov0, double fov1) {
        SHOTS.add(new Shot((float) from, (float) to, pos, look, fov0, fov1, 0, true, false));
    }

    private static void free(double from, double to, Move pos, Move look, double fov0, double fov1, double space) {
        SHOTS.add(new Shot((float) from, (float) to, pos, look, fov0, fov1, space, false, false));
    }

    private static Vec3 around(double deg, double r, double y) {
        double a = Math.toRadians(deg);
        return target.add(dir.scale(-Math.cos(a) * r)).add(side.scale(Math.sin(a) * r)).add(0, y, 0);
    }

    private static Vec3 body(float t) {
        Vec3 p = Real.tracked(t);
        return p != null ? p : target.add(0, 2, 0);
    }

    /** close, low shot of the caster, pushing in on the face and the blade */
    private static void hero(Minecraft mc, double from, double to) {
        SHOTS.add(new Shot((float) from, (float) to, (u, t) -> eye(mc, t).add(dir.scale(3.6 - 1.1 * u)).add(side.scale(1.9 - 0.9 * u)).add(0, -0.9 + 0.35 * u, 0), (u, t) -> eye(mc, t).add(0, -0.15, 0), 52, 42, 0, false, true));
    }

    private static void script(Minecraft mc, int f, boolean godWand) {
        double h = Math.min(26, f * 0.22);
        if (!godWand && theme != Theme.LUNAR) {
            hero(mc, 0, h);
        }
        Move at = (u, t) -> target.add(0, 2, 0);
        if (godWand) {
            // God Wand draws its own show: long, calm angles around it
            int n = Math.max(2, f / 80);
            for (int i = 0; i < n; i++) {
                final int k = i;
                double a0 = 40 + i * 110;
                // the supernova hangs high above its target
                double star = theme == Theme.VOID ? 24 : 5, far = theme == Theme.VOID ? 30 : 0;
                shot(f * i / (double) n, f * (i + 1) / (double) n, (u, t) -> around(a0 + u * 34, far + 34 + 8 * (k % 2), k % 2 == 0 ? 9 + 5 * u : 22),
                    (u, t) -> target.add(0, star, 0), 66, 60);
            }
            return;
        }
        switch (theme) {
            case LUNAR -> {
                // from the ground, looking up past the caster: the day goes out and the moon of the game is there
                SHOTS.add(new Shot(0, 34, (u, t) -> {
                    Vec3 m = NightSky.direction().multiply(1, 0, 1).normalize();
                    return eye(mc, t).subtract(m.scale(1.9 - 0.3 * u)).add(new Vec3(-m.z, 0, m.x).scale(0.75)).add(0, -1.35, 0);
                }, (u, t) -> {
                    return eye(mc, t).add(NightSky.direction().scale(5 + 25 * u));
                }, 82, 56, 0, false, true));
                // from the threatened ground: trees against a moon that is far too big
                shot(34, f * 0.58, (u, t) -> {
                    Vec3 m = lunar(t);
                    return target.subtract(m.scale(30 - 5 * u)).add(new Vec3(-m.z, 0, m.x).scale(7 - 14 * u)).add(0, 2.6, 0);
                }, (u, t) -> {
                    Vec3 m = lunar(t), from = target.subtract(m.scale(28)).add(0, 2.6, 0), low = target.add(0, 7, 0).subtract(from).normalize();
                    return from.add(low.lerp(body(t).subtract(from).normalize(), 0.6).scale(60));
                }, 84, 78);
                // from the side and above: how small the land is under it
                free(f * 0.58, f * 0.83, (u, t) -> {
                    Vec3 m = lunar(t);
                    return target.add(new Vec3(-m.z, 0, m.x).scale(92 - 14 * u)).subtract(m.scale(16)).add(0, 44 - 12 * u, 0);
                }, (u, t) -> target.add(0, 4, 0).lerp(body(t), 0.36 + 0.08 * u), 82, 74, 0);
                shot(f * 0.83, f + 40, (u, t) -> {
                    Vec3 m = lunar(t);
                    return target.subtract(m.scale(44 + 4 * u)).add(new Vec3(-m.z, 0, m.x).scale(10)).add(0, 6, 0);
                }, (u, t) -> target.add(0, 10, 0).lerp(body(t), 0.7), 88, 80);
            }
            case INFERNO -> {
                shot(h, f * 0.55, (u, t) -> around(60 + 30 * u, 24, 3), (u, t) -> target.add(0, 9 - 4 * u, 0), 72, 64);
                shot(f * 0.55, f - 16, (u, t) -> around(200 + 20 * u, 34, 40 - 6 * u), at, 66, 60);
                shot(f - 16, f + 40, (u, t) -> around(150, 40, 4), (u, t) -> body(t), 80, 66);
            }
            case TITAN -> {
                shot(h, f * 0.75, (u, t) -> eye(mc, t).add(dir.scale(13 - 3 * u)).add(side.scale(7)).add(0, 1 + u * 4, 0), (u, t) -> eye(mc, t).add(0, 4, 0), 68, 60);
                shot(f * 0.75, f + 60, (u, t) -> eye(mc, t).add(dir.scale(-11)).add(side.scale(4)).add(0, 6, 0), (u, t) -> body(t).lerp(target, 0.4), 74, 62);
            }
            case TIDE -> {
                shot(h, f * 0.5, (u, t) -> body(t).add(dir.scale(21)).add(side.scale(10 - 8 * u)).add(0, -5, 0), (u, t) -> body(t).add(0, 1, 0), 74, 70);
                shot(f * 0.5, f + 40, (u, t) -> around(105 + 20 * u, 36, 13), (u, t) -> body(t).lerp(target, 0.35), 64, 60);
            }
            case WIND -> {
                shot(h, f * 0.5, (u, t) -> around(130 + 25 * u, 30, 2.5), (u, t) -> target.add(0, 20 - 6 * u, 0), 84, 78);
                shot(f * 0.5, f + 40, (u, t) -> around(30 + 55 * u, 56, 24), (u, t) -> target.add(0, 18, 0), 72, 66);
            }
            case DRAGON -> {
                shot(h, f * 0.36, (u, t) -> around(150 - 20 * u, 22, 3), (u, t) -> dragon(t), 74, 64);
                free(f * 0.36, f * 0.7, (u, t) -> dragon(t).add(dragon(t).subtract(target).multiply(1, 0, 1).normalize().scale(15)).add(0, 5, 0),
                    (u, t) -> target.lerp(dragon(t), 0.45), 70, 66, 0);
                shot(f * 0.7, f + 40, (u, t) -> around(95 + 20 * u, 44, 12), (u, t) -> target.add(0, 8, 0), 70, 62);
            }
            case CRIMSON -> {
                // the blood moon behind the blade, then the cuts from above
                Vec3 home = eye(mc, 1);
                shot(h, f * 0.42, (u, t) -> home.add(dir.scale(-9 + 2 * u)).add(side.scale(4 - 3 * u)).add(0, -0.6 + u, 0), (u, t) -> home.add(dir.scale(20)).add(0, 5.5, 0), 72, 60);
                shot(f * 0.42, f * 0.8, (u, t) -> home.add(dir.scale(16 - 8 * u)).add(side.scale(16)).add(0, 9, 0), (u, t) -> eye(mc, t), 66, 58);
                shot(f * 0.8, f + 40, (u, t) -> home.add(dir.scale(7 - 2 * u)).add(side.scale(-3)).add(0, -0.5, 0), (u, t) -> eye(mc, t), 60, 46);
            }
            case STORM -> {
                shot(h, f * 0.6, (u, t) -> around(140, 26, 2.5), (u, t) -> target.add(0, 24 - 14 * u, 0), 84, 74);
                shot(f * 0.6, f + 40, (u, t) -> around(70 + 15 * u, 34, 17), at, 66, 58);
            }
            case GRAVITY -> {
                // low under the rising ground, up among the floating rocks, then out before everything falls
                shot(h, f * 0.45, (u, t) -> around(150 - 30 * u, 23, 1.8), (u, t) -> target.add(0, 3 + 11 * u, 0), 80, 74);
                free(f * 0.45, f * 0.8, (u, t) -> around(70 + 60 * u, 12 - 2 * u, 13 + 3 * u), (u, t) -> target.add(0, 9 - 2 * u, 0), 78, 70, 0);
                shot(f * 0.8, f + 40, (u, t) -> around(205 + 12 * u, 40, 6), (u, t) -> target.add(0, 10 - 5 * u, 0), 70, 62);
            }
            case VOID -> {
                shot(h, f * 0.6, (u, t) -> around(150 - 60 * u, 30 - 6 * u, 5 + 3 * u), (u, t) -> target.add(0, 5, 0), 66, 56);
                shot(f * 0.6, f + 40, (u, t) -> around(250 + 20 * u, 46, 26), (u, t) -> target.add(0, 4, 0), 62, 54);
            }
            case VENOM -> {
                shot(h, f * 0.55, (u, t) -> around(120 + 40 * u, 25, 5), (u, t) -> target.add(0, 7, 0), 72, 64);
                shot(f * 0.55, f + 40, (u, t) -> around(215 + 25 * u, 23, 15), (u, t) -> target.add(0, 4, 0), 68, 60);
            }
            case AURUM -> {
                // the king under his gate, with the first swords passing over the lens
                shot(h, 48, (u, t) -> eye(mc, t).add(dir.scale(11 - 2 * u)).add(side.scale(6 - 9 * u)).add(0, -2.6 + 0.8 * u, 0), (u, t) -> eye(mc, t).add(0, 2.2, 0), 80, 70);
                // riding with the swords to the target
                free(48, 80, (u, t) -> eye(mc, t).add(dir.scale(4)).add(side.scale(3)).add(0, 2.5, 0).lerp(target.subtract(dir.scale(25)).add(side.scale(-6)).add(0, 17, 0), u), (u, t) -> target.add(0, 5, 0), 70, 84, 0);
                // under the rain, a spark becoming a sun
                shot(80, 116, (u, t) -> around(150 - 62 * u, 24, 2.4), (u, t) -> target.add(0, 13 + 9 * u, 0), 92, 84);
                // giants and colossi
                free(116, 160, (u, t) -> around(40 + 95 * u, 56 - 8 * u, 26 - 12 * u), (u, t) -> target.add(0, 21 + 4 * u, 0), 84, 80, 0);
                shot(160, 204, (u, t) -> around(215 + 50 * u, 35, 9), (u, t) -> target.add(0, 26, 0), 96, 88);
                // it falls
                free(204, f + 40, (u, t) -> around(118 + 26 * u, 62 - 10 * u, 13), (u, t) -> {
                    Vec3 sun = Real.sun(t);
                    return target.add(0, 5, 0).lerp(sun == null ? target : sun, 0.6);
                }, 74, 68, 0);
            }
            case PURPLE, ATOMIC -> {
                int n = Math.max(2, f / 76);
                double step = (f - h) / n;
                for (int i = 0; i < n; i++) {
                    final int k = i;
                    double a0 = 150 + i * 97;
                    shot(h + step * i, h + step * (i + 1) + (i == n - 1 ? 60 : 0), (u, t) -> {
                        double a = Math.toRadians(a0 + 26 * u), r = k % 2 == 0 ? 15 + 3 * u : 34 - 5 * u;
                        Vec3 o = eye(mc, t);
                        return o.add(dir.scale(-Math.cos(a) * r)).add(side.scale(Math.sin(a) * r)).add(0, k % 2 == 0 ? 1.5 + 2 * u : 15, 0);
                    }, (u, t) -> eye(mc, t).add(0, k % 2 == 0 ? 2.5 : 1, 0), 72, 62);
                }
            }
            default -> {
                shot(h, f * 0.6, (u, t) -> around(135 - 45 * u, 19, 3 + 2 * u), at, 70, 60);
                shot(f * 0.6, f + 40, (u, t) -> around(230 + 25 * u, 24, 14), at, 66, 58);
            }
        }
    }

    /** flat direction from the target to the falling moon */
    private static Vec3 lunar(float t) {
        Vec3 m = NightSky.direction().multiply(1, 0, 1);
        return m.lengthSqr() < 1.0E-3 ? dir.scale(-1) : m.normalize();
    }

    private static int dragonId = -1;

    private static Vec3 dragon(float partial) {
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level.getEntity(dragonId);
        if (!(e instanceof EnderDragon) || !e.isAlive()) {
            dragonId = -1;
            for (EnderDragon d : mc.level.getEntitiesOfClass(EnderDragon.class, new AABB(target, target).inflate(70))) {
                dragonId = d.getId();
                e = d;
            }
        }
        return dragonId >= 0 && e != null ? e.getPosition(partial).add(0, 2, 0) : target.add(20, 18, 0);
    }

    /** cut to a wide shot of the explosion and let the cloud rise */
    private static void impact(Vec3 at, float radius) {
        Minecraft mc = Minecraft.getInstance();
        target = at;
        impactAt = age;
        int tier = theme.tier();
        impactLife = tier == 3 ? 92 : tier == 2 ? 66 : 44;
        double reach = mc.options.getEffectiveRenderDistance() * 16 * 0.72;
        double far = Math.min(Math.max(17, radius * (tier == 2 ? 3.0 : 2.35) + 10), Math.max(48, reach)), cloud = tier == 3 ? radius * 1.1 : radius * 0.6;
        SHOTS.clear();
        current = null;
        Vec3 c = at;
        Move look = (u, t) -> c.add(0, 2 + cloud * Math.min(1, u * 1.25), 0);
        if (tier == 3) {
            double cut = age + 30;
            shot(age, cut, (u, t) -> around(118, far * 0.8, far * 0.09 + 3), (u, t) -> c.add(0, radius * 0.25, 0), 80, 74);
            shot(cut, age + 400, (u, t) -> {
                double k = Math.min(1, (age + t - cut) / 80.0);
                return around(68 + 44 * k, far * (0.92 + 0.12 * k), far * (0.2 + 0.1 * k) + 4);
            }, (u, t) -> c.add(0, 2 + cloud * Mth.clamp((age + t - cut) / 70.0, 0.3, 1), 0), 78, 78);
        } else {
            shot(age, age + 400, (u, t) -> {
                double k = Math.min(1, (age + t - impactAt) / (double) impactLife);
                return around(112 + 14 * k, far * (0.85 + 0.15 * k), far * (0.24 + 0.08 * k) + 2);
            }, look, 72, 72);
        }
        FxClient.kick(tier == 3 ? 7 : tier == 2 ? 3.5F : 1.6F);
        if (tier == 3) {
            local(SoundEvents.GENERIC_EXPLODE.value(), 0.35F, 1);
            local(SoundEvents.LIGHTNING_BOLT_THUNDER, 0.45F, 1);
            local(SoundEvents.WARDEN_SONIC_BOOM, 0.4F, 0.8F);
        } else {
            local(SoundEvents.GENERIC_EXPLODE.value(), tier == 2 ? 0.55F : 0.9F, tier == 2 ? 0.9F : 0.5F);
        }
    }

    private static void local(SoundEvent s, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forLocalAmbience(s, pitch, volume));
    }

    // ------------------------------------------------------------------ frame

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.isPaused()) {
            return;
        }
        if (mc.player == null || mc.level == null || !mc.player.isAlive()) {
            active = false;
            return;
        }
        age++;
        fade *= 0.6F;
        sneak = mc.options.keyShift.isDown() ? sneak + 1 : 0;
        if (sneak > 4 && endAt < 0) {
            endAt = age;
        }
        if (impactAt >= 0 && age > impactAt + impactLife || age > filmEnd || impactAt < 0 && age > impactIn + 60) {
            finish();
        }
        if (endAt >= 0 && age > endAt + 14) {
            active = false;
            FxClient.refresh();
        }
    }

    private static Vec3 lastPos = Vec3.ZERO, lastLook = Vec3.ZERO;

    /** result of one frame: position and rotation, or null when the normal camera should be used */
    public record View(Vec3 pos, float yaw, float pitch, float roll) {
    }

    /** development only: a fixed camera for screenshots */
    public static java.util.function.Supplier<View> photo;

    /** called at the end of Camera.setup */
    public static View view(Vec3 normalPos, float normalYaw, float normalPitch, float partial) {
        if (photo != null) {
            return photo.get();
        }
        Minecraft mc = Minecraft.getInstance();
        if (!active || mc.level == null || mc.player == null) {
            return null;
        }
        float now = age + partial;
        Shot s = null;
        for (Shot x : SHOTS) {
            if (now >= x.from && now < x.to) {
                s = x;
                break;
            }
        }
        if (s == null && !SHOTS.isEmpty()) {
            s = now < SHOTS.get(0).from ? SHOTS.get(0) : SHOTS.get(SHOTS.size() - 1);
        }
        if (s == null) {
            return null;
        }
        boolean cut = s != current;
        if (cut) {
            current = s;
            lift = s.clear ? lift(mc, s, partial) : 0;
            // the explosion opens the ground by itself, so the wide shot only has to be high
            pulled = s.near || lift < 0 && impactAt < 0;
            lift = lift < 0 ? impactAt < 0 ? 0 : 18 : lift;
            turn = pulled ? openSide(mc, s, partial) : 0;
        }
        double u = Mth.clamp((now - s.from) / Math.max(1, s.to - s.from), 0, 1);
        double e = u * u * (3 - 2 * u) * 0.6 + u * 0.4;
        Vec3 pos = s.pos.at(e, partial).add(0, lift, 0), look = s.look.at(e, partial);
        if (pulled) {
            Vec3 from = look.add(0, 0.4, 0);
            pos = look.add(pos.subtract(look).yRot(turn));
            HitResult hit = mc.level.clip(new ClipContext(from, pos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) {
                double d = Math.max(0.6, hit.getLocation().distanceTo(from) - 0.5);
                pos = from.add(pos.subtract(from).normalize().scale(d));
            }
        } else if (s.clear) {
            double g = Real.groundY(pos.x, pos.z, -1000) + 1.6;
            if (pos.y < g && g - pos.y < 60) {
                pos = new Vec3(pos.x, g, pos.z);
            }
        }
        if (!cut) {
            // handheld smoothness: the look point trails a little
            look = lastLook.distanceToSqr(look) > 900 ? look : lastLook.lerp(look, 0.45);
        }
        lastPos = pos;
        lastLook = look;
        fov = Mth.lerp(e, s.fov0, s.fov1);
        space = s.space;
        Vec3 d = look.subtract(pos);
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90, pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        double k = now * 0.06;
        yaw += (float) (Math.sin(k * 1.3) * 0.25 + Math.sin(k * 2.9) * 0.12);
        pitch += (float) (Math.cos(k * 1.1) * 0.2);
        float sh = FxClient.shake();
        yaw += (float) (Math.sin(now * 2.7) * sh * 0.5);
        pitch += (float) (Math.cos(now * 3.3) * sh * 0.45);
        float roll = (float) (Math.sin(now * 4.1) * sh * 0.35);
        if (endAt >= 0) {
            float b = Mth.clamp((now - endAt) / 14F, 0, 1);
            b = b * b * (3 - 2 * b);
            space *= 1 - b;
            fov = Mth.lerp(b, fov, mc.options.fov().get());
            if (pos.distanceTo(normalPos) > 70) {
                // too far to fly back: dip to black and cut
                fade = Math.max(fade, 1 - Math.abs(b - 0.5F) * 2);
                return b < 0.5F ? new View(pos, yaw, pitch, roll) : new View(normalPos, normalYaw, normalPitch, 0);
            }
            return new View(pos.lerp(normalPos, b), Mth.rotLerp(b, yaw, normalYaw), Mth.lerp(b, pitch, normalPitch), roll * (1 - b));
        }
        return new View(pos, yaw, pitch, roll);
    }

    /** the direction around the subject with the most room for the camera */
    private static float openSide(Minecraft mc, Shot s, float partial) {
        float best = 0;
        double room = -1;
        for (int deg : new int[] {0, 35, -35, 70, -70, 110, -110, 150, 180}) {
            float a = deg * Mth.DEG_TO_RAD;
            double d = 1000;
            for (double u = 0; u <= 1; u += 0.5) {
                Vec3 l = s.look.at(u, partial), o = s.pos.at(u, partial).subtract(l).yRot(a), from = l.add(0, 0.4, 0);
                HitResult hit = mc.level.clip(new ClipContext(from, l.add(o), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                d = Math.min(d, hit.getType() == HitResult.Type.MISS ? 1 : hit.getLocation().distanceTo(from) / o.length());
            }
            if (d > room + 0.05) {
                room = d;
                best = a;
            }
        }
        return best;
    }

    /** how much the whole shot has to go up so that terrain does not hide the subject; -1 when no height helps (caves) */
    private static double lift(Minecraft mc, Shot s, float partial) {
        double best = 0;
        for (double u = 0; u <= 1; u += 0.5) {
            Vec3 p = s.pos.at(u, partial), l = s.look.at(u, partial);
            double up = Math.max(0, Real.groundY(p.x, p.z, p.y - 2) + 2.2 - p.y);
            boolean seen = false;
            for (int i = 0; i < 11 && !seen; i++) {
                HitResult hit = mc.level.clip(new ClipContext(l.add(0, 1.5, 0), p.add(0, up, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
                seen = hit.getType() == HitResult.Type.MISS;
                if (!seen) {
                    up += 4;
                }
            }
            if (!seen && u == 0.5) {
                return -1;
            }
            best = Math.max(best, up);
        }
        return Math.min(best, 70);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fov(ViewportEvent.ComputeFov event) {
        if (active) {
            event.setFOV(fov);
        }
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        if (active) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void input(MovementInputUpdateEvent event) {
        if (active && endAt < 0) {
            event.getInput().forwardImpulse = 0;
            event.getInput().leftImpulse = 0;
            event.getInput().jumping = false;
            event.getInput().shiftKeyDown = false;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void click(InputEvent.InteractionKeyMappingTriggered event) {
        if (active && endAt < 0) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /** the HUD gives way to film bars */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void gui(RenderGuiEvent.Pre event) {
        if (!active) {
            return;
        }
        event.setCanceled(true);
        GuiGraphics g = event.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        FxClient.overlay(g);
        int w = g.guiWidth(), h = g.guiHeight();
        float in = Mth.clamp(age / 8F, 0, 1) * (endAt >= 0 ? Mth.clamp(1 - (age - endAt) / 12F, 0, 1) : 1);
        int bar = (int) (h * 0.105F * in);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        if (fade > 0.02F) {
            g.fill(0, 0, w, h, (int) (Mth.clamp(fade, 0, 1) * 255) << 24);
        }
        if (age < 70 && endAt < 0 && bar > 10) {
            Component c = Component.translatable("hud.katanaslendarias.cine_skip", mc.options.keyShift.getTranslatedKeyMessage());
            g.drawString(mc.font, c, w - mc.font.width(c) - 8, h - bar / 2 - 4, 0x88FFFFFF, false);
        }
    }
}
