package com.katanaslendarias.combat;

import static com.katanaslendarias.combat.ArmorPowers.*;
import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import com.katanaslendarias.entity.FallingBladeEntity;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.KLNetwork;
import com.katanaslendarias.registry.KLSounds;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.Rotations;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The other powers of the armours: dashes, volleys, storms, illusions, going back in time... */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
final class ArmorArts {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final String VEIL = "katanaslendarias_veil", DECOY = "katanaslendarias_decoy", IFRAME = "katanaslendarias_iframe", SAFEFALL = "katanaslendarias_nofall";

    private ArmorArts() {
    }

    private static void later(ServerLevel l, int t, Runnable r) {
        KLPowers.later(l, t, r);
    }

    /** what the player points at: the enemy nearest to the crosshair, or the block */
    private static Vec3 aim(ServerPlayer p, double reach) {
        LivingEntity t = target(p, reach);
        if (t != null) {
            return t.position().add(0, t.getBbHeight() * 0.5, 0);
        }
        Vec3 eye = p.getEyePosition();
        return p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
    }

    private static LivingEntity target(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return KLEffects.enemiesAround(p, eye.add(look.scale(reach * 0.5)), reach * 0.6).stream()
            .filter(e -> e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye).normalize().dot(look) > 0.9 && p.hasLineOfSight(e))
            .min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    private static List<LivingEntity> nearest(ServerPlayer p, Vec3 c, double r, int n) {
        return KLEffects.enemiesAround(p, c, r).stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(c))).limit(n).toList();
    }

    private static Vec3 middle(LivingEntity e) {
        return e.position().add(0, e.getBbHeight() * 0.55, 0);
    }

    private static void strike(ServerPlayer p, LivingEntity e, ArmorSet s, float mult) {
        e.invulnerableTime = 0;
        KLEffects.hurt(p, e, power(p, s, mult));
    }

    // ------------------------------------------------------------------ Andorinha: cut skimming the ground
    static boolean skim(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("tsubame_dash"));
        Vec3 from = p.position().add(0, 0.9, 0), f = flat(p);
        later(level, 3, () -> {
            launch(p, f.x * 2.1, 0.18, f.z * 2.1);
            p.getPersistentData().putLong(IFRAME, level.getGameTime() + 8);
            p.getPersistentData().putBoolean(SAFEFALL, true);
            sound(level, from, KLSounds.SWING.get(), 1.2F, 1.2F);
            sound(level, from, KLSounds.FLY.get(), 0.6F, 1.5F);
        });
        later(level, 8, () -> {
            Vec3 to = p.position().add(0, 0.9, 0);
            fx(level, STREAK, from, to, 0.35F, 0, Theme.WIND, 10);
            fx(level, SLASH, to.add(f), f, 12, 2.4F, Theme.WIND, 8);
            for (LivingEntity e : KLEffects.enemiesAround(p, from.add(to).scale(0.5), from.distanceTo(to) * 0.5 + 2)) {
                strike(p, e, ArmorSet.TSUBAME, 1.2F);
                launch(e, f.x * 0.5, 0.5, f.z * 0.5);
                fx(level, HIT, middle(e), f, 1.0F, 0, Theme.WIND, 7);
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ Nevoa: gone for six seconds, body, armour and blade; the first blow ends it
    static boolean veil(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("kiri_veil"));
        later(level, 7, () -> {
            Vec3 c = p.position();
            fx(level, RING, c.add(0, 0.1, 0), UP, 4.5F, 0, Theme.SILENT, 14);
            KLNetwork.fx(level, GHOST, c, UP, p.getId(), ArmorSet.KIRI.ordinal(), Theme.SILENT, 24);
            sound(level, c, KLSounds.BLINK.get(), 1.0F, 0.6F);
            p.getPersistentData().putLong(VEIL, level.getGameTime() + 120);
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 120, 0, false, false, true));
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 1, false, false));
            for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(c, c).inflate(24), m -> m.getTarget() == p)) {
                m.setTarget(null);
            }
        });
        return true;
    }

    /** a blow out of nowhere hits harder, and shows where you are */
    @SubscribeEvent
    public static void ambush(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof ServerPlayer p && event.getEntity() != p && p.hasEffect(MobEffects.INVISIBILITY)
            && p.getPersistentData().getLong(VEIL) > p.level().getGameTime() && ArmorSet.worn(p) == ArmorSet.KIRI) {
            event.setAmount(event.getAmount() * 1.5F);
            p.getPersistentData().remove(VEIL);
            p.removeEffect(MobEffects.INVISIBILITY);
            KLNetwork.fx(p.serverLevel(), GHOST, p.position(), Vec3.ZERO, -1, ArmorSet.KIRI.ordinal(), Theme.SILENT, 14);
        }
    }

    @SubscribeEvent
    public static void hidden(LivingChangeTargetEvent event) {
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer p && p.getPersistentData().getLong(VEIL) > p.level().getGameTime()) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ Tartaruga: a spinning shell that runs over everything
    static boolean spin(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("kame_spin"));
        protect(p, level, ArmorSet.KAME, 28);
        KLNetwork.fx(level, SHELL, p.position(), Vec3.ZERO, p.getId(), 1.3F, Theme.NATURE, 28);
        sound(level, p.position(), KLSounds.SHELL.get(), 0.8F, 1.6F);
        for (int i = 0; i < 12; i++) {
            final int k = i;
            later(level, 3 + i * 2, () -> {
                Vec3 f = flat(p), c = p.position();
                launch(p, f.x * 0.85, Math.min(p.getDeltaMovement().y, 0.1), f.z * 0.85);
                if (k % 3 == 0) {
                    fx(level, RING, c.add(0, 0.5, 0), UP, 2.6F, 0, Theme.NATURE, 8);
                    sound(level, c, KLSounds.SPIN.get(), 1.0F, 0.8F);
                }
                for (LivingEntity e : KLEffects.enemiesAround(p, c, 2.4)) {
                    strike(p, e, ArmorSet.KAME, 0.45F);
                    Vec3 out = e.position().subtract(c).multiply(1, 0, 1).normalize();
                    launch(e, out.x * 0.9 + f.x * 0.5, 0.35, out.z * 0.9 + f.z * 0.5);
                }
            });
        }
        return true;
    }

    // ------------------------------------------------------------------ Tengu
    static boolean feathers(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("tengu_feathers"));
        Vec3 f = flat(p), side = new Vec3(-f.z, 0, f.x);
        for (int i = 0; i < 11; i++) {
            final int k = i;
            later(level, 6 + i, () -> {
                Vec3 from = p.getEyePosition().add(side.scale((k - 5) * 0.32)).add(0, 0.5 - Math.abs(k - 5) * 0.08, 0);
                Vec3 to = aim(p, 30).add((level.random.nextDouble() - 0.5) * 1.2, (level.random.nextDouble() - 0.5) * 0.8, (level.random.nextDouble() - 0.5) * 1.2);
                fx(level, STREAK, from, to, 0.11F, 0, Theme.SHADOW, 6);
                fx(level, SPARKS, to, UP, 5, 0.3F, Theme.CRIMSON, 8);
                sound(level, from, KLSounds.SWING.get(), 0.5F, 1.7F);
                for (LivingEntity e : nearest(p, to, 1.6, 3)) {
                    strike(p, e, ArmorSet.TENGU, 0.34F);
                    fx(level, HIT, middle(e), to.subtract(from), 0.7F, 0, Theme.CRIMSON, 6);
                }
            });
        }
        return true;
    }

    static boolean gale(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("tengu_gale"));
        later(level, 7, () -> {
            Vec3 f = flat(p), c = p.position();
            fx(level, TORNADO, c.add(f.scale(6)), Vec3.ZERO, 11.0F, 3.4F, Theme.WIND, 34);
            fx(level, SLASH, c.add(0, 1, 0).add(f.scale(2)), f, -20, 3.2F, Theme.WIND, 9);
            sound(level, c, KLSounds.FLY.get(), 1.8F, 0.65F);
            for (LivingEntity e : KLEffects.enemiesAround(p, c.add(f.scale(6)), 8)) {
                if (e.position().subtract(c).normalize().dot(f) > 0.35) {
                    strike(p, e, ArmorSet.TENGU, 0.9F);
                    launch(e, f.x * 2.3, 0.85, f.z * 2.3);
                }
            }
            for (Projectile q : level.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(12), q -> q.getOwner() != p)) {
                q.setDeltaMovement(f.scale(Math.max(0.8, q.getDeltaMovement().length())));
                q.hurtMarked = true;
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ Oni
    static boolean warCry(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("oni_roar"));
        later(level, 7, () -> {
            Vec3 c = p.position();
            sound(level, c, KLSounds.ONI.get(), 2.4F, 0.85F);
            fx(level, RING, c.add(0, 1, 0), UP, 14.0F, 0, Theme.INFERNO, 18);
            fx(level, RING, c.add(0, 0.2, 0), UP, 9.0F, 0, Theme.CRIMSON, 14);
            fx(level, SHAKE, c, UP, 1.6F, 0, Theme.INFERNO, 0);
            fx(level, AURA, c, UP, 1.1F, 0, Theme.INFERNO, 50);
            p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 2));
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 2));
            for (LivingEntity e : KLEffects.enemiesAround(p, c, 12)) {
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
                Vec3 out = e.position().subtract(c).multiply(1, 0, 1).normalize();
                launch(e, out.x * 0.7, 0.25, out.z * 0.7);
                if (e instanceof Mob m && !(m.getMaxHealth() > 100)) {
                    m.setTarget(null);
                    m.getNavigation().moveTo(e.getX() + out.x * 14, e.getY(), e.getZ() + out.z * 14, 1.4);
                }
            }
        });
        return true;
    }

    static boolean fireFist(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("oni_fist"));
        later(level, 5, () -> {
            Vec3 from = p.getEyePosition().add(p.getLookAngle()).add(0, -0.3, 0), to = aim(p, 22);
            int fly = Mth.clamp((int) (from.distanceTo(to) / 2.4), 2, 10);
            fx(level, SUN, from, to, 0.62F, 1, Theme.INFERNO, fly);
            fx(level, STREAK, from, to, 0.16F, 0, Theme.INFERNO, fly + 2);
            later(level, fly, () -> {
                fx(level, BLAST, to, UP, 3.4F, 1, Theme.INFERNO, 0);
                KLTerrain.crater(level, to, 1.8, Theme.INFERNO);
                for (LivingEntity e : KLEffects.enemiesAround(p, to, 3.6)) {
                    strike(p, e, ArmorSet.ONI, 1.5F);
                    e.igniteForSeconds(5);
                    Vec3 out = e.position().subtract(to).normalize();
                    launch(e, out.x * 0.8, 0.5, out.z * 0.8);
                }
            });
        });
        return true;
    }

    // ------------------------------------------------------------------ Kitsune
    static boolean nineFlames(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("kitsune_flames"));
        sound(level, p.position(), KLSounds.BLOOM.get(), 1.0F, 0.8F);
        for (int i = 0; i < 9; i++) {
            final int k = i;
            later(level, 4, () -> {
                double a = k * Math.PI * 2 / 9;
                fx(level, SUN, p.position().add(Math.cos(a) * 1.8, 2.1 + 0.4 * Math.sin(a * 2), Math.sin(a) * 1.8), Vec3.ZERO, 0.3F, 0, Theme.STORM, 10 + k * 2);
            });
            later(level, 14 + i * 2, () -> {
                double a = k * Math.PI * 2 / 9;
                Vec3 from = p.position().add(Math.cos(a) * 1.8, 2.1 + 0.4 * Math.sin(a * 2), Math.sin(a) * 1.8);
                List<LivingEntity> near = nearest(p, p.position().add(flat(p).scale(8)), 18, 9);
                Vec3 to = near.isEmpty() ? aim(p, 24) : middle(near.get(k % near.size()));
                fx(level, SUN, from, to, 0.45F, 1, Theme.STORM, 6);
                later(level, 6, () -> {
                    fx(level, BLAST, to, UP, 1.5F, 1, Theme.STORM, 0);
                    for (LivingEntity e : KLEffects.enemiesAround(p, to, 1.9)) {
                        strike(p, e, ArmorSet.KITSUNE, 0.5F);
                        e.igniteForSeconds(4);
                    }
                });
            });
        }
        return true;
    }

    /** four copies of you draw every enemy; they burst into foxfire */
    static boolean illusions(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("kitsune_illusion"));
        later(level, 6, () -> {
            List<ArmorStand> copies = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                double a = Math.toRadians(p.getYRot() + 45 + i * 90);
                Vec3 at = p.position().add(-Math.sin(a) * 3.2, 0, Math.cos(a) * 3.2);
                ArmorStand s = new ArmorStand(EntityType.ARMOR_STAND, level);
                s.setPos(KLUltimates.below(level, at.add(0, 1.5, 0)));
                s.setYRot(p.getYRot() + (i - 1.5F) * 25);
                s.setInvulnerable(true);
                s.setNoBasePlate(true);
                s.setShowArms(true);
                s.setCustomName(p.getDisplayName());
                s.addTag(DECOY);
                for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND}) {
                    s.setItemSlot(slot, p.getItemBySlot(slot).copy());
                }
                s.setRightArmPose(new Rotations(-70 + i * 15, 10, 0));
                s.setLeftArmPose(new Rotations(-40, -15 + i * 8, 0));
                s.setRightLegPose(new Rotations(-18, 0, 4));
                s.setLeftLegPose(new Rotations(16, 0, -4));
                level.addFreshEntity(s);
                KLNetwork.fx(level, GHOST, s.position(), Vec3.ZERO, -1, ArmorSet.KITSUNE.ordinal(), Theme.STORM, 16);
                copies.add(s);
            }
            sound(level, p.position(), KLSounds.BLINK.get(), 1.2F, 1.15F);
            p.getPersistentData().putLong(VEIL, level.getGameTime() + 80);
            for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(p.position(), p.position()).inflate(20), m -> m.getTarget() == p)) {
                ArmorStand s = copies.get(level.random.nextInt(copies.size()));
                m.setTarget(null);
                m.getNavigation().moveTo(s.getX(), s.getY(), s.getZ(), 1.25);
            }
            later(level, 80, () -> {
                for (ArmorStand s : copies) {
                    Vec3 at = s.position();
                    s.discard();
                    fx(level, BLAST, at.add(0, 0.5, 0), UP, 2.6F, 1, Theme.STORM, 0);
                    for (LivingEntity e : KLEffects.enemiesAround(p, at, 3.4)) {
                        strike(p, e, ArmorSet.KITSUNE, 1.1F);
                        e.igniteForSeconds(5);
                    }
                }
            });
        });
        return true;
    }

    /** copies left over from a world that was closed in the middle of it do not come back, and nobody can undress one */
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() && event.getEntity() instanceof ArmorStand s && s.getTags().contains(DECOY)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void undress(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.getTarget() instanceof ArmorStand s && s.getTags().contains(DECOY)) {
            event.setCanceled(true);
        }
    }

    // ------------------------------------------------------------------ Ryujin
    static boolean storm(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("ryujin_storm"));
        sound(level, p.position(), KLSounds.DRAGON.get(), 1.4F, 1.25F);
        fx(level, MIST, p.position(), UP, 15.0F, 15.0F, Theme.STORM, 70);
        for (int i = 0; i < 10; i++) {
            final int k = i;
            later(level, 20 + i * 4, () -> {
                List<LivingEntity> near = nearest(p, p.position(), 22, 10);
                Vec3 at;
                if (near.isEmpty()) {
                    double a = level.random.nextDouble() * Math.PI * 2, d = 4 + level.random.nextDouble() * 9;
                    at = KLUltimates.below(level, p.position().add(Math.cos(a) * d, 4, Math.sin(a) * d));
                } else {
                    at = near.get(k % near.size()).position();
                }
                fx(level, LIGHTNING, at.add((k % 3 - 1) * 2, 17, 1), at, 0, 0, Theme.STORM, 8);
                fx(level, BLAST, at, UP, 2.2F, 1, Theme.STORM, 0);
                for (LivingEntity e : KLEffects.enemiesAround(p, at, 2.6)) {
                    strike(p, e, ArmorSet.RYUJIN, 0.9F);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3));
                }
            });
        }
        return true;
    }

    static boolean scales(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("ryujin_scales"));
        sound(level, p.position(), KLSounds.BLOOM.get(), 1.2F, 0.7F);
        later(level, 14, () -> {
            Vec3 c = p.position();
            protect(p, level, ArmorSet.RYUJIN, 100);
            KLNetwork.fx(level, SHELL, c, Vec3.ZERO, p.getId(), 1.65F, Theme.TIDE, 100);
            fx(level, RING, c.add(0, 0.2, 0), UP, 6.5F, 0, Theme.TIDE, 16);
            fx(level, SPARKS, c.add(0, 1, 0), UP, 40, 0.6F, Theme.TIDE, 16);
            sound(level, c, KLSounds.SHELL.get(), 0.9F, 1.3F);
            p.heal(8);
            p.clearFire();
            p.removeEffect(MobEffects.POISON);
            p.removeEffect(MobEffects.WITHER);
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
            for (LivingEntity e : KLEffects.enemiesAround(p, c, 6)) {
                Vec3 out = e.position().subtract(c).normalize();
                launch(e, out.x * 1.5, 0.45, out.z * 1.5);
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ Tsukuyomi
    static boolean moonBlades(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("tsukuyomi_blades"));
        for (int w = 0; w < 2; w++) {
            final int wave = w;
            for (int s = 0; s < 5; s++) {
                final int step = s;
                later(level, 6 + w * 7 + s * 2, () -> {
                    Vec3 c = p.position().add(0, 1.1, 0);
                    double d = 1.8 + step * 2.1;
                    for (int i = 0; i < 7; i++) {
                        double a = i * Math.PI * 2 / 7 + wave * 0.45;
                        Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
                        fx(level, SLASH, c.add(dir.scale(d)), dir, wave == 0 ? 10 : -25, 1.4F + step * 0.18F, Theme.LUNAR, 6);
                    }
                    if (step == 0) {
                        sound(level, c, KLSounds.SWING.get(), 1.4F, 0.8F + wave * 0.2F);
                    }
                    for (LivingEntity e : KLEffects.enemiesAround(p, c, d + 1.6)) {
                        double q = e.position().subtract(c).multiply(1, 0, 1).length();
                        if (q > d - 1.6) {
                            strike(p, e, ArmorSet.TSUKUYOMI, 0.8F);
                            fx(level, HIT, middle(e), e.position().subtract(c), 0.9F, 0, Theme.LUNAR, 6);
                        }
                    }
                });
            }
        }
        return true;
    }

    private record Moment(ResourceKey<Level> dim, Vec3 pos, float yaw, float pitch, float hp) {
    }

    private static final Map<Player, Deque<Moment>> PAST = new WeakHashMap<>();

    /** remembers the last five seconds of whoever wears the armour of the moon */
    @SubscribeEvent
    public static void remember(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 5 != 0) {
            return;
        }
        if (ArmorSet.worn(p) != ArmorSet.TSUKUYOMI || !p.isAlive()) {
            PAST.remove(p);
            return;
        }
        Deque<Moment> q = PAST.computeIfAbsent(p, k -> new ArrayDeque<>());
        q.addLast(new Moment(p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), p.getHealth()));
        while (q.size() > 20) {
            q.removeFirst();
        }
    }

    static boolean rewind(ServerPlayer p, ServerLevel level) {
        Deque<Moment> q = PAST.get(p);
        if (q == null || q.size() < 4 || q.peekFirst().dim != level.dimension()) {
            return false;
        }
        play(p, KLAnimations.ARMS.get("tsukuyomi_rewind"));
        sound(level, p.position(), KLSounds.TIME.get(), 1.0F, 1.5F);
        List<Moment> path = new ArrayList<>(q);
        later(level, 6, () -> {
            if (!p.isAlive()) {
                return;
            }
            Moment m = path.get(0);
            for (int i = path.size() - 1; i > 0; i -= 2) {
                Vec3 a = path.get(i).pos, b = path.get(Math.max(0, i - 2)).pos;
                if (a.distanceToSqr(b) > 0.05) {
                    fx(level, STREAK, a.add(0, 1, 0), b.add(0, 1, 0), 0.12F, 0, Theme.LUNAR, 14);
                }
            }
            KLNetwork.fx(level, GHOST, p.position(), m.pos.subtract(p.position()), p.getId(), ArmorSet.TSUKUYOMI.ordinal(), Theme.LUNAR, 20);
            float best = p.getHealth();
            for (Moment x : path) {
                best = Math.max(best, x.hp);
            }
            p.teleportTo(level, m.pos.x, m.pos.y, m.pos.z, m.yaw, m.pitch);
            p.setHealth(Math.min(p.getMaxHealth(), best));
            p.clearFire();
            p.fallDistance = 0;
            p.getPersistentData().putBoolean(SAFEFALL, true);
            p.getPersistentData().putLong(IFRAME, level.getGameTime() + 12);
            fx(level, GATE, m.pos.add(0, 0.1, 0), UP, 1.8F, 0, Theme.LUNAR, 18);
            PAST.remove(p);
        });
        return true;
    }

    // ------------------------------------------------------------------ Shogun
    /** runs through up to five enemies, one cut each */
    static boolean rush(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("shogun_rush"));
        Vec3 f = flat(p);
        List<LivingEntity> line = KLEffects.enemiesAround(p, p.position().add(f.scale(8)), 11).stream()
            .filter(e -> e.position().subtract(p.position()).normalize().dot(f) > 0.3).sorted(Comparator.comparingDouble(e -> e.distanceToSqr(p))).limit(5).toList();
        p.getPersistentData().putLong(IFRAME, level.getGameTime() + 8 + line.size() * 4);
        if (line.isEmpty()) {
            Vec3 from = p.position().add(0, 1, 0);
            later(level, 4, () -> launch(p, f.x * 2.4, 0.12, f.z * 2.4));
            later(level, 9, () -> {
                fx(level, STREAK, from, p.position().add(0, 1, 0), 0.4F, 0, Theme.FROST, 10);
                fx(level, SLASH, p.position().add(0, 1, 0).add(f), f, 10, 2.8F, Theme.FROST, 8);
                sound(level, p.position(), KLSounds.SWING.get(), 1.2F, 0.9F);
            });
            return true;
        }
        for (int i = 0; i < line.size(); i++) {
            final LivingEntity t = line.get(i);
            later(level, 4 + i * 4, () -> {
                if (!t.isAlive() || !p.isAlive()) {
                    return;
                }
                Vec3 from = p.position(), d = t.position().subtract(from).multiply(1, 0, 1);
                d = d.lengthSqr() < 1.0E-3 ? f : d.normalize();
                // behind the enemy if there is room, else right in front of it, else from where you stand
                Vec3 to = from;
                for (double off : new double[] {t.getBbWidth() * 0.5 + 1.1, -t.getBbWidth() * 0.5 - 0.9}) {
                    Vec3 spot = t.position().add(d.scale(off)).add(0, 0.05, 0);
                    if (level.noCollision(p, p.getDimensions(p.getPose()).makeBoundingBox(spot)) && level.getBlockState(net.minecraft.core.BlockPos.containing(spot).below(2)).getFluidState().isEmpty()) {
                        to = spot;
                        break;
                    }
                }
                KLNetwork.fx(level, GHOST, from, d, p.getId(), ArmorSet.SHOGUN.ordinal(), Theme.FROST, 12);
                float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
                p.teleportTo(level, to.x, to.y, to.z, yaw, p.getXRot());
                fx(level, STREAK, from.add(0, 1, 0), to.add(0, 1, 0), 0.22F, 0, Theme.FROST, 8);
                fx(level, CUT_X, middle(t), d, 1.6F, 0, Theme.FROST, 10);
                sound(level, to, KLSounds.DRAW.get(), 0.8F, 1.3F);
                strike(p, t, ArmorSet.SHOGUN, 1.4F);
                launch(t, 0, 0.35, 0);
            });
        }
        return true;
    }

    static boolean spears(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ARMS.get("shogun_spears"));
        Vec3 c = aim(p, 32);
        fx(level, GATE, c.add(0, 13, 0), UP, 5.5F, 0, Theme.FROST, 60);
        for (int i = 0; i < 18; i++) {
            final int k = i;
            later(level, 14 + i * 2, () -> {
                double a = k * 2.39996, d = Math.sqrt((k + 0.5) / 18) * 5;
                Vec3 from = c.add(Math.cos(a) * d, 13, Math.sin(a) * d);
                level.addFreshEntity(FallingBladeEntity.create(level, p, Theme.FROST, from, new Vec3(0, -1.9, 0), 1.7F, power(p, ArmorSet.SHOGUN, 0.7F), 2.0F));
                sound(level, from, KLSounds.SWING.get(), 0.8F, 0.6F);
            });
        }
        return true;
    }
}
