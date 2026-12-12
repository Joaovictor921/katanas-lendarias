package com.katanaslendarias.combat;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.entity.FallingBladeEntity;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.KLNetwork;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * Server side of every move: damage, crowd control and sounds. All visuals are the mod's own effects
 * (see client.fx.Fx), sent with {@link KLNetwork#fx}. No vanilla particles are used anywhere.
 */
public final class KLEffects {
    private static final String CRIMSON_MARK = "katanaslendarias_crimson_mark";
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private KLEffects() {
    }

    // ------------------------------------------------------------------ helpers

    public static Theme theme(LivingEntity entity) {
        if (entity.getMainHandItem().getItem() instanceof KatanaItem katana) {
            return katana.theme();
        }
        return Theme.AURUM;
    }

    public static boolean isEnemy(@Nullable LivingEntity owner, LivingEntity target) {
        if (owner == null || target == owner || !target.isAlive() || target instanceof ArmorStand || target.getTags().contains(KLDragon.TAG)) {
            return false;
        }
        if (owner.isAlliedTo(target)) {
            return false;
        }
        if (target instanceof OwnableEntity ownable && ownable.getOwnerUUID() != null && ownable.getOwnerUUID().equals(owner.getUUID())) {
            return false;
        }
        if (owner instanceof Player p && target instanceof Player t) {
            return p.canHarmPlayer(t);
        }
        return true;
    }

    public static float baseDamage(LivingEntity owner) {
        return (float) owner.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    public static void hurt(LivingEntity owner, LivingEntity target, float amount) {
        DamageSource source = owner instanceof Player player ? owner.damageSources().playerAttack(player) : owner.damageSources().mobAttack(owner);
        target.invulnerableTime = 0;
        target.hurt(source, amount);
        target.invulnerableTime = 0;
    }

    public static List<LivingEntity> enemiesAround(LivingEntity owner, Vec3 center, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity e : owner.level().getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius))) {
            if (isEnemy(owner, e) && e.position().distanceToSqr(center) <= radius * radius) {
                out.add(e);
            }
        }
        return out;
    }

    public static List<LivingEntity> damageArea(LivingEntity owner, Vec3 center, double radius, float multiplier) {
        List<LivingEntity> hit = enemiesAround(owner, center, radius);
        float dmg = baseDamage(owner) * multiplier;
        for (LivingEntity e : hit) {
            hurt(owner, e, dmg);
        }
        return hit;
    }

    public static Vec3 forward(LivingEntity e) {
        float yaw = e.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
    }

    private static Vec3 right(LivingEntity e) {
        Vec3 f = forward(e);
        return new Vec3(-f.z, 0, f.x);
    }

    private static Vec3 mid(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() * 0.55, 0);
    }

    private static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static void fx(ServerLevel level, int kind, Vec3 pos, Vec3 vec, float a, float b, Theme t, int life) {
        KLNetwork.fx(level, kind, pos, vec, a, b, t, life);
    }

    @Nullable
    private static ServerLevel server(LivingEntity e) {
        return e.level() instanceof ServerLevel s ? s : null;
    }

    // ------------------------------------------------------------------ combo accents (Vanguard-style)

    /** A wide crescent of light following the swing. tilt: 0 = horizontal, 90 = vertical. */
    public static void comboSlash(LivingEntityPatch<?> patch, float tilt, float radius) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 f = forward(e);
        fx(level, SLASH, e.position().add(0, 1.0, 0).add(f.scale(0.2)), f, tilt, radius, theme(e), 9);
    }

    /** Flash-step: a long iai streak behind the wielder plus a horizontal crescent in front. */
    public static void dashFlash(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Theme t = theme(e);
        Vec3 f = forward(e);
        Vec3 at = e.position().add(0, 1.0, 0);
        fx(level, STREAK, at.subtract(f.scale(4.5)), at.add(f.scale(1.2)), 0.07F, 0, t, 10);
        fx(level, SLASH, at.add(f.scale(0.4)), f, -8, 2.6F, t, 9);
        play(level, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.6F);
    }

    public static void chargeGlow(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, AURA, e.position(), UP, 1.1F, 0, theme(e), 14);
        play(level, e.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8F, 1.6F);
    }

    /** Heavy cleave landing: vertical crescent, ground shockwave, light shake. */
    public static void cleaveImpact(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Theme t = theme(e);
        Vec3 f = forward(e);
        Vec3 c = e.position().add(f.scale(1.9));
        fx(level, SLASH, e.position().add(0, 1.2, 0), f, 90, 2.4F, t, 9);
        fx(level, RING, c.add(0, 0.05, 0), UP, 3.8F, 0, t, 12);
        fx(level, SPARKS, c.add(0, 0.2, 0), UP, 16, 0.5F, t, 14);
        fx(level, SHAKE, c, UP, 0.7F, 0, t, 0);
        for (LivingEntity hit : damageArea(e, c, 3.4, 0.5F)) {
            hit.push(0, 0.35, 0);
            hit.hurtMarked = true;
        }
        play(level, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.0F, 1.1F);
    }

    // ------------------------------------------------------------------ summoned blades

    public static void bladeImpact(ServerLevel level, @Nullable LivingEntity owner, Theme t, Vec3 at, float scale, float damage, float radius) {
        if (owner != null) {
            for (LivingEntity e : enemiesAround(owner, at, radius)) {
                hurt(owner, e, damage);
                if (scale > 4.0F) {
                    Vec3 push = e.position().subtract(at).normalize().scale(0.9);
                    e.push(push.x, 0.6, push.z);
                    e.hurtMarked = true;
                }
            }
        }
        if (scale > 4.0F) {
            fx(level, DOME, at, UP, 9.0F, 0, t, 22);
            fx(level, RING, at.add(0, 0.1, 0), UP, 12.0F, 0, t, 18);
            fx(level, RING, at.add(0, 0.3, 0), UP, 7.0F, 0, t, 12);
            fx(level, PILLAR, at, UP, 18.0F, 1.6F, t, 14);
            fx(level, SPARKS, at.add(0, 0.5, 0), UP, 40, 1.1F, t, 20);
            fx(level, SHAKE, at, UP, 2.2F, 0, t, 0);
            fx(level, FLASH, at, UP, scale > 20 ? 0.4F : 0.12F, 0, t, 0);
            play(level, at, SoundEvents.GENERIC_EXPLODE.value(), 2.5F, 0.7F);
            play(level, at, com.katanaslendarias.registry.KLSounds.SWORD_GIANT.get(), scale > 20 ? 7.0F : 4.0F, scale > 20 ? 0.75F : 1.0F);
        } else {
            fx(level, HIT, at.add(0, 0.3, 0), UP, 0.8F, 0, t, 7);
            fx(level, RING, at.add(0, 0.08, 0), UP, 1.4F, 0, t, 8);
            if (level.random.nextInt(3) == 0) {
                play(level, at, com.katanaslendarias.registry.KLSounds.SWORD_HIT.get(), 1.2F, 0.9F + level.random.nextFloat() * 0.5F);
            }
        }
    }

    // ------------------------------------------------------------------ skill: Portao Dourado (TikTok)

    private static Vec3 gateZone(LivingEntity e) {
        Vec3 f = forward(e);
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity t : enemiesAround(e, e.position().add(f.scale(8)), 12)) {
            Vec3 d = t.position().subtract(e.position());
            double dist = d.length();
            if (dist > 1.0E-3 && d.normalize().dot(f) > 0.2 && dist < bestDist) {
                best = t;
                bestDist = dist;
            }
        }
        return best != null ? best.position() : e.position().add(f.scale(7));
    }

    /** The gate hangs ahead of the wielder, tilted to face them (and the third-person camera behind them). */
    private static Vec3 gateCenter(LivingEntity e) {
        return e.position().add(forward(e).scale(6.0)).add(0, 8.5, 0);
    }

    private static Vec3 gateNormal(LivingEntity e) {
        return e.getEyePosition().subtract(gateCenter(e)).normalize();
    }

    /** Same basis as client Fx.Gate (FxDraw.perp). */
    private static Vec3 gatePoint(LivingEntity e, double ang, double r) {
        Vec3 n = gateNormal(e);
        Vec3 a = Math.abs(n.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 u = n.cross(a).normalize();
        Vec3 w = n.cross(u).normalize();
        return gateCenter(e).add(u.scale(Math.cos(ang) * r)).add(w.scale(Math.sin(ang) * r));
    }

    public static void goldenAura(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, AURA, e.position(), UP, 1.4F, 0, Theme.AURUM, 46);
        fx(level, RING, e.position().add(0, 0.05, 0), UP, 3.0F, 0, Theme.AURUM, 14);
        play(level, e.position(), SoundEvents.BEACON_POWER_SELECT, 1.2F, 1.4F);
    }

    public static void goldenGateOpen(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = gateCenter(e);
        fx(level, GATE, c, gateNormal(e), 10.0F, 0, Theme.AURUM, 44);
        fx(level, PILLAR, e.position(), UP, 14.0F, 0.5F, Theme.AURUM, 24);
        fx(level, FLASH, e.position(), UP, 0.35F, 0, Theme.AURUM, 0);
        play(level, e.position(), SoundEvents.BEACON_ACTIVATE, 2.0F, 1.4F);
        play(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 3.0F, 0.6F);
    }

    public static void goldenRain(LivingEntityPatch<?> patch, int count) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        RandomSource r = level.random;
        Vec3 c = gateCenter(e);
        Vec3 zone = gateZone(e);
        List<LivingEntity> targets = enemiesAround(e, zone, 12);
        float dmg = baseDamage(e) * 0.35F;
        for (int i = 0; i < count; i++) {
            // launch from one of the gate's 16 portals
            int portal = r.nextInt(16);
            double ang = portal * Math.PI * 2 / 16 + 0.2;
            Vec3 from = gatePoint(e, ang, 7.6);
            Vec3 to;
            if (!targets.isEmpty() && r.nextFloat() < 0.75F) {
                LivingEntity t = targets.get(r.nextInt(targets.size()));
                to = t.position().add(0, t.getBbHeight() * 0.5, 0);
            } else {
                to = zone.add((r.nextDouble() - 0.5) * 12, 0, (r.nextDouble() - 0.5) * 12);
            }
            Vec3 vel = to.subtract(from).normalize().scale(2.1 + r.nextDouble() * 0.5);
            level.addFreshEntity(FallingBladeEntity.create(level, e, Theme.AURUM, from, vel, 1.5F + r.nextFloat() * 0.5F, dmg, 1.6F));
        }
        play(level, c, SoundEvents.ARROW_SHOOT, 1.5F, 1.8F);
    }

    public static void goldenFinale(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 zone = gateZone(e);
        Vec3 side = right(e);
        Vec3 f = forward(e);
        float dmg = baseDamage(e) * 2.0F;
        Vec3[] spots = {zone, zone.add(side.scale(5.0)).add(f.scale(-1.5)), zone.add(side.scale(-5.0)).add(f.scale(-1.5))};
        for (int i = 0; i < spots.length; i++) {
            Vec3 from = spots[i].add(0, 34 + i * 4, 0);
            level.addFreshEntity(FallingBladeEntity.create(level, e, Theme.AURUM, from, new Vec3(0, -2.6, 0), 15.0F, dmg, 5.5F));
        }
        fx(level, FLASH, e.position(), UP, 0.6F, 0, Theme.AURUM, 0);
        fx(level, SLASH, e.position().add(0, 1.2, 0), f, 90, 3.0F, Theme.AURUM, 10);
        play(level, e.position(), SoundEvents.TRIDENT_THUNDER.value(), 2.5F, 0.6F);
        play(level, e.position(), SoundEvents.WITHER_SHOOT, 1.2F, 1.6F);
    }

    // ------------------------------------------------------------------ skill: Lua Rubra

    public static void crimsonStance(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, AURA, e.position(), UP, 1.2F, 0, Theme.CRIMSON, 20);
        fx(level, RING, e.position().add(0, 0.05, 0), UP, 2.6F, 0, Theme.CRIMSON, 12);
        play(level, e.position(), SoundEvents.ENDER_EYE_DEATH, 1.0F, 0.6F);
    }

    public static void crimsonDash(LivingEntityPatch<?> patch, float tilt) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 f = forward(e);
        Vec3 chest = e.position().add(0, 1.0, 0);
        fx(level, STREAK, chest.subtract(f.scale(3.2)), chest.add(f.scale(0.8)), 0.08F, 0, Theme.CRIMSON, 12);
        fx(level, SLASH, chest, f, tilt, 3.2F, Theme.CRIMSON, 10);
        long now = level.getGameTime();
        for (LivingEntity hit : damageArea(e, chest, 4.0, 0.9F)) {
            hit.getPersistentData().putLong(CRIMSON_MARK, now);
        }
        play(level, chest, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.7F);
        play(level, chest, SoundEvents.TRIDENT_RIPTIDE_1.value(), 0.8F, 1.5F);
    }

    /** The sheath clicks shut and every marked enemy is cut at once. */
    public static void crimsonFinale(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        float dmg = baseDamage(e) * 1.6F;
        play(level, e.position(), SoundEvents.IRON_TRAPDOOR_CLOSE, 1.0F, 1.8F);
        boolean any = false;
        for (LivingEntity hit : enemiesAround(e, e.position(), 18)) {
            long mark = hit.getPersistentData().getLong(CRIMSON_MARK);
            if (mark == 0 || now - mark > 80) {
                continue;
            }
            any = true;
            hit.getPersistentData().remove(CRIMSON_MARK);
            Vec3 c = mid(hit);
            fx(level, CUT_X, c, UP, Math.max(1.4F, hit.getBbHeight() * 1.1F), 0, Theme.CRIMSON, 12);
            hurt(e, hit, dmg);
            hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
            play(level, c, SoundEvents.PLAYER_ATTACK_CRIT, 1.2F, 0.8F);
        }
        if (any) {
            fx(level, FLASH, e.position(), UP, 0.3F, 0, Theme.CRIMSON, 0);
            fx(level, SHAKE, e.position(), UP, 0.8F, 0, Theme.CRIMSON, 0);
        }
    }

    // ------------------------------------------------------------------ skill: Mil Cortes da Tempestade

    public static void stormCut(LivingEntityPatch<?> patch, float tilt) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 f = forward(e);
        Vec3 chest = e.position().add(0, 1.1, 0);
        fx(level, SLASH, chest, f, tilt, 2.4F, Theme.STORM, 7);
        float dmg = baseDamage(e) * 0.35F;
        for (LivingEntity hit : enemiesAround(e, chest, 3.6)) {
            Vec3 d = hit.position().subtract(e.position());
            if (d.lengthSqr() < 1.0 || d.normalize().dot(f) > 0.2) {
                hurt(e, hit, dmg);
                fx(level, HIT, mid(hit), f, 0.8F, 0, Theme.STORM, 6);
            }
        }
        play(level, chest, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 1.7F + level.random.nextFloat() * 0.3F);
    }

    public static void stormSpin(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 f = forward(e);
        fx(level, SLASH, e.position().add(0, 1.0, 0), f, 0, 3.0F, Theme.STORM, 8);
        fx(level, SLASH, e.position().add(0, 1.0, 0), f.scale(-1), 0, 3.0F, Theme.STORM, 8);
        damageArea(e, e.position().add(0, 1, 0), 3.4, 0.4F);
        play(level, e.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 1.2F);
    }

    public static void stormFinale(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = e.position();
        fx(level, RING, c.add(0, 0.1, 0), UP, 7.0F, 0, Theme.STORM, 14);
        fx(level, SPARKS, c.add(0, 1, 0), UP, 30, 0.9F, Theme.STORM, 16);
        float dmg = baseDamage(e) * 1.2F;
        int bolts = 0;
        for (LivingEntity hit : enemiesAround(e, c, 9)) {
            if (bolts++ < 6) {
                fx(level, LIGHTNING, hit.position().add(0, 22, 0), hit.position(), 0, 0, Theme.STORM, 9);
                fx(level, RING, hit.position().add(0, 0.1, 0), UP, 2.2F, 0, Theme.STORM, 10);
            }
            hurt(e, hit, dmg);
            hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 2));
        }
        if (bolts == 0) {
            Vec3 at = c.add(forward(e).scale(4));
            fx(level, LIGHTNING, at.add(0, 22, 0), at, 0, 0, Theme.STORM, 9);
        }
        fx(level, FLASH, c, UP, 0.4F, 0, Theme.STORM, 0);
        fx(level, SHAKE, c, UP, 1.0F, 0, Theme.STORM, 0);
        play(level, c, SoundEvents.TRIDENT_THUNDER.value(), 1.5F, 1.2F);
        play(level, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ skill: Eclipse do Vazio

    public static void voidRise(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, RING, e.position().add(0, 0.05, 0), UP, 3.0F, 0, Theme.VOID, 12);
        fx(level, AURA, e.position(), UP, 1.0F, 0, Theme.VOID, 16);
        play(level, e.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.0F, 1.4F);
    }

    public static void voidSpin(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 f = forward(e);
        Vec3 c = e.position().add(f.scale(0.9)).add(0, 3.4, 0);
        fx(level, SLASH, c, f, 90, 1.8F, Theme.VOID, 7);
        play(level, c, SoundEvents.PLAYER_ATTACK_SWEEP, 0.9F, 0.6F);
    }

    private static Vec3 voidCenter(LivingEntity e) {
        return e.position().add(forward(e).scale(2.4)).add(0, 1.2, 0);
    }

    public static void voidImpact(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = voidCenter(e);
        fx(level, BLACK_HOLE, c, UP, 1.6F, 0, Theme.VOID, 18);
        fx(level, RING, e.position().add(forward(e).scale(1.6)).add(0, 0.05, 0), UP, 6.0F, 0, Theme.VOID, 12);
        fx(level, SHAKE, c, UP, 1.2F, 0, Theme.VOID, 0);
        damageArea(e, c, 6.0, 1.2F);
        voidPull(patch);
        play(level, c, SoundEvents.WARDEN_SONIC_BOOM, 2.0F, 0.8F);
    }

    public static void voidPull(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        if (server(e) == null) {
            return;
        }
        Vec3 c = voidCenter(e);
        for (LivingEntity hit : enemiesAround(e, c, 10)) {
            Vec3 pull = c.subtract(hit.position()).normalize().scale(0.7);
            hit.setDeltaMovement(pull.x, 0.2, pull.z);
            hit.hurtMarked = true;
        }
    }

    public static void voidCollapse(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = voidCenter(e);
        for (LivingEntity hit : damageArea(e, c, 6.0, 1.0F)) {
            Vec3 push = hit.position().subtract(c).normalize().scale(1.4);
            hit.setDeltaMovement(push.x, 0.55, push.z);
            hit.hurtMarked = true;
        }
        fx(level, DOME, c.subtract(0, 1.2, 0), UP, 7.0F, 0, Theme.VOID, 18);
        fx(level, RING, c.subtract(0, 1.1, 0), UP, 9.0F, 0, Theme.VOID, 16);
        fx(level, SPARKS, c, UP, 36, 1.0F, Theme.VOID, 18);
        fx(level, FLASH, c, UP, 0.35F, 0, Theme.VOID, 0);
        fx(level, SHAKE, c, UP, 1.8F, 0, Theme.VOID, 0);
        play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.5F);
        play(level, c, SoundEvents.END_PORTAL_SPAWN, 0.8F, 1.6F);
    }
}
