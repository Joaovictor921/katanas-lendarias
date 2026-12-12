package com.katanaslendarias.combat;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.entity.FallingBladeEntity;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.KLNetwork;
import com.katanaslendarias.net.PowerPayloads;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Dash (X) and two minor powers per katana (B, N), each on its own cooldown, shown in the Vanguard-style HUD.
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
public final class KLPowers {
    public static final int DASH = 0, POWER_A = 1, POWER_B = 2;
    public static final int[] COOLDOWN = {50, 160, 280};
    private static final String CD = "katanaslendarias_cd_";
    private static final String IFRAME = "katanaslendarias_iframe";
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final List<Object[]> LATER = new ArrayList<>();

    private KLPowers() {
    }

    // ------------------------------------------------------------------ plumbing

    static void later(ServerLevel level, int ticks, Runnable r) {
        LATER.add(new Object[]{level.getGameTime() + ticks, r});
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (LATER.isEmpty()) {
            return;
        }
        long now = event.getServer().overworld().getGameTime();
        List<Runnable> due = new ArrayList<>();
        for (Iterator<Object[]> it = LATER.iterator(); it.hasNext(); ) {
            Object[] o = it.next();
            if ((long) o[0] <= now) {
                due.add((Runnable) o[1]);
                it.remove();
            }
        }
        due.forEach(Runnable::run);
    }

    @SubscribeEvent
    public static void iframes(LivingIncomingDamageEvent event) {
        if (event.getEntity().getPersistentData().getLong(IFRAME) > event.getEntity().level().getGameTime()) {
            event.setCanceled(true);
        }
    }

    public static int left(ServerPlayer p, int slot) {
        return (int) Math.max(0, p.getPersistentData().getLong(CD + slot) - p.level().getGameTime());
    }

    private static void startCooldown(ServerPlayer p, int slot) {
        p.getPersistentData().putLong(CD + slot, p.level().getGameTime() + COOLDOWN[slot]);
        PacketDistributor.sendToPlayer(p, new PowerPayloads.Cooldown(slot, COOLDOWN[slot], COOLDOWN[slot]));
    }

    private static void play(ServerPlayer p, AnimationManager.AnimationAccessor<?> anim) {
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (patch != null && anim != null) {
            patch.playAnimationSynchronized((AnimationManager.AnimationAccessor) anim, 0.0F);
        }
    }

    private static void fx(ServerLevel l, int kind, Vec3 pos, Vec3 vec, float a, float b, Theme t, int life) {
        KLNetwork.fx(l, kind, pos, vec, a, b, t, life);
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float v, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, v, pitch);
    }

    private static Vec3 aim(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(reach));
        HitResult hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        Vec3 at = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        LivingEntity t = target(p, reach);
        return t != null ? t.position().add(0, t.getBbHeight() * 0.5, 0) : at;
    }

    /** the enemy closest to the crosshair */
    private static LivingEntity target(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        Vec3 look = p.getLookAngle();
        return KLEffects.enemiesAround(p, eye.add(look.scale(reach * 0.5)), reach * 0.6).stream()
            .filter(e -> e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye).normalize().dot(look) > 0.85)
            .min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(null);
    }

    // ------------------------------------------------------------------ entry

    public static void use(ServerPlayer p, int slot) {
        if (!(p.getMainHandItem().getItem() instanceof KatanaItem katana) || slot < 0 || slot > 2) {
            return;
        }
        if (p.getPersistentData().getLong("katanaslendarias_ult_until") > p.level().getGameTime()) {
            return;
        }
        if (left(p, slot) > 0) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.5F, 0.7F);
            return;
        }
        ServerLevel level = p.serverLevel();
        Theme t = katana.theme();
        switch (slot) {
            case DASH -> dash(p, level, t);
            case POWER_A -> {
                switch (t) {
                    case AURUM -> treasureBlades(p, level);
                    case CRIMSON -> bloodCrescent(p, level);
                    case STORM -> lightning(p, level);
                    case VOID -> rift(p, level);
                    case PURPLE -> blueOrb(p, level);
                    case ATOMIC -> atomShot(p, level);
                    case FROST -> iceLance(p, level);
                    case INFERNO -> fireball(p, level);
                    case SILENT -> gateShot(p, level);
                    case GRAVITY -> gravityWell(p, level);
                    case TERRA -> stoneSpikes(p, level);
                    case DOMINION -> blockVolley(p, level);
                    case WIND -> galeSlash(p, level);
                    case TIDE -> waterJet(p, level);
                    case TITAN -> boulder(p, level);
                    case SHADOW -> shadowStrike(p, level);
                    case NATURE -> rootSnare(p, level);
                    case DRAGON -> dragonBreath(p, level);
                    case CRYSTAL -> crystalLance(p, level);
                    case VENOM -> toxicPool(p, level);
                    case LUNAR -> moonBeam(p, level);
                }
            }
            default -> {
                switch (t) {
                    case AURUM -> solarCrown(p, level);
                    case CRIMSON -> bloodlust(p, level);
                    case STORM -> thunderStep(p, level);
                    case VOID -> voidPulse(p, level);
                    case PURPLE -> redBlast(p, level);
                    case ATOMIC -> overload(p, level);
                    case FROST -> frostNova(p, level);
                    case INFERNO -> flameWheel(p, level);
                    case SILENT -> silentStep(p, level);
                    case GRAVITY -> gravityCrush(p, level);
                    case TERRA -> quake(p, level);
                    case DOMINION -> stoneShield(p, level);
                    case WIND -> updraft(p, level);
                    case TIDE -> healingTide(p, level);
                    case TITAN -> titanStomp(p, level);
                    case SHADOW -> shadowCloak(p, level);
                    case NATURE -> bloom(p, level);
                    case DRAGON -> dragonWings(p, level);
                    case CRYSTAL -> prism(p, level);
                    case VENOM -> serpentBite(p, level);
                    case LUNAR -> lunarEclipse(p, level);
                }
            }
        }
        startCooldown(p, slot);
    }

    // ------------------------------------------------------------------ dash (Vanguard's flash-step)

    private static void dash(ServerPlayer p, ServerLevel level, Theme t) {
        Vec3 start = p.position().add(0, 1, 0);
        p.getPersistentData().putLong(IFRAME, level.getGameTime() + 10);
        play(p, KLAnimations.DASH);
        later(level, 8, () -> fx(level, STREAK, start, p.position().add(0, 1, 0), 0.08F, 0, t, 12));
        sound(level, start, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.7F);
    }

    // ------------------------------------------------------------------ Sol Dourado

    /** B: a small gate opens behind you and fires golden swords at what you aim at */
    private static void treasureBlades(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 f = KLEffects.forward(p);
        Vec3 gate = p.position().subtract(f.scale(1.5)).add(0, 3.2, 0);
        fx(level, GATE, gate, f, 2.6F, 0, Theme.AURUM, 26);
        for (int i = 0; i < 7; i++) {
            final int k = i;
            later(level, 4 + i * 2, () -> {
                Vec3 to = aim(p, 30);
                double a = k * Math.PI * 2 / 7;
                Vec3 side = new Vec3(-f.z, 0, f.x);
                Vec3 from = gate.add(side.scale(Math.cos(a) * 1.9)).add(0, Math.sin(a) * 1.9, 0);
                Vec3 vel = to.subtract(from).normalize().scale(2.4);
                level.addFreshEntity(FallingBladeEntity.create(level, p, Theme.AURUM, from, vel, 1.6F, KLEffects.baseDamage(p) * 0.6F, 1.6F));
                sound(level, from, SoundEvents.ARROW_SHOOT, 0.8F, 1.6F);
            });
        }
    }

    /** N: a ring of sunlight bursts out, hurling enemies away and shielding you */
    private static void solarCrown(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        later(level, 6, () -> {
            Vec3 c = p.position();
            fx(level, DOME, c, UP, 6.5F, 0, Theme.AURUM, 16);
            fx(level, RING, c.add(0, 0.1, 0), UP, 8.0F, 0, Theme.AURUM, 14);
            fx(level, PILLAR, c, UP, 10.0F, 0.8F, Theme.AURUM, 14);
            for (LivingEntity e : KLEffects.damageArea(p, c, 6.5, 1.0F)) {
                Vec3 push = e.position().subtract(c).normalize().scale(1.3);
                e.setDeltaMovement(push.x, 0.5, push.z);
                e.hurtMarked = true;
            }
            p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 200, 1));
            sound(level, c, SoundEvents.BEACON_ACTIVATE, 1.5F, 1.6F);
        });
    }

    // ------------------------------------------------------------------ Lua Rubra

    /** B: a crescent of blood flies forward, cutting everything in its path */
    private static void bloodCrescent(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT2);
        Vec3 f = KLEffects.forward(p);
        Vec3 o = p.position().add(0, 1.1, 0);
        for (int i = 0; i < 5; i++) {
            final int k = i;
            later(level, 4 + i * 2, () -> {
                Vec3 c = o.add(f.scale(2 + k * 2.6));
                fx(level, SLASH, c, f, 8, 2.4F + k * 0.15F, Theme.CRIMSON, 8);
                for (LivingEntity e : KLEffects.enemiesAround(p, c, 2.6)) {
                    if (e.getPersistentData().getLong("katanaslendarias_bc") != level.getGameTime() / 40) {
                        e.getPersistentData().putLong("katanaslendarias_bc", level.getGameTime() / 40);
                        KLEffects.hurt(p, e, KLEffects.baseDamage(p) * 1.1F);
                        fx(level, HIT, e.position().add(0, e.getBbHeight() * 0.55, 0), f, 1.0F, 0, Theme.CRIMSON, 7);
                    }
                }
            });
        }
        sound(level, o, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.6F);
    }

    /** N: drink the moon: strength, regeneration and a heal */
    private static void bloodlust(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        fx(level, AURA, p.position(), UP, 1.2F, 0, Theme.CRIMSON, 60);
        fx(level, RING, p.position().add(0, 0.05, 0), UP, 4.0F, 0, Theme.CRIMSON, 12);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 160, 0));
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
        p.heal(4.0F);
        sound(level, p.position(), SoundEvents.WITHER_AMBIENT, 0.8F, 1.6F);
    }

    // ------------------------------------------------------------------ Tempestade

    /** B: call a bolt down on whatever you aim at */
    private static void lightning(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 at = aim(p, 32);
        later(level, 5, () -> {
            fx(level, LIGHTNING, at.add(0, 24, 0), at, 0, 0, Theme.STORM, 9);
            fx(level, RING, at, UP, 3.5F, 0, Theme.STORM, 10);
            fx(level, SPARKS, at, UP, 24, 0.7F, Theme.STORM, 14);
            KLTerrain.crater(level, at, 2.5, Theme.STORM);
            for (LivingEntity e : KLEffects.damageArea(p, at, 3.2, 1.6F)) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
            }
            sound(level, at, SoundEvents.LIGHTNING_BOLT_IMPACT, 2.0F, 1.0F);
        });
    }

    /** N: blink behind the targeted enemy in a flash of lightning and cut */
    private static void thunderStep(ServerPlayer p, ServerLevel level) {
        LivingEntity t = target(p, 18);
        Vec3 from = p.position().add(0, 1, 0);
        if (t != null) {
            Vec3 dir = t.position().subtract(p.position());
            dir = new Vec3(dir.x, 0, dir.z).normalize();
            Vec3 dest = t.position().add(dir.scale(1.5));
            float yaw = (float) (Mth.atan2(dir.x, -dir.z) * Mth.RAD_TO_DEG);
            p.teleportTo(level, dest.x, dest.y, dest.z, yaw, p.getXRot());
            KLEffects.hurt(p, t, KLEffects.baseDamage(p) * 1.3F);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 5));
            fx(level, HIT, t.position().add(0, t.getBbHeight() * 0.55, 0), dir, 1.2F, 0, Theme.STORM, 8);
        }
        fx(level, LIGHTNING, from, p.position().add(0, 1, 0), 0, 0, Theme.STORM, 8);
        play(p, KLAnimations.CUT2);
        sound(level, from, SoundEvents.TRIDENT_THUNDER.value(), 1.0F, 1.8F);
    }

    // ------------------------------------------------------------------ Eclipse do Vazio

    /** B: tear open a small black hole where you aim; it drags enemies in for a few seconds */
    private static void rift(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 c = aim(p, 18).add(0, 0.5, 0);
        fx(level, BLACK_HOLE, c, UP, 1.3F, 0, Theme.VOID, 60);
        sound(level, c, SoundEvents.PORTAL_TRIGGER, 0.8F, 1.6F);
        for (int i = 0; i < 6; i++) {
            later(level, 6 + i * 9, () -> {
                for (LivingEntity e : KLEffects.enemiesAround(p, c, 8)) {
                    Vec3 pull = c.subtract(e.position()).normalize().scale(0.6);
                    e.setDeltaMovement(pull.x, 0.15, pull.z);
                    e.hurtMarked = true;
                }
                KLTerrain.crater(level, c, 2.5, Theme.VOID);
                KLEffects.damageArea(p, c, 2.5, 0.35F);
            });
        }
    }

    // ------------------------------------------------------------------ Purpura (Hollow Purple)

    /** B: Blue - an orb of attraction at your aim drags everything into it */
    private static void blueOrb(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 c = aim(p, 16).add(0, 0.8, 0);
        fx(level, SUN, c, Vec3.ZERO, 0.9F, 0, Theme.STORM, 60);
        fx(level, RING, c, p.getEyePosition().subtract(c), 4.0F, 0, Theme.STORM, 14);
        sound(level, c, SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.8F);
        for (int i = 0; i < 6; i++) {
            later(level, 4 + i * 9, () -> {
                for (LivingEntity e : KLEffects.enemiesAround(p, c, 9)) {
                    Vec3 pull = c.subtract(e.position()).normalize().scale(0.75);
                    e.setDeltaMovement(pull.x, 0.2, pull.z);
                    e.hurtMarked = true;
                }
                KLTerrain.crater(level, c, 2.0, Theme.PURPLE);
                KLEffects.damageArea(p, c, 2.2, 0.3F);
            });
        }
    }

    /** N: Red - a burst of repulsion fired straight ahead */
    private static void redBlast(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        Vec3 from = p.getEyePosition();
        Vec3 to = aim(p, 24);
        later(level, 5, () -> {
            fx(level, SUN, from, to, 0.9F, 0.4F, Theme.CRIMSON, 12);
            fx(level, STREAK, from, to, 0.25F, 0, Theme.CRIMSON, 10);
        });
        later(level, 10, () -> {
            fx(level, DOME, to, UP, 4.0F, 0, Theme.CRIMSON, 14);
            fx(level, RING, to, UP, 6.0F, 0, Theme.CRIMSON, 12);
            KLTerrain.crater(level, to, 4.0, Theme.PURPLE);
            for (LivingEntity e : KLEffects.damageArea(p, to, 4.5, 1.4F)) {
                Vec3 push = e.position().subtract(to).normalize().scale(1.8);
                e.setDeltaMovement(push.x, 0.6, push.z);
                e.hurtMarked = true;
            }
            sound(level, to, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 1.3F);
        });
    }

    // ------------------------------------------------------------------ Atomica

    /** B: a miniature atomic flash where you aim */
    private static void atomShot(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 at = aim(p, 28);
        fx(level, STREAK, p.getEyePosition(), at, 0.12F, 0, Theme.ATOMIC, 8);
        later(level, 6, () -> {
            fx(level, DOME, at, UP, 5.0F, 0, Theme.ATOMIC, 16);
            fx(level, PILLAR, at, UP, 12.0F, 1.0F, Theme.ATOMIC, 14);
            fx(level, SPARKS, at, UP, 30, 0.8F, Theme.ATOMIC, 16);
            KLTerrain.crater(level, at, 4.0, Theme.ATOMIC);
            KLEffects.damageArea(p, at, 4.5, 1.5F);
            sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 1.1F);
        });
    }

    /** N: overload - radiation pulses out from you three times */
    private static void overload(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        fx(level, AURA, p.position(), UP, 1.3F, 0, Theme.ATOMIC, 40);
        for (int i = 0; i < 3; i++) {
            final int k = i;
            later(level, 4 + i * 10, () -> {
                fx(level, RING, p.position().add(0, 0.1, 0), UP, 5.0F + k * 2, 0, Theme.ATOMIC, 12);
                for (LivingEntity e : KLEffects.damageArea(p, p.position(), 5 + k * 2, 0.6F)) {
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1));
                }
                sound(level, p.position(), SoundEvents.BEACON_AMBIENT, 1.5F, 1.8F);
            });
        }
    }

    // ------------------------------------------------------------------ Glacial

    /** B: an ice lance that freezes where it lands */
    private static void iceLance(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 at = aim(p, 24);
        fx(level, STREAK, p.getEyePosition(), at, 0.18F, 0, Theme.FROST, 8);
        later(level, 4, () -> {
            fx(level, PILLAR, at.add(0, -1, 0), UP, 5.0F, 0.8F, Theme.FROST, 30);
            fx(level, SPARKS, at, UP, 24, 0.5F, Theme.FROST, 14);
            KLTerrain.crater(level, at, 3.0, Theme.FROST);
            for (LivingEntity e : KLEffects.damageArea(p, at, 3.0, 1.2F)) {
                e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                e.setTicksFrozen(Math.max(e.getTicksFrozen(), 160));
            }
            sound(level, at, SoundEvents.GLASS_BREAK, 1.5F, 0.7F);
        });
    }

    /** N: a frost nova freezes everything around you */
    private static void frostNova(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        Vec3 c = p.position();
        fx(level, DOME, c, UP, 6.0F, 0, Theme.FROST, 16);
        fx(level, RING, c.add(0, 0.1, 0), UP, 7.0F, 0, Theme.FROST, 14);
        for (LivingEntity e : KLEffects.damageArea(p, c, 6.5, 0.8F)) {
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 5));
            e.setTicksFrozen(Math.max(e.getTicksFrozen(), 240));
        }
        sound(level, c, SoundEvents.POWDER_SNOW_BREAK, 2.0F, 0.6F);
        sound(level, c, SoundEvents.GLASS_BREAK, 1.5F, 0.5F);
    }

    // ------------------------------------------------------------------ Infernal

    /** B: a fireball that explodes and sets everything on fire */
    private static void fireball(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 from = p.getEyePosition();
        Vec3 at = aim(p, 26);
        fx(level, SUN, from, at, 0.5F, 0.6F, Theme.INFERNO, 8);
        later(level, 8, () -> {
            fx(level, DOME, at, UP, 4.0F, 0, Theme.INFERNO, 16);
            fx(level, SPARKS, at, UP, 40, 0.7F, Theme.INFERNO, 18);
            KLTerrain.crater(level, at, 3.5, Theme.INFERNO);
            for (LivingEntity e : KLEffects.damageArea(p, at, 4.0, 1.4F)) {
                e.igniteForSeconds(6);
            }
            sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.3F, 1.2F);
            sound(level, at, SoundEvents.BLAZE_SHOOT, 1.5F, 0.6F);
        });
    }

    /** N: three rings of fire roll out from you */
    private static void flameWheel(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CLEAVE);
        for (int i = 0; i < 3; i++) {
            final int k = i;
            later(level, 3 + i * 7, () -> {
                Vec3 c = p.position();
                fx(level, RING, c.add(0, 0.2, 0), UP, 4.0F + k * 2.5F, 0, Theme.INFERNO, 12);
                fx(level, AURA, c, UP, 1.2F + k * 0.4F, 0, Theme.INFERNO, 14);
                for (LivingEntity e : KLEffects.damageArea(p, c, 4.0 + k * 2.5, 0.6F)) {
                    e.igniteForSeconds(5);
                }
                sound(level, c, SoundEvents.FIRECHARGE_USE, 1.5F, 0.7F + k * 0.15F);
            });
        }
    }

    // ------------------------------------------------------------------ Portao Silencioso

    /** B: a gate opens behind you and fires five blades at your target */
    private static void gateShot(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 f = KLEffects.forward(p);
        Vec3 g = p.position().add(0, 3.2, 0).subtract(f.scale(1.5));
        fx(level, GATE, g, f, 2.5F, 0, Theme.SILENT, 40);
        sound(level, g, SoundEvents.AMETHYST_BLOCK_RESONATE, 2.0F, 0.8F);
        for (int i = 0; i < 5; i++) {
            final int k = i;
            later(level, 6 + i * 4, () -> {
                Vec3 at = aim(p, 30);
                Vec3 from = g.add((k - 2) * 0.6, (k % 2) * 0.5, 0);
                fx(level, STREAK, from, at, 0.12F, 0, Theme.SILENT, 6);
                fx(level, HIT, at, at.subtract(from), 0.8F, 0, Theme.SILENT, 6);
                KLTerrain.crater(level, at, 1.5, Theme.SILENT);
                KLEffects.damageArea(p, at, 1.8, 0.5F);
                sound(level, at, SoundEvents.TRIDENT_HIT, 1.0F, 1.3F);
            });
        }
    }

    /** N: vanish and reappear behind your target with a silent cut */
    private static void silentStep(ServerPlayer p, ServerLevel level) {
        LivingEntity t = target(p, 20);
        Vec3 from = p.position().add(0, 1, 0);
        fx(level, GATE, from, KLEffects.forward(p), 1.2F, 0, Theme.SILENT, 14);
        if (t != null) {
            Vec3 dir = t.position().subtract(p.position());
            dir = new Vec3(dir.x, 0, dir.z).normalize();
            Vec3 dest = t.position().add(dir.scale(1.5));
            float yaw = (float) (Mth.atan2(dir.x, -dir.z) * Mth.RAD_TO_DEG) + 180.0F;
            p.teleportTo(level, dest.x, dest.y, dest.z, yaw, p.getXRot());
            KLEffects.hurt(p, t, KLEffects.baseDamage(p) * 1.5F);
            fx(level, CUT_X, t.position().add(0, t.getBbHeight() * 0.55, 0), dir, 1.4F, 0, Theme.SILENT, 10);
        }
        fx(level, GATE, p.position().add(0, 1, 0), KLEffects.forward(p), 1.2F, 0, Theme.SILENT, 14);
        play(p, KLAnimations.CUT2);
        sound(level, from, SoundEvents.ENDERMAN_TELEPORT, 0.8F, 1.6F);
    }

    // ------------------------------------------------------------------ Singularidade

    /** B: a gravity well at your aim drags enemies together */
    private static void gravityWell(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 c = aim(p, 18).add(0, 0.6, 0);
        fx(level, UPHEAVAL, c, Vec3.ZERO, 4.5F, 5.0F, Theme.GRAVITY, 70);
        fx(level, RING, c, UP, 6.0F, 0, Theme.GRAVITY, 16);
        sound(level, c, SoundEvents.PORTAL_TRIGGER, 0.8F, 1.6F);
        for (int i = 0; i < 7; i++) {
            later(level, 3 + i * 9, () -> {
                for (LivingEntity e : KLEffects.enemiesAround(p, c, 10)) {
                    Vec3 pull = c.subtract(e.position()).normalize().scale(0.7);
                    e.setDeltaMovement(pull.x, 0.15, pull.z);
                    e.hurtMarked = true;
                }
                KLEffects.damageArea(p, c, 2.0, 0.3F);
            });
        }
    }

    /** N: lifts every enemy around you, then slams them into the ground */
    private static void gravityCrush(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        List<LivingEntity> hit = KLEffects.enemiesAround(p, p.position(), 8);
        fx(level, RING, p.position().add(0, 0.1, 0), UP, 8.0F, 0, Theme.GRAVITY, 14);
        for (LivingEntity e : hit) {
            e.setDeltaMovement(0, 1.1, 0);
            e.hurtMarked = true;
        }
        sound(level, p.position(), SoundEvents.SHULKER_SHOOT, 1.5F, 0.5F);
        later(level, 16, () -> {
            for (LivingEntity e : hit) {
                e.setDeltaMovement(0, -2.5, 0);
                e.hurtMarked = true;
                fx(level, DOME, e.position(), UP, 2.5F, 0, Theme.GRAVITY, 12);
                KLTerrain.crater(level, e.position(), 2.0, Theme.GRAVITY);
                KLEffects.hurt(p, e, KLEffects.baseDamage(p) * 1.4F);
            }
            sound(level, p.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5F, 0.7F);
        });
    }

    // ------------------------------------------------------------------ Terremoto

    /** B: a line of stone spikes erupts toward your aim */
    private static void stoneSpikes(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CLEAVE);
        Vec3 f = KLEffects.forward(p);
        for (int i = 1; i <= 7; i++) {
            final int k = i;
            later(level, 3 + i * 2, () -> {
                Vec3 at = p.position().add(f.scale(k * 2.0));
                fx(level, PILLAR, at.add(0, -1, 0), UP, 3.5F, 0.7F, Theme.TERRA, 16);
                fx(level, SPARKS, at, UP, 14, 0.5F, Theme.TERRA, 12);
                KLTerrain.crater(level, at, 1.8, Theme.TERRA);
                for (LivingEntity e : KLEffects.damageArea(p, at, 1.8, 0.7F)) {
                    e.setDeltaMovement(e.getDeltaMovement().x, 0.8, e.getDeltaMovement().z);
                    e.hurtMarked = true;
                }
                sound(level, at, SoundEvents.DRIPSTONE_BLOCK_BREAK, 1.5F, 0.6F);
            });
        }
    }

    /** N: an earthquake around you */
    private static void quake(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        for (int i = 0; i < 3; i++) {
            final int k = i;
            later(level, 2 + i * 8, () -> {
                Vec3 c = p.position();
                fx(level, RING, c.add(0, 0.1, 0), UP, 5.0F + k * 2.5F, 0, Theme.TERRA, 14);
                fx(level, SHAKE, c, UP, 1.0F, 0, Theme.TERRA, 0);
                KLTerrain.crater(level, c.add(KLEffects.forward(p).scale(4 + k * 2)), 2.5, Theme.TERRA);
                for (LivingEntity e : KLEffects.damageArea(p, c, 5.0 + k * 2.5, 0.6F)) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                    e.setDeltaMovement(e.getDeltaMovement().x, 0.5, e.getDeltaMovement().z);
                    e.hurtMarked = true;
                }
                sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 1.0F, 0.5F);
            });
        }
    }

    // ------------------------------------------------------------------ Dominio

    /** B: four blocks of light fly from above you into your target */
    private static void blockVolley(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            later(level, 4 + i * 4, () -> {
                Vec3 from = p.position().add(Math.cos(k * 1.6) * 1.5, 3.5, Math.sin(k * 1.6) * 1.5);
                Vec3 at = aim(p, 28);
                fx(level, SUN, from, at, 0.35F, 0.9F, Theme.DOMINION, 7);
                later(level, 6, () -> {
                    fx(level, DOME, at, UP, 2.2F, 0, Theme.DOMINION, 10);
                    KLTerrain.crater(level, at, 2.0, Theme.DOMINION);
                    KLEffects.damageArea(p, at, 2.4, 0.7F);
                    sound(level, at, SoundEvents.STONE_BREAK, 1.5F, 0.6F);
                });
            });
        }
        sound(level, p.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 1.0F, 1.2F);
    }

    /** N: blocks orbit you as a shield */
    private static void stoneShield(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT2);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 160, 2));
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 300, 2));
        fx(level, SPIRAL, p.position(), UP, 2.0F, 0, Theme.DOMINION, 60);
        fx(level, RING, p.position().add(0, 0.1, 0), UP, 5.0F, 0, Theme.DOMINION, 14);
        for (LivingEntity e : KLEffects.enemiesAround(p, p.position(), 5)) {
            Vec3 push = e.position().subtract(p.position()).normalize().scale(1.4);
            e.setDeltaMovement(push.x, 0.4, push.z);
            e.hurtMarked = true;
        }
        sound(level, p.position(), SoundEvents.ANVIL_PLACE, 1.0F, 0.6F);
    }

    // ------------------------------------------------------------------ Vento

    /** B: a cutting gale that throws enemies far away */
    private static void galeSlash(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.DASH_CUT);
        Vec3 f = KLEffects.forward(p);
        Vec3 from = p.position().add(0, 1, 0);
        Vec3 to = from.add(f.scale(14));
        fx(level, STREAK, from, to, 1.2F, 0, Theme.WIND, 10);
        KLTerrain.trench(level, p.position().add(f.scale(2)), p.position().add(f.scale(13)), 1.5, Theme.WIND);
        fx(level, SLASH, from.add(f.scale(3)), f, 3.0F, 0, Theme.WIND, 10);
        for (LivingEntity e : KLEffects.enemiesAround(p, from.add(f.scale(7)), 7.5)) {
            KLEffects.hurt(p, e, KLEffects.baseDamage(p) * 1.0F);
            e.setDeltaMovement(f.x * 2.0, 0.6, f.z * 2.0);
            e.hurtMarked = true;
        }
        sound(level, from, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.5F, 1.0F);
    }

    /** N: an updraft lifts you and every enemy around; you float down slowly */
    private static void updraft(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.AIR);
        fx(level, SPIRAL, p.position(), UP, 3.0F, 0, Theme.WIND, 30);
        p.setDeltaMovement(p.getDeltaMovement().x, 1.2, p.getDeltaMovement().z);
        p.hurtMarked = true;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0));
        for (LivingEntity e : KLEffects.damageArea(p, p.position(), 6, 0.6F)) {
            e.setDeltaMovement(0, 1.3, 0);
            e.hurtMarked = true;
        }
        sound(level, p.position(), SoundEvents.BREEZE_JUMP, 1.5F, 0.8F);
    }

    // ------------------------------------------------------------------ Mare

    /** B: a pressurised water jet along your aim */
    private static void waterJet(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 from = p.getEyePosition();
        Vec3 to = aim(p, 22);
        fx(level, STREAK, from, to, 0.5F, 0, Theme.TIDE, 14);
        fx(level, SPARKS, to, UP, 30, 0.7F, Theme.TIDE, 14);
        KLTerrain.crater(level, to, 2.0, Theme.TIDE);
        Vec3 d = to.subtract(from).normalize();
        for (LivingEntity e : KLEffects.enemiesAround(p, from.add(to).scale(0.5), from.distanceTo(to) * 0.5 + 2)) {
            Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
            double t = Mth.clamp(c.subtract(from).dot(d), 0, from.distanceTo(to));
            if (c.distanceTo(from.add(d.scale(t))) < 2.0) {
                KLEffects.hurt(p, e, KLEffects.baseDamage(p) * 1.2F);
                e.setDeltaMovement(d.x * 1.4, 0.3, d.z * 1.4);
                e.hurtMarked = true;
                e.clearFire();
            }
        }
        sound(level, from, SoundEvents.GENERIC_SPLASH, 1.5F, 1.4F);
    }

    /** N: a healing tide that pushes enemies back */
    private static void healingTide(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        fx(level, RING, p.position().add(0, 0.1, 0), UP, 7.0F, 0, Theme.TIDE, 16);
        fx(level, DOME, p.position(), UP, 4.0F, 0, Theme.TIDE, 14);
        p.heal(6.0F);
        p.clearFire();
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        for (LivingEntity e : KLEffects.enemiesAround(p, p.position(), 7)) {
            Vec3 push = e.position().subtract(p.position()).normalize().scale(1.5);
            e.setDeltaMovement(push.x, 0.4, push.z);
            e.hurtMarked = true;
        }
        sound(level, p.position(), SoundEvents.CONDUIT_ACTIVATE, 1.5F, 1.2F);
    }

    // ------------------------------------------------------------------ Tita

    /** B: tear out a boulder and hurl it at your aim */
    private static void boulder(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CLEAVE);
        Vec3 from = p.position().add(0, 3, 0);
        Vec3 to = aim(p, 26);
        later(level, 8, () -> {
            fx(level, SUN, from, to, 0.9F, 0.8F, Theme.TITAN, 10);
            later(level, 9, () -> {
                fx(level, DOME, to, UP, 4.5F, 0, Theme.TITAN, 16);
                fx(level, SHAKE, to, UP, 1.2F, 0, Theme.TITAN, 0);
                KLTerrain.crater(level, to, 4.0, Theme.TITAN);
                for (LivingEntity e : KLEffects.damageArea(p, to, 4.5, 1.6F)) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
                }
                sound(level, to, SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.6F);
            });
        });
        sound(level, p.position(), SoundEvents.STONE_BREAK, 2.0F, 0.5F);
    }

    /** N: a titanic stomp that launches everything around */
    private static void titanStomp(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        fx(level, RING, p.position().add(0, 0.1, 0), UP, 8.0F, 0, Theme.TITAN, 16);
        fx(level, SHAKE, p.position(), UP, 2.0F, 0, Theme.TITAN, 0);
        KLTerrain.crater(level, p.position().add(KLEffects.forward(p).scale(3)), 3.0, Theme.TITAN);
        for (LivingEntity e : KLEffects.damageArea(p, p.position(), 7, 1.0F)) {
            e.setDeltaMovement(e.getDeltaMovement().x, 1.0, e.getDeltaMovement().z);
            e.hurtMarked = true;
        }
        sound(level, p.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, 2.0F, 0.5F);
    }

    // ------------------------------------------------------------------ Sombra

    /** B: dash through up to three enemies ahead, cutting each from behind */
    private static void shadowStrike(ServerPlayer p, ServerLevel level) {
        Vec3 f = KLEffects.forward(p);
        List<LivingEntity> line = KLEffects.enemiesAround(p, p.position().add(f.scale(6)), 7).stream()
            .filter(e -> e.position().subtract(p.position()).normalize().dot(f) > 0.5)
            .sorted(Comparator.comparingDouble(e -> e.distanceToSqr(p))).limit(3).toList();
        play(p, KLAnimations.DASH_CUT);
        fx(level, STREAK, p.position().add(0, 1, 0), p.position().add(f.scale(10)).add(0, 1, 0), 0.5F, 0, Theme.SHADOW, 10);
        for (int i = 0; i < line.size(); i++) {
            final LivingEntity t = line.get(i);
            later(level, 2 + i * 4, () -> {
                if (!t.isAlive()) {
                    return;
                }
                Vec3 dir = t.position().subtract(p.position());
                dir = new Vec3(dir.x, 0, dir.z).normalize();
                Vec3 dest = t.position().add(dir.scale(1.4));
                float yaw = (float) (Mth.atan2(dir.x, -dir.z) * Mth.RAD_TO_DEG) + 180.0F;
                p.teleportTo(level, dest.x, dest.y, dest.z, yaw, p.getXRot());
                KLEffects.hurt(p, t, KLEffects.baseDamage(p) * 1.2F);
                t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                fx(level, CUT_X, t.position().add(0, t.getBbHeight() * 0.55, 0), dir, 1.4F, 0, Theme.SHADOW, 10);
                sound(level, dest, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.6F);
            });
        }
        if (line.isEmpty()) {
            Vec3 dest = p.position().add(f.scale(6));
            p.teleportTo(level, dest.x, dest.y, dest.z, p.getYRot(), p.getXRot());
        }
        sound(level, p.position(), SoundEvents.ENDERMAN_TELEPORT, 0.8F, 0.6F);
    }

    /** N: vanish into the shadows; enemies around go blind */
    private static void shadowCloak(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT2);
        Veil.hide(p, 100);
        p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 100, 0, false, false));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 2, false, false));
        fx(level, DOME, p.position(), UP, 5.0F, 0, Theme.SHADOW, 14);
        for (LivingEntity e : KLEffects.enemiesAround(p, p.position(), 8)) {
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
            e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0));
            if (e instanceof net.minecraft.world.entity.Mob mob) {
                mob.setTarget(null);
            }
        }
        sound(level, p.position(), SoundEvents.WARDEN_NEARBY_CLOSE, 1.5F, 1.2F);
    }

    // ------------------------------------------------------------------ Floresta

    /** B: a line of roots bursts toward your aim and holds every enemy it touches */
    private static void rootSnare(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CLEAVE);
        Vec3 to = aim(p, 16);
        Vec3 from = p.position();
        Vec3 d = new Vec3(to.x - from.x, 0, to.z - from.z);
        double len = Math.max(2, d.length());
        Vec3 dir = d.normalize();
        for (int i = 1; i <= (int) (len / 1.6); i++) {
            final int k = i;
            later(level, i, () -> {
                Vec3 at = from.add(dir.scale(k * 1.6));
                fx(level, PILLAR, at.add(0, -1, 0), UP, 3.0F, 0.6F, Theme.NATURE, 30);
                KLTerrain.crater(level, at, 1.3, Theme.NATURE);
                for (LivingEntity e : KLEffects.damageArea(p, at, 1.8, 0.9F)) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 7));
                }
                sound(level, at, SoundEvents.ROOTED_DIRT_BREAK, 1.2F, 0.7F);
            });
        }
    }

    /** N: you bloom: heal, regenerate and push enemies away; flowers grow around you */
    private static void bloom(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        p.heal(6.0F);
        p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
        fx(level, RING, p.position().add(0, 0.1, 0), UP, 6.0F, 0, Theme.NATURE, 18);
        fx(level, AURA, p.position(), UP, 1.2F, 0, Theme.NATURE, 40);
        for (LivingEntity e : KLEffects.enemiesAround(p, p.position(), 6)) {
            Vec3 push = e.position().subtract(p.position()).normalize().scale(1.3);
            e.setDeltaMovement(push.x, 0.4, push.z);
            e.hurtMarked = true;
        }
        if (KLTerrain.enabled(level)) {
            net.minecraft.world.level.block.state.BlockState[] flowers = {
                net.minecraft.world.level.block.Blocks.POPPY.defaultBlockState(), net.minecraft.world.level.block.Blocks.DANDELION.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.CORNFLOWER.defaultBlockState(), net.minecraft.world.level.block.Blocks.AZURE_BLUET.defaultBlockState()};
            for (int i = 0; i < 24; i++) {
                net.minecraft.core.BlockPos at = p.blockPosition().offset(level.random.nextInt(11) - 5, 2, level.random.nextInt(11) - 5);
                for (int y = 0; y < 5 && level.getBlockState(at).isAir(); y++) {
                    at = at.below();
                }
                net.minecraft.core.BlockPos up = at.above();
                if (level.getBlockState(up).isAir() && level.getBlockState(at).is(net.minecraft.tags.BlockTags.DIRT)) {
                    level.setBlock(up, flowers[level.random.nextInt(flowers.length)], 3);
                }
            }
        }
        sound(level, p.position(), SoundEvents.AZALEA_LEAVES_PLACE, 1.5F, 1.0F);
    }

    // ------------------------------------------------------------------ Dragao

    /** B: a cone of dragon fire that scorches the ground */
    private static void dragonBreath(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 eye = p.getEyePosition();
        Vec3 f = p.getLookAngle();
        for (int i = 0; i < 5; i++) {
            final int k = i;
            later(level, i * 2, () -> {
                double spread = (k - 2) * 0.18;
                Vec3 dir = new Vec3(f.x * Math.cos(spread) - f.z * Math.sin(spread), f.y, f.x * Math.sin(spread) + f.z * Math.cos(spread));
                Vec3 end = eye.add(dir.scale(11));
                fx(level, SUN, eye, end, 0.6F, 0.7F, Theme.DRAGON, 8);
                fx(level, STREAK, eye, end, 0.7F, 0, Theme.DRAGON, 8);
                KLTerrain.crater(level, aim(p, 11), 1.6, Theme.DRAGON);
            });
        }
        for (LivingEntity e : KLEffects.enemiesAround(p, eye.add(f.scale(6)), 6)) {
            if (e.position().subtract(p.position()).normalize().dot(f) > 0.4) {
                KLEffects.hurt(p, e, KLEffects.baseDamage(p) * 1.5F);
                e.igniteForSeconds(8);
            }
        }
        sound(level, eye, SoundEvents.ENDER_DRAGON_SHOOT, 1.5F, 0.8F);
        sound(level, eye, SoundEvents.BLAZE_SHOOT, 1.5F, 0.5F);
    }

    /** N: dragon wings carry you up and forward; you crash down in a burst of fire */
    private static void dragonWings(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.AIR);
        Vec3 f = KLEffects.forward(p);
        p.setDeltaMovement(f.x * 1.6, 1.1, f.z * 1.6);
        p.hurtMarked = true;
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 30, 0, false, false));
        p.getPersistentData().putBoolean("katanaslendarias_nofall", true);
        fx(level, SPIRAL, p.position(), UP, 2.5F, 0, Theme.DRAGON, 20);
        sound(level, p.position(), SoundEvents.ENDER_DRAGON_FLAP, 2.0F, 0.8F);
        later(level, 26, () -> {
            Vec3 at = p.position();
            fx(level, DOME, at, UP, 5.0F, 0, Theme.DRAGON, 16);
            fx(level, SHAKE, at, UP, 1.5F, 0, Theme.DRAGON, 0);
            KLTerrain.crater(level, at.add(f.scale(2)), 3.0, Theme.DRAGON);
            for (LivingEntity e : KLEffects.damageArea(p, at, 5.5, 1.3F)) {
                e.igniteForSeconds(6);
            }
            sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 0.8F);
        });
    }

    // ------------------------------------------------------------------ Cristal

    /** B: three crystal lances fly at your aim and crystallise the ground */
    private static void crystalLance(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT2);
        for (int i = 0; i < 3; i++) {
            final int k = i;
            later(level, i * 3, () -> {
                Vec3 to = aim(p, 24).add((k - 1) * 1.2, 0, 0);
                fx(level, STREAK, p.getEyePosition(), to, 0.3F, 0, Theme.CRYSTAL, 8);
                later(level, 3, () -> {
                    fx(level, PILLAR, to.add(0, -1, 0), UP, 3.5F, 0.6F, Theme.CRYSTAL, 40);
                    KLTerrain.crater(level, to, 2.0, Theme.CRYSTAL);
                    for (LivingEntity e : KLEffects.damageArea(p, to, 2.2, 0.8F)) {
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 3));
                    }
                    sound(level, to, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.5F, 0.8F);
                });
            });
        }
    }

    /** N: a prism shell: resistance for you, shards for everyone close */
    private static void prism(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 2));
        fx(level, DOME, p.position(), UP, 3.0F, 0, Theme.CRYSTAL, 40);
        fx(level, SPARKS, p.position().add(0, 1, 0), UP, 60, 1.0F, Theme.CRYSTAL, 16);
        for (LivingEntity e : KLEffects.damageArea(p, p.position(), 5.5, 1.0F)) {
            Vec3 push = e.position().subtract(p.position()).normalize().scale(1.4);
            e.setDeltaMovement(push.x, 0.4, push.z);
            e.hurtMarked = true;
        }
        sound(level, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 2.0F, 0.6F);
    }

    // ------------------------------------------------------------------ Veneno

    /** B: a pool of venom at your aim that keeps poisoning anything inside */
    private static void toxicPool(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT1);
        Vec3 at = aim(p, 20);
        fx(level, STREAK, p.getEyePosition(), at, 0.3F, 0, Theme.VENOM, 8);
        fx(level, RING, at.add(0, 0.2, 0), UP, 4.0F, 0, Theme.VENOM, 100);
        fx(level, AURA, at, UP, 2.5F, 0, Theme.VENOM, 100);
        KLTerrain.crater(level, at, 1.8, Theme.VENOM);
        for (int i = 0; i < 6; i++) {
            later(level, 4 + i * 16, () -> {
                for (LivingEntity e : KLEffects.damageArea(p, at, 4.0, 0.3F)) {
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 2));
                }
            });
        }
        sound(level, at, SoundEvents.SLIME_SQUISH, 1.5F, 0.6F);
    }

    /** N: a serpent's lunge that bites the closest enemy */
    private static void serpentBite(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.DASH_CUT);
        Vec3 f = KLEffects.forward(p);
        p.setDeltaMovement(f.x * 1.8, 0.2, f.z * 1.8);
        p.hurtMarked = true;
        fx(level, STREAK, p.position().add(0, 1, 0), p.position().add(f.scale(8)).add(0, 1, 0), 0.5F, 0, Theme.VENOM, 8);
        later(level, 6, () -> {
            for (LivingEntity e : KLEffects.damageArea(p, p.position().add(f.scale(1.5)), 3.0, 1.3F)) {
                e.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 2));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1));
                fx(level, CUT_X, e.position().add(0, e.getBbHeight() * 0.5, 0), f, 1.2F, 0, Theme.VENOM, 8);
            }
            sound(level, p.position(), SoundEvents.EVOKER_FANGS_ATTACK, 1.5F, 1.0F);
        });
    }

    // ------------------------------------------------------------------ Lunar

    /** B: a beam of moonlight falls on your aim and lifts enemies */
    private static void moonBeam(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        Vec3 at = aim(p, 26);
        fx(level, PILLAR, at.add(0, -1, 0), UP, 40.0F, 2.0F, Theme.LUNAR, 20);
        later(level, 4, () -> {
            fx(level, DOME, at, UP, 4.0F, 0, Theme.LUNAR, 14);
            KLTerrain.crater(level, at, 3.0, Theme.LUNAR);
            for (LivingEntity e : KLEffects.damageArea(p, at, 3.5, 1.4F)) {
                e.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 30, 1));
            }
            sound(level, at, SoundEvents.BEACON_POWER_SELECT, 2.0F, 1.6F);
        });
    }

    /** N: a lunar eclipse: crescent cuts all around you and darkness for your enemies */
    private static void lunarEclipse(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CLEAVE);
        for (int i = 0; i < 4; i++) {
            final int k = i;
            later(level, i * 3, () -> {
                double a = k * Math.PI / 2;
                Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
                fx(level, SLASH, p.position().add(0, 1, 0).add(dir.scale(2)), dir, 3.0F, 0, Theme.LUNAR, 10);
            });
        }
        for (LivingEntity e : KLEffects.damageArea(p, p.position(), 6, 1.0F)) {
            e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
        }
        sound(level, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 2.0F, 0.5F);
    }

    /** N: a wave of nothingness throws everything away from you */
    private static void voidPulse(ServerPlayer p, ServerLevel level) {
        play(p, KLAnimations.CUT3);
        later(level, 5, () -> {
            Vec3 c = p.position();
            fx(level, RING, c.add(0, 0.1, 0), UP, 9.0F, 0, Theme.VOID, 14);
            fx(level, RING, c.add(0, 1.2, 0), UP, 6.0F, 0, Theme.VOID, 10);
            fx(level, DOME, c, UP, 5.0F, 0, Theme.VOID, 14);
            for (LivingEntity e : KLEffects.damageArea(p, c, 7, 1.0F)) {
                Vec3 push = e.position().subtract(c).normalize().scale(1.6);
                e.setDeltaMovement(push.x, 0.6, push.z);
                e.hurtMarked = true;
            }
            sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 1.0F, 1.4F);
        });
    }
}
