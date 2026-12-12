package com.katanaslendarias.combat;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.KLNetwork;
import com.katanaslendarias.net.PowerPayloads;
import com.katanaslendarias.registry.KLSounds;
import java.util.Comparator;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** Powers of the samurai armours (full set): short flights, teleports, the giant specter... Each has its own body animation, without film camera. */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
public final class ArmorPowers {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final ResourceLocation FLIGHT = KatanasLendarias.id("armor_flight");
    private static final String CD = "katanaslendarias_cd_", GUARD = "katanaslendarias_shell", GUARD_SET = "katanaslendarias_shell_set", NOFALL = "katanaslendarias_nofall", SAFE = "katanaslendarias_safe";

    private ArmorPowers() {
    }

    // ------------------------------------------------------------------ helpers

    static void fx(ServerLevel l, int kind, Vec3 pos, Vec3 vec, float a, float b, Theme t, int life) {
        KLNetwork.fx(l, kind, pos, vec, a, b, t, life);
    }

    static void sound(ServerLevel l, Vec3 at, SoundEvent s, float v, float p) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, v, p);
    }

    static void play(ServerPlayer p, AnimationManager.AnimationAccessor<?> anim) {
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (patch != null && anim != null) {
            patch.playAnimationSynchronized((AnimationManager.AnimationAccessor) anim, 0.0F);
        }
    }

    static Vec3 flat(ServerPlayer p) {
        return Vec3.directionFromRotation(0, p.getYRot());
    }

    static void launch(LivingEntity e, double x, double y, double z) {
        e.setDeltaMovement(x, y, z);
        e.hurtMarked = true;
    }

    /** attack strength of the wearer, never weaker than the armour itself */
    static float power(ServerPlayer p, ArmorSet s, float mult) {
        return Math.max(KLEffects.baseDamage(p), 5.0F + 3.0F * s.tier) * mult;
    }

    /** farthest free spot along the look, or null */
    private static Vec3 spot(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        HitResult hit = p.level().clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        double max = hit.getLocation().distanceTo(eye);
        for (double d = max; d > 1.5; d -= 0.5) {
            Vec3 base = eye.add(look.scale(d));
            for (double up : new double[] {-p.getEyeHeight(), 0.05, 1.05}) {
                AABB box = p.getDimensions(p.getPose()).makeBoundingBox(base.add(0, up, 0));
                if (p.level().noCollision(p, box)) {
                    return base.add(0, up, 0);
                }
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ entry

    public static void use(ServerPlayer p, int i) {
        ArmorSet s = ArmorSet.worn(p);
        if (s == null || i < 0 || i >= s.powers() || p.isSpectator() || !p.isAlive()) {
            return;
        }
        long now = p.level().getGameTime();
        if (KLUltimates.inUltimate(p)) {
            return;
        }
        if (Samurai.state(p).flight >= 0 && i == 0 && (s == ArmorSet.TSUBAME || s == ArmorSet.TENGU || s == ArmorSet.RYUJIN)) {
            land(p);
            return;
        }
        String key = CD + "armor" + s.ordinal() + "_" + i;
        if (p.getPersistentData().getLong(key) > now) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.5F, 0.7F);
            return;
        }
        ServerLevel level = p.serverLevel();
        boolean done = switch (s) {
            case TSUBAME -> i == 0 ? fly(p, level, s, KLAnimations.TSUBAME, 60, 7, 0.75) : ArmorArts.skim(p, level);
            case KIRI -> i == 0 ? blink(p, level, s, KLAnimations.KIRI, 12) : ArmorArts.veil(p, level);
            case KAME -> i == 0 ? shell(p, level) : ArmorArts.spin(p, level);
            case TENGU -> i == 0 ? fly(p, level, s, KLAnimations.TENGU, 140, 16, 0.95) : i == 1 ? ArmorArts.feathers(p, level) : ArmorArts.gale(p, level);
            case ONI -> i == 0 ? hammer(p, level) : i == 1 ? ArmorArts.warCry(p, level) : ArmorArts.fireFist(p, level);
            case KITSUNE -> i == 0 ? blink(p, level, s, KLAnimations.KITSUNE, 24) : i == 1 ? ArmorArts.nineFlames(p, level) : ArmorArts.illusions(p, level);
            case RYUJIN -> i == 0 ? fly(p, level, s, KLAnimations.RYUJIN, 300, 40, 1.1) : i == 1 ? breath(p, level) : i == 2 ? ArmorArts.storm(p, level) : ArmorArts.scales(p, level);
            case TSUKUYOMI -> i == 0 ? blink(p, level, s, KLAnimations.TSUKUYOMI, 48) : i == 1 ? stopTime(p, level) : i == 2 ? ArmorArts.moonBlades(p, level) : ArmorArts.rewind(p, level);
            case SHOGUN -> i == 0 ? specter(p, level) : i == 1 ? guard(p, level) : i == 2 ? ArmorArts.rush(p, level) : ArmorArts.spears(p, level);
        };
        if (done) {
            p.getPersistentData().putLong(key, now + s.cooldown[i]);
            PacketDistributor.sendToPlayer(p, new PowerPayloads.Cooldown(3 + i, s.cooldown[i], s.cooldown[i]));
        }
    }

    // ------------------------------------------------------------------ flight

    private static boolean fly(ServerPlayer p, ServerLevel level, ArmorSet s, AnimationManager.AnimationAccessor<?> anim, int ticks, double height, double jump) {
        play(p, anim);
        int wait = s == ArmorSet.RYUJIN ? 8 : 4;
        Theme t = s.theme;
        if (s == ArmorSet.RYUJIN) {
            sound(level, p.position(), KLSounds.DRAGON.get(), 2.0F, 1.0F);
            fx(level, SPIRAL, p.position(), UP, 2.2F, 0, t, 30);
        } else if (s == ArmorSet.TENGU) {
            fx(level, SPIRAL, p.position(), UP, 1.4F, 0, t, 20);
        }
        KLPowers.later(level, wait, () -> {
            if (!p.isAlive() || ArmorSet.worn(p) != s) {
                return;
            }
            Vec3 c = p.position();
            Samurai.State st = Samurai.state(p);
            st.flight = s.ordinal();
            st.flightTicks = ticks;
            st.flown = 0;
            st.ceiling = (float) (Math.max(c.y, KLUltimates.below(level, c).y) + height);
            AttributeInstance a = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
            if (a != null) {
                a.addOrUpdateTransientModifier(new AttributeModifier(FLIGHT, 1, AttributeModifier.Operation.ADD_VALUE));
            }
            Vec3 f = flat(p).scale(s == ArmorSet.TSUBAME ? 0.7 : 0.25);
            launch(p, f.x, jump, f.z);
            p.getAbilities().flying = true;
            p.getAbilities().setFlyingSpeed(s == ArmorSet.RYUJIN ? 0.085F : s == ArmorSet.TENGU ? 0.065F : 0.055F);
            p.onUpdateAbilities();
            p.getPersistentData().putBoolean(NOFALL, true);
            Samurai.send(p, st);
            fx(level, RING, c.add(0, 0.1, 0), UP, 3.0F + s.tier * 1.6F, 0, t, 14);
            fx(level, BLAST, c, UP, 0.8F + s.tier * 0.25F, 1, Theme.WIND, 0);
            sound(level, c, KLSounds.FLY.get(), 1.2F, 1.15F - s.tier * 0.1F);
            if (s.tier > 1) {
                for (LivingEntity e : KLEffects.enemiesAround(p, c, 4)) {
                    Vec3 out = e.position().subtract(c).normalize();
                    launch(e, out.x * s.tier * 0.5, 0.4, out.z * s.tier * 0.5);
                }
            }
        });
        return true;
    }

    /** ends a flight: the fall after it is always safe */
    static void land(ServerPlayer p) {
        Samurai.State st = Samurai.state(p);
        if (st.flight < 0) {
            return;
        }
        st.flight = -1;
        st.flightTicks = 0;
        AttributeInstance a = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (a != null) {
            a.removeModifier(FLIGHT);
        }
        p.getAbilities().setFlyingSpeed(0.05F);
        if (!p.isCreative() && !p.isSpectator()) {
            p.getAbilities().flying = false;
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 50, 0, false, false));
        }
        p.onUpdateAbilities();
        p.getPersistentData().putBoolean(NOFALL, true);
        Samurai.send(p, st);
    }

    // ------------------------------------------------------------------ teleports

    private static boolean blink(ServerPlayer p, ServerLevel level, ArmorSet s, AnimationManager.AnimationAccessor<?> anim, double reach) {
        if (spot(p, reach) == null) {
            sound(level, p.position(), SoundEvents.NOTE_BLOCK_BASS.value(), 0.5F, 0.7F);
            return false;
        }
        play(p, anim);
        Theme t = s.theme;
        if (s == ArmorSet.TSUKUYOMI) {
            fx(level, GATE, p.position().add(0, 0.1, 0), UP, 1.8F, 0, t, 16);
        }
        sound(level, p.position(), KLSounds.BLINK.get(), 1.0F, s == ArmorSet.KIRI ? 1.2F : s == ArmorSet.KITSUNE ? 1.05F : 0.85F);
        // the body is there at once: no vanishing time
        KLPowers.later(level, 2, () -> {
            Vec3 to = spot(p, reach);
            if (!p.isAlive() || to == null) {
                return;
            }
            Vec3 from = p.position();
            KLNetwork.fx(level, GHOST, from, to.subtract(from), p.getId(), s.ordinal(), t, 26);
            p.teleportTo(level, to.x, to.y, to.z, p.getYRot(), p.getXRot());
            launch(p, 0, 0.05, 0);
            p.fallDistance = 0;
            p.getPersistentData().putBoolean(NOFALL, true);
            p.getPersistentData().putLong("katanaslendarias_iframe", level.getGameTime() + 8);
            KLNetwork.fx(level, GHOST, to, Vec3.ZERO, -1, s.ordinal(), t, 10);
            fx(level, STREAK, from.add(0, 1, 0), to.add(0, 1, 0), 0.10F, 0, t, 8);
            if (s == ArmorSet.TSUKUYOMI) {
                fx(level, GATE, to.add(0, 0.1, 0), UP, 1.8F, 0, t, 16);
                p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false));
            }
            if (s == ArmorSet.KITSUNE) {
                // the illusion left behind draws the enemies and bursts into foxfire
                for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(from, from).inflate(16), m -> m.getTarget() == p)) {
                    m.setTarget(null);
                    m.getNavigation().moveTo(from.x, from.y, from.z, 1.2);
                }
                fx(level, AURA, from, UP, 0.9F, 0, t, 22);
                KLPowers.later(level, 22, () -> {
                    fx(level, BLAST, from, UP, 2.8F, 1, Theme.STORM, 0);
                    fx(level, RING, from.add(0, 0.2, 0), UP, 4.5F, 0, Theme.STORM, 14);
                    for (LivingEntity e : KLEffects.enemiesAround(p, from, 4.0)) {
                        KLEffects.hurt(p, e, power(p, s, 0.8F));
                        e.igniteForSeconds(5);
                    }
                });
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ Tartaruga / guarda do espectro

    private static boolean shell(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.KAME);
        // short and always at hand
        KLPowers.later(level, 2, () -> {
            protect(p, level, ArmorSet.KAME, 40);
            KLNetwork.fx(level, SHELL, p.position(), Vec3.ZERO, p.getId(), 1.75F, Theme.NATURE, 42);
            fx(level, RING, p.position().add(0, 0.1, 0), UP, 5.0F, 0, Theme.NATURE, 14);
            fx(level, SHAKE, p.position(), UP, 0.7F, 0, Theme.NATURE, 0);
            sound(level, p.position(), KLSounds.SHELL.get(), 1.4F, 1.0F);
            sound(level, p.position(), KLSounds.ROCKS.get(), 0.8F, 1.1F);
            for (LivingEntity e : KLEffects.enemiesAround(p, p.position(), 4.5)) {
                Vec3 out = e.position().subtract(p.position()).normalize();
                launch(e, out.x * 1.1, 0.4, out.z * 1.1);
            }
        });
        return true;
    }

    private static boolean guard(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.SHOGUN_GUARD);
        KLPowers.later(level, 7, () -> {
            protect(p, level, ArmorSet.SHOGUN, 160);
            KLNetwork.fx(level, SPECTER, p.position(), flat(p), p.getId(), 1, Theme.FROST, 160);
            sound(level, p.position(), KLSounds.SPECTER.get(), 1.6F, 0.9F);
            sound(level, p.position(), KLSounds.SHELL.get(), 1.0F, 0.75F);
        });
        return true;
    }

    static void protect(ServerPlayer p, ServerLevel level, ArmorSet s, int ticks) {
        p.getPersistentData().putLong(GUARD, level.getGameTime() + ticks);
        p.getPersistentData().putInt(GUARD_SET, s.ordinal());
    }

    /** the shell takes most of every blow and gives part of it back */
    /** every samurai piece stops a share of the blow, also where the armour points of the game have reached their limit */
    @SubscribeEvent
    public static void plates(LivingIncomingDamageEvent event) {
        if (event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float stopped = 0;
        for (net.minecraft.world.item.ItemStack s : event.getEntity().getArmorSlots()) {
            if (s.getItem() instanceof com.katanaslendarias.item.SamuraiArmorItem a) {
                stopped += com.katanaslendarias.item.SamuraiArmorItem.guard(a.set().tier);
            }
        }
        if (stopped > 0) {
            event.setAmount(event.getAmount() * (1 - stopped));
        }
    }

    @SubscribeEvent
    public static void shield(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.getPersistentData().getLong(GUARD) <= p.level().getGameTime()
            || event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return;
        }
        float dealt = event.getAmount();
        event.setAmount(dealt * 0.2F);
        sound(p.serverLevel(), p.position(), SoundEvents.SHIELD_BLOCK, 1.0F, 0.8F);
        if (event.getSource().getEntity() instanceof LivingEntity a && a != p && event.getSource().getDirectEntity() == a && !a.getPersistentData().getBoolean(SAFE)) {
            p.getPersistentData().putBoolean(SAFE, true);
            KLEffects.hurt(p, a, dealt * 0.5F);
            p.getPersistentData().remove(SAFE);
            Vec3 out = a.position().subtract(p.position()).normalize();
            launch(a, out.x * 0.9, 0.35, out.z * 0.9);
        }
    }

    // ------------------------------------------------------------------ Oni

    private static boolean hammer(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.ONI);
        sound(level, p.position(), KLSounds.ONI.get(), 1.6F, 1.0F);
        Vec3 f = flat(p);
        KLPowers.later(level, 4, () -> {
            launch(p, f.x * 0.75, 1.0, f.z * 0.75);
            p.getPersistentData().putBoolean(NOFALL, true);
            fx(level, AURA, p.position(), UP, 1.2F, 0, Theme.INFERNO, 14);
        });
        KLPowers.later(level, 12, () -> launch(p, f.x * 0.5, -2.2, f.z * 0.5));
        KLPowers.later(level, 16, () -> {
            Vec3 at = KLUltimates.below(level, p.position().add(f.scale(1.2)));
            fx(level, BLAST, at, UP, 6.0F, 1, Theme.INFERNO, 0);
            fx(level, RING, at.add(0, 0.2, 0), UP, 10.0F, 0, Theme.INFERNO, 16);
            fx(level, SHAKE, at, UP, 2.4F, 0, Theme.INFERNO, 0);
            KLTerrain.crater(level, at, 3.5, Theme.INFERNO);
            sound(level, at, KLSounds.ROCKS.get(), 1.4F, 0.8F);
            for (LivingEntity e : KLEffects.enemiesAround(p, at, 7.5)) {
                KLEffects.hurt(p, e, power(p, ArmorSet.ONI, 2.2F));
                e.igniteForSeconds(6);
                Vec3 out = e.position().subtract(at).normalize();
                launch(e, out.x, 0.9, out.z);
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ Ryujin

    private static boolean breath(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.RYUJIN_BREATH);
        sound(level, p.position(), KLSounds.CHARGE.get(), 1.0F, 0.9F);
        KLPowers.later(level, 8, () -> sound(level, p.position(), KLSounds.BREATH.get(), 2.0F, 1.0F));
        for (int i = 0; i < 15; i++) {
            final int k = i;
            KLPowers.later(level, 9 + i * 2, () -> {
                if (!p.isAlive()) {
                    return;
                }
                Vec3 from = p.getEyePosition().add(p.getLookAngle().scale(0.7)), look = p.getLookAngle();
                HitResult hit = level.clip(new ClipContext(from, from.add(look.scale(26)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
                Vec3 to = hit.getLocation();
                double len = to.distanceTo(from);
                fx(level, STREAK, from, to, 0.75F, 0, Theme.TIDE, 5);
                fx(level, SPARKS, to, UP, 14, 0.6F, Theme.TIDE, 12);
                if (k % 3 == 0) {
                    fx(level, LIGHTNING, from, to, 0, 0, Theme.STORM, 5);
                    fx(level, BLAST, to, UP, 2.4F, 1, Theme.TIDE, 0);
                    if (hit.getType() != HitResult.Type.MISS) {
                        KLTerrain.crater(level, to, 2.0, Theme.TIDE);
                    }
                }
                for (LivingEntity e : KLEffects.enemiesAround(p, from.add(to).scale(0.5), len * 0.5 + 3)) {
                    Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
                    double d = Mth.clamp(c.subtract(from).dot(look), 0, len);
                    if (c.distanceTo(from.add(look.scale(d))) < 1.8 + e.getBbWidth() * 0.5) {
                        e.invulnerableTime = 0;
                        KLEffects.hurt(p, e, power(p, ArmorSet.RYUJIN, 0.4F));
                        launch(e, look.x * 0.6, 0.12, look.z * 0.6);
                    }
                }
            });
        }
        return true;
    }

    // ------------------------------------------------------------------ Tsukuyomi

    private static boolean stopTime(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.TSUKUYOMI_TIME);
        sound(level, p.position(), KLSounds.TIME.get(), 1.8F, 1.0F);
        KLPowers.later(level, 12, () -> {
            Vec3 c = p.position();
            double r = 16;
            fx(level, GATE, c.add(0, 0.15, 0), UP, 9.0F, 0, Theme.LUNAR, 100);
            fx(level, RING, c.add(0, 0.2, 0), UP, 16.0F, 0, Theme.LUNAR, 18);
            fx(level, TINT, c, UP, 0.28F, 0, Theme.LUNAR, 100);
            for (int i = 0; i < 20; i++) {
                KLPowers.later(level, i * 5, () -> {
                    for (LivingEntity e : KLEffects.enemiesAround(p, c, r)) {
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 9, false, false));
                        e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 12, 3, false, false));
                        e.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 12, 4, false, false));
                        launch(e, 0, Math.max(-0.04, e.getDeltaMovement().y * 0.1), 0);
                    }
                });
            }
            for (int i = 0; i < 100; i++) {
                KLPowers.later(level, i, () -> {
                    for (Projectile q : level.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(r), q -> q.getOwner() != p)) {
                        Vec3 v = q.getDeltaMovement();
                        if (v.lengthSqr() > 0.004) {
                            q.setDeltaMovement(v.scale(0.12));
                            q.hurtMarked = true;
                        }
                    }
                });
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ Shogun

    private static boolean specter(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.SHOGUN);
        KLNetwork.fx(level, SPECTER, p.position(), flat(p), p.getId(), 0, Theme.FROST, 40);
        sound(level, p.position(), KLSounds.SPECTER.get(), 1.8F, 1.05F);
        KLPowers.later(level, 15, () -> sound(level, p.position(), KLSounds.SWING.get(), 2.5F, 0.45F));
        KLPowers.later(level, 18, () -> {
            Vec3 f = flat(p), c = p.position();
            Vec3 at = KLUltimates.below(level, c.add(f.scale(8)));
            fx(level, SLASH, c.add(f.scale(6)).add(0, 3.5, 0), f, 88, 8.5F, Theme.FROST, 10);
            fx(level, BLAST, at, UP, 6.5F, 1, Theme.FROST, 0);
            fx(level, SHAKE, at, UP, 3.0F, 0, Theme.FROST, 0);
            KLTerrain.trench(level, c.add(f.scale(3)), c.add(f.scale(15)), 2.0, Theme.TERRA);
            sound(level, at, KLSounds.BOOM_MID.get(), 1.6F, 1.0F);
            for (LivingEntity e : KLEffects.enemiesAround(p, c.add(f.scale(8)), 10)) {
                Vec3 d = e.position().subtract(c);
                double along = d.dot(f);
                if (along > -1 && along < 17 && d.subtract(f.scale(along)).multiply(1, 0, 1).length() < 4) {
                    KLEffects.hurt(p, e, power(p, ArmorSet.SHOGUN, 3.4F));
                    launch(e, f.x * 1.4, 0.7, f.z * 1.4);
                }
            }
        });
        return true;
    }

    // ------------------------------------------------------------------ every tick

    private static void keep(ServerPlayer p, Holder<MobEffect> e, int amp) {
        MobEffectInstance cur = p.getEffect(e);
        int min = e == MobEffects.NIGHT_VISION ? 220 : 25;
        if (cur == null || cur.getAmplifier() < amp || cur.getAmplifier() == amp && cur.getDuration() >= 0 && cur.getDuration() < min) {
            p.addEffect(new MobEffectInstance(e, e == MobEffects.NIGHT_VISION ? 320 : 65, amp, true, false, true));
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        Samurai.State st = Samurai.state(p);
        if (st.flight >= 0) {
            ArmorSet s = ArmorSet.worn(p);
            boolean down = ++st.flown > 12 && p.onGround() && !p.getAbilities().flying;
            if (--st.flightTicks <= 0 || s == null || s.ordinal() != st.flight || !p.isAlive() || down) {
                land(p);
            } else {
                ServerLevel level = p.serverLevel();
                if (p.getY() > st.ceiling + 8) {
                    land(p);
                } else if (p.tickCount % (s == ArmorSet.RYUJIN ? 16 : 11) == 0) {
                    sound(level, p.position(), KLSounds.FLAP.get(), 0.8F, s == ArmorSet.RYUJIN ? 0.7F : s == ArmorSet.TENGU ? 0.95F : 1.3F);
                }
                if (st.flightTicks % 20 == 0) {
                    Samurai.send(p, st);
                }
            }
        }
        if (p.tickCount % 20 != 0) {
            return;
        }
        ArmorSet s = ArmorSet.worn(p);
        if (s != st.worn) {
            st.worn = s;
            for (int i = 0; s != null && i < s.powers(); i++) {
                PacketDistributor.sendToPlayer(p, new PowerPayloads.Cooldown(3 + i, left(p, s, i), s.cooldown[i]));
            }
        }
        if (s == null) {
            return;
        }
        switch (s) {
            case KIRI -> keep(p, MobEffects.MOVEMENT_SPEED, 0);
            case KAME -> keep(p, MobEffects.DAMAGE_RESISTANCE, 0);
            case TENGU -> keep(p, MobEffects.JUMP, 1);
            case ONI -> {
                keep(p, MobEffects.FIRE_RESISTANCE, 0);
                keep(p, MobEffects.DAMAGE_BOOST, 0);
            }
            case KITSUNE -> {
                keep(p, MobEffects.MOVEMENT_SPEED, 1);
                keep(p, MobEffects.NIGHT_VISION, 0);
            }
            case RYUJIN -> {
                keep(p, MobEffects.WATER_BREATHING, 0);
                keep(p, MobEffects.DAMAGE_BOOST, 0);
            }
            case TSUKUYOMI -> {
                keep(p, MobEffects.NIGHT_VISION, 0);
                if (p.level().isNight()) {
                    keep(p, MobEffects.DAMAGE_BOOST, 1);
                    keep(p, MobEffects.REGENERATION, 0);
                }
            }
            case SHOGUN -> {
                keep(p, MobEffects.DAMAGE_BOOST, 1);
                keep(p, MobEffects.DAMAGE_RESISTANCE, 0);
            }
            default -> {
            }
        }
    }

    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            ArmorSet s = ArmorSet.worn(p);
            if (s == ArmorSet.TSUBAME || s == ArmorSet.TENGU || s == ArmorSet.RYUJIN || s == ArmorSet.TSUKUYOMI) {
                event.setCanceled(true);
            }
        }
    }

    /** a flight never outlives the session or the world it began in */
    @SubscribeEvent
    public static void leave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            land(p);
        }
    }

    @SubscribeEvent
    public static void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            land(p);
        }
    }

    /** cooldown bars of the set just put on or after joining */
    public static int left(ServerPlayer p, ArmorSet s, int i) {
        return (int) Math.max(0, p.getPersistentData().getLong(CD + "armor" + s.ordinal() + "_" + i) - p.level().getGameTime());
    }
}
