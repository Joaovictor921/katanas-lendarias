package com.katanaslendarias.combat;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.entity.FallingBladeEntity;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.FxShapes;
import com.katanaslendarias.net.KLNetwork;
import com.katanaslendarias.net.UltPayloads;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/**
 * Ultimates: a charge (0..100) fills by dealing damage with a legendary katana; key V releases the katana's
 * maximum-power move. The golden katana's ultimate follows the TikTok sequence beat for beat.
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
public final class KLUltimates {
    public static final float MAX = 100.0F;
    private static final String CHARGE = "katanaslendarias_ult";
    private static final String UNTIL = "katanaslendarias_ult_until";
    private static final String HOME = "katanaslendarias_ult_home";
    private static final String MARK = "katanaslendarias_ult_mark";
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private KLUltimates() {
    }

    // ------------------------------------------------------------------ charge

    public static float charge(Player p) {
        return p.getPersistentData().getFloat(CHARGE);
    }

    public static void setCharge(ServerPlayer p, float v) {
        p.getPersistentData().putFloat(CHARGE, Mth.clamp(v, 0, MAX));
        sync(p);
    }

    static boolean inUltimate(LivingEntity e) {
        return e.getPersistentData().getLong(UNTIL) > e.level().getGameTime();
    }

    @SubscribeEvent
    public static void onDamage(LivingDamageEvent.Post event) {
        if (event.getSource().getEntity() instanceof ServerPlayer sp && sp != event.getEntity()
            && sp.getMainHandItem().getItem() instanceof KatanaItem && !inUltimate(sp)) {
            float before = charge(sp);
            if (before < MAX) {
                setCharge(sp, before + event.getNewDamage() * 1.0F);
            }
        }
    }

    /** Cast a God Wand skill from the katana (only reached when God Wand is installed). */
    public static void godWandCast(LivingEntityPatch<?> patch, String skill) {
        if (patch.getOriginal() instanceof ServerPlayer sp && com.katanaslendarias.compat.GodWandPresence.loaded()) {
            if (!com.katanaslendarias.compat.GodWandCompat.cast(sp, skill)) {
                KatanasLendarias.LOGGER.warn("God Wand refused to cast {}", skill);
            }
        }
    }

    /** The wielder cannot be hurt while an ultimate plays (it is a cinematic). */
    @SubscribeEvent
    public static void onIncoming(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent event) {
        if (inUltimate(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    private static final String LOCK = "katanaslendarias_lock";

    public static void tryUltimate(ServerPlayer sp) {
        tryUltimate(sp, -1);
    }

    private static boolean usesGodWand(Theme t) {
        return t != Theme.STORM && t != Theme.FROST && t != Theme.INFERNO && t != Theme.WIND && t != Theme.TIDE
            && t != Theme.SHADOW && t != Theme.NATURE && t != Theme.DRAGON
            && t != Theme.CRYSTAL && t != Theme.VENOM && t != Theme.LUNAR && t != Theme.GRAVITY;  // the rest have a God Wand skill
    }

    /** where the locked-on enemy is while an ultimate is running, else null */
    @Nullable
    public static Vec3 lockPos(LivingEntity e) {
        if (!inUltimate(e)) {
            return null;
        }
        if (!e.getPersistentData().contains(LOCK)) {
            return storedPoint(e);
        }
        net.minecraft.world.entity.Entity t = e.level().getEntity(e.getPersistentData().getInt(LOCK));
        return t instanceof LivingEntity le && le.isAlive() ? le.position().add(0, le.getBbHeight() * 0.5, 0) : null;
    }

    @Nullable
    private static Vec3 storedPoint(LivingEntity e) {
        CompoundTag pd = e.getPersistentData();
        return pd.contains(LOCKPOS + "x") ? new Vec3(pd.getDouble(LOCKPOS + "x"), pd.getDouble(LOCKPOS + "y"), pd.getDouble(LOCKPOS + "z")) : null;
    }

    /** the centre of an ultimate: the locked enemy, or the ground a few blocks ahead */
    static Vec3 focus(LivingEntity e) {
        // the place chosen at the release: effects, film camera and crater all agree on it
        Vec3 l = inUltimate(e) ? storedPoint(e) : null;
        if (l == null) {
            l = lockPos(e);
        }
        if (l != null) {
            return l;
        }
        Vec3 f = e.position().add(KLEffects.forward(e).scale(7));
        return e.level() instanceof ServerLevel s ? ground(s, f.x, f.z) : f;
    }

    private static final String AIM = "katanaslendarias_aim";
    private static final String HOVER = "katanaslendarias_hover";
    private static final String NOFALL = "katanaslendarias_nofall";
    private static final String LOCKPOS = "katanaslendarias_lockpos";
    /** how long the player hangs in the air choosing a target */
    public static final int AIM_TICKS = 160;
    private static final int RISE_TICKS = 12;

    public static boolean aiming(LivingEntity e) {
        return e.getPersistentData().getLong(AIM) > e.level().getGameTime();
    }

    private static void sync(ServerPlayer p) {
        int aim = (int) Math.max(0, p.getPersistentData().getLong(AIM) - p.level().getGameTime());
        PacketDistributor.sendToPlayer(p, new UltPayloads.Sync(charge(p), aim));
    }

    /** the locked enemy while an ultimate runs, or null */
    @Nullable
    public static LivingEntity lockEntity(LivingEntity e) {
        if (!e.getPersistentData().contains(LOCK) || !inUltimate(e)) {
            return null;
        }
        return e.level().getEntity(e.getPersistentData().getInt(LOCK)) instanceof LivingEntity le && le.isAlive() ? le : null;
    }

    static Vec3 lookPoint(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(reach));
        net.minecraft.world.phys.HitResult hit = p.level().clip(new net.minecraft.world.level.ClipContext(eye, end,
            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? end : hit.getLocation();
    }

    /**
     * V with a full bar: the player rises into the air (like the God Wand) and has a few seconds to choose who
     * receives the ultimate; V or left click (the client sends the target) releases it.
     */
    public static void tryUltimate(ServerPlayer sp, int targetId) {
        if (aiming(sp)) {
            if (sp.getPersistentData().getBoolean(FUGA)) {
                fugaRelease(sp, targetId);
            } else {
                release(sp, targetId);
            }
            return;
        }
        if (!(sp.getMainHandItem().getItem() instanceof KatanaItem katana) || inUltimate(sp) || targetId != -1) {
            return;
        }
        if (!sp.isCreative() && charge(sp) < MAX) {
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.6F, 0.6F);
            return;
        }
        boolean gw = com.katanaslendarias.compat.GodWandPresence.loaded();
        if (gw && usesGodWand(katana.theme()) && com.katanaslendarias.compat.GodWandCompat.busy(sp)) {
            sp.level().playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.6F, 0.6F);
            return;
        }
        CompoundTag pd = sp.getPersistentData();
        long now = sp.level().getGameTime();
        if (gw && katana.theme() == Theme.CRIMSON) {
            startFuga(sp);
            return;
        }
        pd.putLong(AIM, now + AIM_TICKS);
        pd.putLong(UNTIL, now + AIM_TICKS + 5);
        pd.putBoolean(HOVER, true);
        pd.putBoolean(NOFALL, true);
        pd.remove(LOCK);
        pd.remove(LOCKPOS + "x");
        sp.setNoGravity(true);
        setCharge(sp, 0);
        sync(sp);
        if (sp.level() instanceof ServerLevel level) {
            Theme t = katana.theme();
            fx(level, RING, sp.position().add(0, 0.1, 0), UP, 6.0F, 0, t, 18);
            fx(level, PILLAR, sp.position(), UP, 10.0F, 0.6F, t, 16);
            fx(level, AURA, sp.position(), UP, 1.2F, 0, t, AIM_TICKS);
            play(level, sp.position(), SoundEvents.BEACON_ACTIVATE, 2.0F, 1.2F);
            play(level, sp.position(), SoundEvents.ELYTRA_FLYING, 0.6F, 1.6F);
        }
    }

    /** God Wand skills that last only a moment */
    @Nullable
    private static String quickSkill(Theme t) {
        return switch (t) {
            case TERRA -> "earth_drill";
            case DOMINION -> "block_dominion";
            case TITAN -> "stone_cannon";
            default -> null;
        };
    }

    /** adds the God Wand skill of these katanas to the end of the scene */
    static void withGodWand(LivingEntityPatch<?> patch, Theme t, boolean finale) {
        String skill = quickSkill(t);
        if (skill != null && finale) {
            godWandCast(patch, skill);
        }
    }

    private static void release(ServerPlayer sp, int targetId) {
        CompoundTag pd = sp.getPersistentData();
        pd.remove(AIM);
        sync(sp);
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(sp, ServerPlayerPatch.class);
        if (!(sp.getMainHandItem().getItem() instanceof KatanaItem katana) || patch == null) {
            pd.remove(UNTIL);
            return;
        }
        net.minecraft.world.entity.Entity locked = targetId >= 0 ? sp.level().getEntity(targetId) : null;
        if (locked instanceof LivingEntity le && le.isAlive() && le != sp && le.distanceTo(sp) < 128) {
            pd.putInt(LOCK, targetId);
            sp.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, le.getEyePosition());
        } else {
            pd.remove(LOCK);
        }
        Vec3 at = below((ServerLevel) sp.level(), pd.contains(LOCK) ? locked.position() : lookPoint(sp, Mth.clamp(sp.requestedViewDistance() * 16 * 0.45, 40, 80)));
        pd.putDouble(LOCKPOS + "x", at.x);
        pd.putDouble(LOCKPOS + "y", at.y);
        pd.putDouble(LOCKPOS + "z", at.z);
        // God Wand's quick skills join this mod's full scene instead of replacing it (see withGodWand)
        boolean gw = com.katanaslendarias.compat.GodWandPresence.loaded() && usesGodWand(katana.theme()) && quickSkill(katana.theme()) == null;
        AnimationManager.AnimationAccessor<?> anim;
        int ticks;
        switch (katana.theme()) {
            case AURUM -> { anim = gw ? KLAnimations.GW_SWORD_RAIN : KLAnimations.ULT_SUN; ticks = gw ? 540 : 312; }
            case CRIMSON -> { anim = gw ? KLAnimations.GW_FUGA : KLAnimations.ULT_CRIMSON; ticks = gw ? 308 : 186; }
            case VOID -> { anim = gw ? KLAnimations.GW_SUPERNOVA : KLAnimations.ULT_VOID; ticks = gw ? 422 : 186; }
            case PURPLE -> { anim = gw ? KLAnimations.GW_PURPLE : KLAnimations.ULT_PURPLE; ticks = 414; }
            case ATOMIC -> { anim = gw ? KLAnimations.GW_ATOMIC : KLAnimations.ULT_ATOMIC; ticks = 482; }
            case FROST -> { anim = KLAnimations.ULT_FROST; ticks = 200; }
            case INFERNO -> { anim = KLAnimations.ULT_INFERNO; ticks = 200; }
            case SILENT -> { anim = gw ? KLAnimations.GW_SILENT : KLAnimations.ULT_SILENT; ticks = gw ? 520 : 200; }
            case GRAVITY -> { anim = gw ? KLAnimations.GW_SINGULARITY : KLAnimations.ULT_GRAVITY; ticks = gw ? 170 : 185; }
            case TERRA -> { anim = gw ? KLAnimations.GW_EARTH : KLAnimations.ULT_TERRA; ticks = gw ? 170 : 185; }
            case DOMINION -> { anim = gw ? KLAnimations.GW_DOMINION : KLAnimations.ULT_DOMINION; ticks = gw ? 170 : 185; }
            case WIND -> { anim = KLAnimations.ULT_WIND; ticks = 185; }
            case TIDE -> { anim = KLAnimations.ULT_TIDE; ticks = 185; }
            case TITAN -> { anim = gw ? KLAnimations.GW_TITAN : KLAnimations.ULT_TITAN; ticks = gw ? 170 : 185; }
            case SHADOW -> { anim = KLAnimations.ULT_SHADOW; ticks = 185; }
            case NATURE -> { anim = KLAnimations.ULT_NATURE; ticks = 185; }
            case DRAGON -> { anim = KLAnimations.ULT_DRAGON; ticks = 205; }
            case CRYSTAL -> { anim = KLAnimations.ULT_CRYSTAL; ticks = 185; }
            case VENOM -> { anim = KLAnimations.ULT_VENOM; ticks = 185; }
            case LUNAR -> { anim = KLAnimations.ULT_LUNAR; ticks = 172; }
            default -> { anim = KLAnimations.ULT_STORM; ticks = 164; }
        }
        pd.putLong(UNTIL, sp.level().getGameTime() + ticks);
        film(sp, katana.theme(), at, gw && usesGodWand(katana.theme()));
        patch.playAnimationSynchronized((AnimationManager.AnimationAccessor) anim, 0.0F);
        if (anim == KLAnimations.ULT_SUN) {
            KLSun.start(sp, at);
        }
    }

    // ------------------------------------------------------------------ film camera

    /** starts the film camera on the caster's screen; God Wand brings its own for five of its skills */
    private static void film(ServerPlayer sp, Theme t, Vec3 at, boolean godWand) {
        if (godWand) {
            if (t == Theme.VOID) {
                KLNetwork.cine(sp, 0, at, 1, t, 420);
            }
            return;
        }
        double seconds = switch (t) {
            case AURUM -> KLSun.IMPACT / 20.0;
            case CRIMSON -> 8.0;
            case STORM -> 5.2;
            case VOID -> 7.45;
            case PURPLE -> 15.0 + 0.6;
            case ATOMIC -> 19.1;
            case FROST, SILENT -> 7.6;
            case INFERNO -> 6.9 + 0.7;
            case DOMINION -> 6.4 + 0.45;
            case VENOM -> 6.4 + 0.25;
            case TITAN -> 6.4 + Math.max(3, at.distanceTo(sp.position()) / 4.0) / 20.0;
            case DRAGON -> 7.2 + 0.4;
            case LUNAR -> 5.4;
            default -> 6.4;
        };
        UltSounds.score((ServerLevel) sp.level(), sp.position(), at, t, (int) Math.round(seconds * 20));
        KLNetwork.cine(sp, 0, t == Theme.ATOMIC ? below((ServerLevel) sp.level(), sp.position()) : at, 0, t, (int) Math.round(seconds * 20) + 2);
    }

    /** the ultimate lands: the caster stays safe while the camera shows it */
    static void filmImpact(LivingEntity e, Vec3 c, float radius, Theme t) {
        if (e instanceof ServerPlayer sp) {
            KLNetwork.cine(sp, 1, c, radius, t, 0);
            if (inUltimate(sp)) {
                long safe = sp.level().getGameTime() + (t.tier() == 3 ? 118 : t.tier() == 2 ? 80 : 58);
                sp.getPersistentData().putLong(UNTIL, Math.max(sp.getPersistentData().getLong(UNTIL), safe));
            }
        }
    }

    /** the first solid ground under a point (or the point itself when there is none close by) */
    static Vec3 below(ServerLevel level, Vec3 p) {
        net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(p.add(0, 0.6, 0), p.add(0, -120, 0),
            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.isInside() ? p : hit.getLocation();
    }

    // ------------------------------------------------------------------ God Wand Fuga: say "Fu...", aim, release "...ga"
    private static final String FUGA = "katanaslendarias_fuga";
    private static final String FUGA_FIRED = "katanaslendarias_fuga_fired";
    private static final String FUGA_AT = "katanaslendarias_fuga_at";
    private static final String FUGA_PENDING = "katanaslendarias_fuga_pending";
    /**
     * God Wand's "Fuga" chant plays in full while the arrow is drawn (12.5 s); then the crosshair appears and the arrow
     * is held while you aim, up to 10 s more; left click releases it
     */
    private static final int FUGA_CHARGE = 255;
    private static final int FUGA_HOLD = 200;

    private static void startFuga(ServerPlayer sp) {
        CompoundTag pd = sp.getPersistentData();
        long now = sp.level().getGameTime();
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(sp, ServerPlayerPatch.class);
        if (patch == null) {
            return;
        }
        pd.putBoolean(FUGA, true);
        pd.remove(FUGA_FIRED);
        pd.remove(FUGA_PENDING);
        pd.remove(FUGA_AT + "_aim");
        pd.putLong(FUGA_AT, now);
        // no crosshair during the "Fu..." chant: it appears when the chant is over (see fugaTick)
        pd.remove(AIM);
        pd.putLong(UNTIL, now + FUGA_CHARGE + FUGA_HOLD + 150);
        pd.putBoolean(NOFALL, true);
        pd.remove(LOCK);
        pd.remove(LOCKPOS + "x");
        setCharge(sp, 0);
        sync(sp);
        patch.playAnimationSynchronized((AnimationManager.AnimationAccessor) KLAnimations.GW_FUGA, 0.0F);
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new UltPayloads.FugaCue(0, sp.getId()));
        if (!com.katanaslendarias.compat.GodWandCompat.cast(sp, "fuga")) {
            pd.remove(FUGA);
            pd.remove(AIM);
            pd.remove(UNTIL);
            sync(sp);
        }
    }

    /** where the Fuga arrow goes: the enemy you picked or the point under your crosshair */
    private static Vec3 fugaTarget(ServerPlayer sp) {
        LivingEntity locked = lockEntity(sp);
        Vec3 to = locked != null ? locked.position().add(0, locked.getBbHeight() * 0.5, 0) : lookPoint(sp, 160);
        Vec3 eye = sp.getEyePosition();
        Vec3 d = to.subtract(eye);
        // a short flight would skip the "...ga!" of the release, so the arrow always flies at least 12 blocks;
        // God Wand only draws the explosion within 96 blocks of the viewer, so it never lands farther than 90
        Vec3 dir = d.lengthSqr() < 1.0E-4 ? sp.getLookAngle() : d.normalize();
        double len = Mth.clamp(d.length(), 12.0, 90.0);
        return eye.add(dir.scale(len));
    }

    private static void fugaRelease(ServerPlayer sp, int targetId) {
        CompoundTag pd = sp.getPersistentData();
        net.minecraft.world.entity.Entity locked = targetId >= 0 ? sp.level().getEntity(targetId) : null;
        if (locked instanceof LivingEntity le && le.isAlive() && le != sp) {
            pd.putInt(LOCK, targetId);
        }
        pd.putBoolean(FUGA_PENDING, true);
        pd.remove(AIM);
        sync(sp);
    }

    private static void fugaTick(ServerPlayer sp, CompoundTag pd) {
        long now = sp.level().getGameTime();
        int phase = com.katanaslendarias.compat.GodWandCompat.fugaPhase(sp);
        if (phase == 0) {
            long age = now - pd.getLong(FUGA_AT);
            if (age >= FUGA_CHARGE && !pd.getBoolean(FUGA_AT + "_aim")) {
                // "Fu..." is over: show the crosshair; left click releases "...ga!" where you aim
                pd.putBoolean(FUGA_AT + "_aim", true);
                pd.putLong(AIM, now + FUGA_HOLD);
                sync(sp);
            }
            com.katanaslendarias.compat.GodWandCompat.fugaAim(sp, fugaTarget(sp));
            boolean timeUp = age >= FUGA_CHARGE + FUGA_HOLD;
            if (age >= FUGA_CHARGE && (pd.getBoolean(FUGA_PENDING) || timeUp)) {
                // the chant is over: "...ga!"
                pd.remove(FUGA_PENDING);
                com.katanaslendarias.compat.GodWandCompat.fugaFire(sp, fugaTarget(sp));
            } else {
                // keep the drawn arrow waiting for the player's click (God Wand would launch on its own)
                com.katanaslendarias.compat.GodWandCompat.fugaHold(sp);
            }
        } else if (phase == 1 && pd.getBoolean(FUGA_FIRED) && now - pd.getLong(FUGA_AT + "_launch") < 6) {
            com.katanaslendarias.compat.GodWandCompat.fugaStall(sp);
        } else if (phase > 0 && !pd.getBoolean(FUGA_FIRED)) {
            pd.putBoolean(FUGA_FIRED, true);
            pd.putLong(FUGA_AT + "_launch", now);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new UltPayloads.FugaCue(1, sp.getId()));
            if (phase == 1) {
                com.katanaslendarias.compat.GodWandCompat.fugaStall(sp);
            }
            pd.remove(AIM);
            pd.remove(FUGA_PENDING);
            sync(sp);
            ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(sp, ServerPlayerPatch.class);
            if (patch != null) {
                patch.playAnimationSynchronized((AnimationManager.AnimationAccessor) KLAnimations.GW_FUGA_FIRE, 0.0F);
            }
        } else if (phase < 0 && (pd.getBoolean(FUGA_FIRED) || now - pd.getLong(FUGA_AT) > 20)) {
            pd.remove(FUGA);
            pd.remove(FUGA_FIRED);
            pd.remove(FUGA_PENDING);
            if (aiming(sp)) {
                pd.remove(AIM);
                sync(sp);
            }
        }
    }

    /** rising, hovering while aiming, staying up during the ultimate and the automatic release */
    @SubscribeEvent
    public static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) {
            return;
        }
        CompoundTag pd = sp.getPersistentData();
        if (pd.getBoolean(FUGA)) {
            fugaTick(sp, pd);
        }
        if (!pd.getBoolean(HOVER)) {
            return;
        }
        long now = sp.level().getGameTime();
        if (aiming(sp)) {
            long left = pd.getLong(AIM) - now;
            long t = AIM_TICKS - left;
            Vec3 v = sp.getDeltaMovement();
            sp.setDeltaMovement(v.x * 0.6, t < RISE_TICKS ? 0.42 : 0.0, v.z * 0.6);
            sp.hurtMarked = true;
            sp.fallDistance = 0;
            if (left <= 1) {
                release(sp, -2);
            }
        } else if (inUltimate(sp)) {
            sp.fallDistance = 0;
            LivingEntity held = now % 10 == 0 && !com.katanaslendarias.compat.GodWandPresence.loaded() ? lockEntity(sp) : null;
            if (held != null) {
                held.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 6, false, false));
            }
        } else {
            pd.remove(HOVER);
            sp.setNoGravity(false);
        }
    }

    /** whoever released an ultimate lands safely afterwards */
    @SubscribeEvent
    public static void onFall(net.neoforged.neoforge.event.entity.living.LivingFallEvent event) {
        CompoundTag pd = event.getEntity().getPersistentData();
        if (pd.getBoolean(NOFALL)) {
            event.setCanceled(true);
            if (!inUltimate(event.getEntity()) && !aiming(event.getEntity())) {
                pd.remove(NOFALL);
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    @Nullable
    static ServerLevel server(LivingEntity e) {
        return e.level() instanceof ServerLevel s ? s : null;
    }

    static void fx(ServerLevel level, int kind, Vec3 pos, Vec3 vec, float a, float b, Theme t, int life) {
        KLNetwork.fx(level, kind, pos, vec, a, b, t, life);
    }

    static final int WHITE = 4, BLACK = 5, FIRE = 6, NIGHT = 7;

    static void fx(ServerLevel level, int kind, Vec3 pos, Vec3 vec, float a, float b, int palette, int life) {
        KLNetwork.fx(level, kind, pos, vec, a, b, palette, life);
    }

    static void play(ServerLevel level, Vec3 at, SoundEvent s, float vol, float pitch) {
        level.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, vol, pitch);
    }

    static Vec3 ground(ServerLevel level, double x, double z) {
        return new Vec3(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)), z);
    }

    private static Vec3 zone(LivingEntity e, double dist) {
        Vec3 f = KLEffects.forward(e);
        Vec3 p = e.position().add(f.scale(dist));
        return e.level() instanceof ServerLevel s ? ground(s, p.x, p.z) : p;
    }

    static List<LivingEntity> enemies(LivingEntity e, Vec3 c, double r) {
        return KLEffects.enemiesAround(e, c, r);
    }

    static void blast(LivingEntity e, Vec3 c, double radius, float mult, double knock) {
        for (LivingEntity hit : KLEffects.damageArea(e, c, radius, mult)) {
            Vec3 push = hit.position().subtract(c);
            push = push.lengthSqr() < 1.0E-4 ? new Vec3(0, 0, 0) : push.normalize().scale(knock);
            hit.setDeltaMovement(push.x, 0.35 + knock * 0.3, push.z);
            hit.hurtMarked = true;
        }
    }

    // ================================================================== CRIMSON: Lua de Sangue
    private static Vec3 home(LivingEntity e) {
        CompoundTag d = e.getPersistentData();
        if (d.contains(HOME + "x")) {
            return new Vec3(d.getDouble(HOME + "x"), d.getDouble(HOME + "y"), d.getDouble(HOME + "z"));
        }
        return e.position();
    }

    private static Vec3 homeForward(LivingEntity e) {
        CompoundTag d = e.getPersistentData();
        if (d.contains(HOME + "fx")) {
            return new Vec3(d.getDouble(HOME + "fx"), 0, d.getDouble(HOME + "fz"));
        }
        return KLEffects.forward(e);
    }

    private static void saveHome(LivingEntity e) {
        CompoundTag d = e.getPersistentData();
        Vec3 f = KLEffects.forward(e);
        d.putDouble(HOME + "x", e.getX());
        d.putDouble(HOME + "y", e.getY());
        d.putDouble(HOME + "z", e.getZ());
        d.putDouble(HOME + "fx", f.x);
        d.putDouble(HOME + "fz", f.z);
    }


    public static void crimsonMoon(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        saveHome(e);
        Vec3 f = KLEffects.forward(e);
        fx(level, TINT, e.position(), UP, 0.32F, 0, Theme.CRIMSON, 182);
        fx(level, SUN, e.position().add(f.scale(32)).add(0, 24, 0), Vec3.ZERO, 7.0F, 0, Theme.CRIMSON, 184);
        fx(level, AURA, e.position(), UP, 1.3F, 0, Theme.CRIMSON, 40);
        play(level, e.position(), SoundEvents.WITHER_AMBIENT, 1.5F, 0.5F);
    }

    public static void crimsonPhantom(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        Vec3 before = e.position().add(0, 1, 0);
        LivingEntity target = enemies(e, home(e), 24).stream()
            .filter(t -> now - t.getPersistentData().getLong(MARK) > 120)
            .min(Comparator.comparingDouble(t -> t.distanceToSqr(e)))
            .orElse(null);
        Vec3 f;
        if (target != null) {
            Vec3 dir = target.position().subtract(e.position());
            dir = new Vec3(dir.x, 0, dir.z);
            dir = dir.lengthSqr() < 1.0E-4 ? KLEffects.forward(e) : dir.normalize();
            Vec3 dest = null;
            float yaw = 0;
            // behind the target if there is room, else in front of it, else stay and cut from range
            search:
            for (double side : new double[]{1.6, -1.6, 2.4, -2.4, 0.9}) {
                for (int dy = 0; dy <= 2; dy++) {
                    Vec3 cand = target.position().add(dir.scale(side)).add(0, dy, 0);
                    if (!free(level, cand)) {
                        continue;
                    }
                    dest = cand;
                    Vec3 look = side > 0 ? dir.scale(-1) : dir;
                    yaw = (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG);
                    break search;
                }
            }
            if (dest != null) {
                if (e instanceof ServerPlayer sp) {
                    sp.teleportTo(level, dest.x, dest.y, dest.z, yaw, 0.0F);
                } else {
                    e.teleportTo(dest.x, dest.y, dest.z);
                }
            }
            target.getPersistentData().putLong(MARK, now);
            KLEffects.hurt(e, target, KLEffects.baseDamage(e) * 1.0F);
            fx(level, HIT, target.position().add(0, target.getBbHeight() * 0.55, 0), dir, 1.4F, 0, Theme.CRIMSON, 8);
            f = dir;
        } else {
            f = KLEffects.forward(e);
        }
        Vec3 after = e.position().add(0, 1, 0);
        fx(level, STREAK, before, after, 0.09F, 0, Theme.CRIMSON, 14);
        fx(level, SLASH, after, f, (level.random.nextFloat() - 0.5F) * 140, 3.0F, Theme.CRIMSON, 9);
        play(level, after, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.6F + level.random.nextFloat() * 0.3F);
    }

    private static boolean free(ServerLevel level, Vec3 feet) {
        net.minecraft.core.BlockPos p = net.minecraft.core.BlockPos.containing(feet);
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty()
            && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty();
    }

    public static void crimsonReturn(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 h = home(e);
        Vec3 before = e.position().add(0, 1, 0);
        Vec3 f = homeForward(e);
        float yaw = (float) (Mth.atan2(-f.x, f.z) * Mth.RAD_TO_DEG);
        if (e instanceof ServerPlayer sp) {
            sp.teleportTo(level, h.x, h.y, h.z, yaw, 0.0F);
        } else {
            e.teleportTo(h.x, h.y, h.z);
        }
        fx(level, STREAK, before, h.add(0, 1, 0), 0.1F, 0, Theme.CRIMSON, 14);
    }

    public static void crimsonFinale(LivingEntityPatch<?> patch) {
        KLNewUlts.devastate(patch, Theme.CRIMSON, 7, 3.0F, 0, false);
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        long now = level.getGameTime();
        float dmg = KLEffects.baseDamage(e) * 2.8F;
        play(level, e.position(), SoundEvents.IRON_TRAPDOOR_CLOSE, 2.0F, 1.6F);
        for (LivingEntity hit : enemies(e, home(e), 34)) {
            if (now - hit.getPersistentData().getLong(MARK) > 140) {
                continue;
            }
            Vec3 c = hit.position().add(0, hit.getBbHeight() * 0.55, 0);
            fx(level, CUT_X, c, UP, Math.max(2.2F, hit.getBbHeight() * 1.5F), 0, Theme.CRIMSON, 14);
            KLEffects.hurt(e, hit, dmg);
            hit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4));
        }
        Vec3 f = homeForward(e);
        fx(level, DOME, e.position().add(f.scale(32)).add(0, 24, 0), UP, 10.0F, 0, Theme.CRIMSON, 18);
        fx(level, FLASH, e.position(), UP, 0.8F, 0, Theme.CRIMSON, 0);
        fx(level, SHAKE, e.position(), UP, 2.5F, 0, Theme.CRIMSON, 0);
        play(level, e.position(), SoundEvents.PLAYER_ATTACK_CRIT, 2.0F, 0.6F);
        play(level, e.position(), SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 1.4F);
    }

    // ================================================================== STORM: Ira do Trovao (~8 s)
    // charge -> plant the blade -> a web of chained lightning between every enemy -> heaven strikes the blade -> thunder spear

    private static Vec3 blade(LivingEntity e) {
        return e.position().add(KLEffects.forward(e).scale(1.0)).add(0, 0.2, 0);
    }

    public static void stormCharge(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, MIST, focus(e), UP, 46.0F, 27.0F, Theme.STORM, 170);
        fx(level, TINT, e.position(), UP, 0.35F, 0, Theme.STORM, 164);
        fx(level, AURA, e.position(), UP, 1.2F, 0, Theme.STORM, 30);
        play(level, e.position(), SoundEvents.BEACON_POWER_SELECT, 1.5F, 1.6F);
    }

    /** electricity coils around the wielder while charging */
    public static void stormCoil(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        RandomSource r = level.random;
        Vec3 c = e.position().add(0, 1.0, 0);
        for (int i = 0; i < 4; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            Vec3 o = c.add(Math.cos(a) * 2.2, (r.nextDouble() - 0.3) * 2, Math.sin(a) * 2.2);
            fx(level, LIGHTNING, o, c.add((r.nextDouble() - 0.5) * 0.6, (r.nextDouble() - 0.5), (r.nextDouble() - 0.5) * 0.6), 0, 0, Theme.STORM, 4);
        }
        play(level, c, SoundEvents.CONDUIT_ATTACK_TARGET, 1.0F, 1.8F);
    }

    public static void stormPlant(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 b = blade(e);
        fx(level, RING, b, UP, 16.0F, 0, Theme.STORM, 20);
        fx(level, RING, b, UP, 8.0F, 0, Theme.STORM, 14);
        fx(level, SPARKS, b, UP, 50, 0.9F, Theme.STORM, 18);
        fx(level, FLASH, b, UP, 0.4F, 0, Theme.STORM, 0);
        fx(level, SHAKE, b, UP, 1.5F, 0, Theme.STORM, 0);
        KLEffects.damageArea(e, b, 5, 0.8F);
        play(level, b, SoundEvents.ANVIL_LAND, 1.5F, 0.6F);
        play(level, b, SoundEvents.LIGHTNING_BOLT_IMPACT, 2.0F, 1.2F);
    }

    /** chained lightning: from the planted blade to the nearest enemy, then enemy to enemy */
    public static void stormWeb(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 from = blade(e);
        fx(level, RING, from, UP, 7.0F, 0, Theme.STORM, 10);
        List<LivingEntity> left = new java.util.ArrayList<>(enemies(e, e.position(), 20));
        int hops = 0;
        while (!left.isEmpty() && hops < 10) {
            final Vec3 f0 = from;
            LivingEntity next = left.stream().min(Comparator.comparingDouble(t -> t.position().distanceToSqr(f0))).get();
            left.remove(next);
            Vec3 to = next.position().add(0, next.getBbHeight() * 0.55, 0);
            fx(level, LIGHTNING, from, to, 0, 0, Theme.STORM, 6);
            KLEffects.hurt(e, next, KLEffects.baseDamage(e) * 0.5F);
            next.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 5));
            from = to;
            hops++;
        }
        play(level, e.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 1.4F + level.random.nextFloat() * 0.3F);
    }

    public static void stormSkyBolt(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        RandomSource r = level.random;
        List<LivingEntity> targets = enemies(e, e.position(), 20);
        Vec3 at = !targets.isEmpty() && r.nextFloat() < 0.5F ? targets.get(r.nextInt(targets.size())).position()
            : ground(level, e.getX() + (r.nextDouble() - 0.5) * 30, e.getZ() + (r.nextDouble() - 0.5) * 30);
        fx(level, LIGHTNING, at.add((r.nextDouble() - 0.5) * 4, 28, (r.nextDouble() - 0.5) * 4), at, 0, 0, Theme.STORM, 7);
        fx(level, RING, at.add(0, 0.1, 0), UP, 2.6F, 0, Theme.STORM, 8);
        KLEffects.damageArea(e, at, 2.4, 0.5F);
    }

    /** heaven answers: a colossal bolt strikes the raised blade */
    public static void stormGather(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 tip = e.position().add(0, 2.8, 0);
        for (int i = 0; i < 3; i++) {
            fx(level, LIGHTNING, tip.add((i - 1) * 3, 42, (i - 1) * 2), tip, 0, 0, Theme.STORM, 12);
        }
        fx(level, PILLAR, e.position(), UP, 44.0F, 1.4F, Theme.STORM, 16);
        fx(level, SUN, tip, Vec3.ZERO, 1.2F, 0, Theme.STORM, 14);
        fx(level, FLASH, tip, UP, 0.8F, 0, Theme.STORM, 0);
        fx(level, SHAKE, tip, UP, 2.0F, 0, Theme.STORM, 0);
        play(level, tip, SoundEvents.TRIDENT_THUNDER.value(), 4.0F, 0.7F);
        play(level, tip, SoundEvents.LIGHTNING_BOLT_THUNDER, 3.0F, 1.0F);
    }

    /** the thunder spear: a horizontal lance of lightning tearing through everything ahead */
    public static void stormSpear(LivingEntityPatch<?> patch) {
        KLNewUlts.devastate(patch, Theme.STORM, 8, 3.0F, 0, false);
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 f = KLEffects.forward(e);
        Vec3 a = e.position().add(0, 1.4, 0).add(f.scale(1.2));
        Vec3 b = focus(e).add(0, 1, 0);
        f = b.subtract(a).normalize();
        for (int i = 0; i < 3; i++) {
            fx(level, LIGHTNING, a, b.add(0, (i - 1) * 0.8, 0), 0, 0, Theme.STORM, 12);
        }
        fx(level, STREAK, a, b, 0.6F, 0, Theme.STORM, 14);
        float dmg = KLEffects.baseDamage(e) * 3.0F;
        for (LivingEntity hit : enemies(e, a.add(f.scale(16)), 18)) {
            Vec3 p = hit.position().add(0, hit.getBbHeight() * 0.5, 0);
            double t = Mth.clamp(p.subtract(a).dot(f), 0, 32);
            if (p.distanceTo(a.add(f.scale(t))) < 3.0) {
                KLEffects.hurt(e, hit, dmg);
                hit.setDeltaMovement(f.x * 1.6, 0.5, f.z * 1.6);
                hit.hurtMarked = true;
                fx(level, HIT, p, f, 1.4F, 0, Theme.STORM, 8);
            }
        }
        Vec3 end = b;
        fx(level, DOME, end, UP, 12.0F, 0, Theme.STORM, 22);
        fx(level, RING, end.add(0, 0.2, 0), UP, 18.0F, 0, Theme.STORM, 18);
        fx(level, SPARKS, end.add(0, 1, 0), UP, 70, 1.3F, Theme.STORM, 20);
        fx(level, FLASH, a, UP, 0.9F, 0, Theme.STORM, 0);
        fx(level, SHAKE, a, UP, 3.0F, 0, Theme.STORM, 0);
        KLEffects.damageArea(e, end, 9, 2.0F);
        play(level, a, SoundEvents.TRIDENT_THUNDER.value(), 4.0F, 1.2F);
        play(level, end, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.8F);
    }

    public static void stormAfter(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, RING, e.position().add(0, 0.2, 0), UP, 24.0F, 0, Theme.STORM, 22);
        fx(level, SPARKS, e.position().add(0, 1, 0), UP, 40, 1.0F, Theme.STORM, 18);
    }

    // ================================================================== VOID: Colapso Estelar

    private static Vec3 starCentre(LivingEntity e) {
        return focus(e).add(0, 7.0, 0);
    }

    public static void voidLeap(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        saveHome(e);
        fx(level, TINT, e.position(), UP, 0.35F, 0, Theme.VOID, 184);
        fx(level, RING, e.position().add(0, 0.05, 0), UP, 5.0F, 0, Theme.VOID, 14);
        fx(level, AURA, e.position(), UP, 1.2F, 0, Theme.VOID, 30);
        play(level, e.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.5F, 0.8F);
    }

    public static void voidStar(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, BLACK_HOLE, starCentre(e), UP, 5.5F, 0, Theme.VOID, 126);
        fx(level, SHAKE, starCentre(e), UP, 1.5F, 0, Theme.VOID, 0);
        play(level, starCentre(e), SoundEvents.WARDEN_SONIC_CHARGE, 3.0F, 0.5F);
    }

    public static void voidPull(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = starCentre(e);
        for (LivingEntity hit : enemies(e, c, 30)) {
            Vec3 pull = c.subtract(hit.position()).normalize().scale(1.0);
            hit.setDeltaMovement(pull.x, Math.max(0.15, pull.y * 0.6), pull.z);
            hit.hurtMarked = true;
        }
        KLEffects.damageArea(e, c, 7, 0.35F);
        play(level, c, SoundEvents.PORTAL_AMBIENT, 1.5F, 0.5F);
    }

    public static void voidSupernova(LivingEntityPatch<?> patch) {
        KLNewUlts.devastate(patch, Theme.VOID, 11, 3.0F, 0, false);
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = starCentre(e);
        fx(level, DOME, c.subtract(0, 4.5, 0), UP, 24.0F, 0, Theme.VOID, 30);
        fx(level, RING, c.subtract(0, 4.3, 0), UP, 34.0F, 0, Theme.VOID, 26);
        fx(level, RING, c, UP, 18.0F, 0, Theme.VOID, 18);
        fx(level, SPARKS, c, UP, 100, 1.6F, Theme.VOID, 24);
        fx(level, FLASH, c, UP, 0.9F, 0, Theme.VOID, 0);
        fx(level, SHAKE, c, UP, 3.5F, 0, Theme.VOID, 0);
        blast(e, c, 14, 4.0F, 1.8);
        play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 4.0F, 0.4F);
        play(level, c, SoundEvents.END_PORTAL_SPAWN, 2.0F, 1.2F);
    }

    // ================================================================== PURPLE (own version, used without God Wand)
    private static Vec3 side(LivingEntity e, double s, double up) {
        Vec3 f = KLEffects.forward(e);
        return e.position().add(-f.z * s, up, f.x * s).add(f.scale(1.2));
    }

    public static void purpleBlue(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = side(e, -1.6, 1.6);
        fx(level, TINT, e.position(), UP, 0.25F, 0, NIGHT, 300);
        fx(level, SUN, c, Vec3.ZERO, 0.8F, 0, Theme.STORM, 280);
        fx(level, RING, c, UP, 6.0F, 0, Theme.STORM, 20);
        play(level, c, SoundEvents.BEACON_POWER_SELECT, 2.0F, 0.6F);
    }

    public static void purpleRed(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = side(e, 1.6, 1.6);
        fx(level, SUN, c, Vec3.ZERO, 0.8F, 0, Theme.CRIMSON, 140);
        fx(level, RING, c, UP, 6.0F, 0, Theme.CRIMSON, 20);
        play(level, c, SoundEvents.BLAZE_AMBIENT, 2.0F, 0.6F);
    }

    public static void purplePull(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        if (server(e) == null) {
            return;
        }
        Vec3 c = side(e, -1.6, 1.6);
        for (LivingEntity t : enemies(e, c, 14)) {
            Vec3 pull = c.subtract(t.position()).normalize().scale(0.5);
            t.setDeltaMovement(pull.x, 0.1, pull.z);
            t.hurtMarked = true;
        }
    }

    public static void purpleMerge(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = e.position().add(KLEffects.forward(e).scale(1.6)).add(0, 1.6, 0);
        fx(level, SUN, c, Vec3.ZERO, 1.6F, 0, Theme.PURPLE, 26);
        fx(level, FLASH, c, UP, 0.5F, 0, Theme.PURPLE, 0);
        fx(level, SHAKE, c, UP, 1.5F, 0, Theme.PURPLE, 0);
        play(level, c, SoundEvents.END_PORTAL_SPAWN, 1.5F, 1.4F);
    }

    public static void purpleFire(LivingEntityPatch<?> patch) {
        KLNewUlts.devastate(patch, Theme.PURPLE, 10, 3.0F, 12, false);
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 f = KLEffects.forward(e);
        Vec3 a = e.position().add(f.scale(1.6)).add(0, 1.6, 0);
        Vec3 b = focus(e).add(0, 1, 0);
        f = b.subtract(a).normalize();
        fx(level, SUN, a, b, 3.0F, 0.5F, Theme.PURPLE, 26);
        fx(level, STREAK, a, b, 2.4F, 0, Theme.PURPLE, 30);
        fx(level, FLASH, a, UP, 0.9F, 0, Theme.PURPLE, 0);
        fx(level, SHAKE, a, UP, 3.5F, 0, Theme.PURPLE, 0);
        float dmg = KLEffects.baseDamage(e) * 4.5F;
        for (LivingEntity t : enemies(e, a.add(f.scale(30)), 32)) {
            Vec3 p = t.position().add(0, t.getBbHeight() * 0.5, 0);
            double d = Mth.clamp(p.subtract(a).dot(f), 0, 60);
            if (p.distanceTo(a.add(f.scale(d))) < 5.0) {
                KLEffects.hurt(e, t, dmg);
                t.setDeltaMovement(f.x * 2.2, 0.6, f.z * 2.2);
                t.hurtMarked = true;
            }
        }
        Vec3 end = b;
        fx(level, DOME, end, UP, 16.0F, 0, Theme.PURPLE, 26);
        fx(level, RING, end.add(0, 0.2, 0), UP, 22.0F, 0, Theme.PURPLE, 22);
        play(level, a, SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 0.6F);
        play(level, end, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.6F);
    }

    // ================================================================== ATOMIC (own version, used without God Wand)
    public static void atomicCharge(LivingEntityPatch<?> patch, int stage) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 core = e.position().add(0, 9, 0);
        if (stage == 0) {
            fx(level, TINT, e.position(), UP, 0.3F, 0, NIGHT, 380);
            fx(level, AURA, e.position(), UP, 1.6F, 0, Theme.ATOMIC, 380);
            fx(level, PILLAR, e.position(), UP, 9.0F, 0.7F, Theme.ATOMIC, 380);
        }
        fx(level, SUN, core, Vec3.ZERO, 1.0F + stage * 0.45F, 0, Theme.ATOMIC, 42);
        fx(level, RING, core, UP, 6.0F + stage, 0, Theme.ATOMIC, 20);
        fx(level, SHAKE, core, UP, 0.3F + stage * 0.12F, 0, Theme.ATOMIC, 0);
        play(level, core, SoundEvents.BEACON_AMBIENT, 2.5F, 0.5F + stage * 0.12F);
    }

    public static void atomicDetonate(LivingEntityPatch<?> patch) {
        KLNewUlts.devastate(patch, Theme.ATOMIC, 13, 3.0F, 0, true);
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 z = e.position();
        fx(level, TINT, z, UP, 0.95F, 0, WHITE, 6);
        fx(level, DOME, z, UP, 42.0F, 0, Theme.ATOMIC, 50);
        fx(level, DOME, z, UP, 24.0F, 0, FIRE, 36);
        fx(level, PILLAR, z, UP, 140.0F, 10.0F, Theme.ATOMIC, 70);
        fx(level, RING, z.add(0, 0.3, 0), UP, 60.0F, 0, Theme.ATOMIC, 40);
        fx(level, RING, z.add(0, 18, 0), UP, 26.0F, 0, FIRE, 30);
        fx(level, SPARKS, z.add(0, 2, 0), UP, 160, 2.2F, Theme.ATOMIC, 30);
        fx(level, SHAKE, z, UP, 5.0F, 0, Theme.ATOMIC, 0);
        fx(level, TINT, z, UP, 0.4F, 0, FIRE, 80);
        blast(e, z, 26, 5.0F, 2.2);
        play(level, z, SoundEvents.GENERIC_EXPLODE.value(), 6.0F, 0.3F);
        play(level, z, SoundEvents.DRAGON_FIREBALL_EXPLODE, 6.0F, 0.4F);
        play(level, z, SoundEvents.TRIDENT_THUNDER.value(), 6.0F, 0.5F);
    }

    // ================================================================== FROST: Era Glacial
    public static void frostStart(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, TINT, e.position(), UP, 0.3F, 0, Theme.FROST, 190);
        fx(level, AURA, e.position(), UP, 1.5F, 0, Theme.FROST, 150);
        fx(level, RING, e.position().add(0, 0.1, 0), UP, 12.0F, 0, Theme.FROST, 30);
        play(level, e.position(), SoundEvents.POWDER_SNOW_STEP, 3.0F, 0.5F);
        fx(level, MIST, focus(e), UP, 17.0F, 3.5F, Theme.FROST, 160);
        play(level, e.position(), SoundEvents.BEACON_ACTIVATE, 2.0F, 1.6F);
    }

    public static void frostSpike(LivingEntityPatch<?> patch, int i) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = focus(e);
        double r = 11.0 - i * 0.9;
        for (int k = 0; k < 6; k++) {
            double a = k * Math.PI / 3 + i * 0.45;
            Vec3 at = ground(level, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
            fx(level, PILLAR, at.add(0, -1, 0), UP, 4.0F + i * 0.5F, 0.6F, Theme.FROST, 16);
            KLTerrain.spike(level, at, 2 + i / 3, net.minecraft.world.level.block.Blocks.PACKED_ICE.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.BLUE_ICE.defaultBlockState());
        }
        for (LivingEntity t : enemies(e, c, r + 1.5)) {
            KLEffects.hurt(e, t, KLEffects.baseDamage(e) * 0.25F);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4));
            t.setTicksFrozen(Math.max(t.getTicksFrozen(), 200));
        }
        play(level, c, SoundEvents.GLASS_BREAK, 2.0F, 0.5F + i * 0.08F);
    }

    public static void frostEnd(LivingEntityPatch<?> patch) {
        KLNewUlts.devastate(patch, Theme.FROST, 9, 3.0F, 0, false);
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = focus(e);
        fx(level, PILLAR, c.add(0, -1, 0), UP, 30.0F, 3.5F, Theme.FROST, 50);
        fx(level, DOME, c, UP, 14.0F, 0, Theme.FROST, 30);
        fx(level, SPARKS, c.add(0, 2, 0), UP, 120, 1.4F, Theme.FROST, 30);
        fx(level, SHATTER, c, UP, 1.0F, 0, Theme.FROST, 40);
        fx(level, FLASH, c, UP, 0.6F, 0, Theme.FROST, 0);
        fx(level, SHAKE, c, UP, 2.5F, 0, Theme.FROST, 0);
        for (LivingEntity t : enemies(e, c, 14)) {
            KLEffects.hurt(e, t, KLEffects.baseDamage(e) * 4.0F);
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 9));
            t.setTicksFrozen(Math.max(t.getTicksFrozen(), 400));
        }
        play(level, c, SoundEvents.GLASS_BREAK, 4.0F, 0.3F);
        play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.8F);
    }

    // ================================================================== INFERNO: Chuva de Meteoros
    public static void infernoStart(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        fx(level, TINT, e.position(), UP, 0.35F, 0, FIRE, 190);
        fx(level, AURA, e.position(), UP, 1.6F, 0, Theme.INFERNO, 150);
        fx(level, PILLAR, e.position(), UP, 18.0F, 1.2F, Theme.INFERNO, 40);
        play(level, e.position(), SoundEvents.BLAZE_AMBIENT, 3.0F, 0.5F);
        fx(level, MIST, focus(e), UP, 18.0F, 3.0F, Theme.INFERNO, 150);
    }

    public static void meteor(LivingEntityPatch<?> patch, int i) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = focus(e);
        double a = i * 2.39996;
        double r = 2.0 + (i * 1.7) % 7.0;
        Vec3 at = ground(level, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
        Vec3 sky = at.add(-12 + (i % 3) * 6, 40, -10);
        fx(level, MOON, sky, at, 1.4F, 0.9F, Theme.INFERNO, 10);
        KLPowers.later(level, 9, () -> {
            fx(level, DOME, at, UP, 5.0F, 0, Theme.INFERNO, 18);
            fx(level, SPARKS, at.add(0, 1, 0), UP, 40, 1.0F, Theme.INFERNO, 18);
            fx(level, SHAKE, at, UP, 0.8F, 0, Theme.INFERNO, 0);
            for (LivingEntity t : enemies(e, at, 4.5)) {
                KLEffects.hurt(e, t, KLEffects.baseDamage(e) * 0.9F);
                t.igniteForSeconds(8);
            }
            play(level, at, SoundEvents.GENERIC_EXPLODE.value(), 2.0F, 0.9F);
        });
    }

    public static void infernoEnd(LivingEntityPatch<?> patch) {
        KLNewUlts.devastate(patch, Theme.INFERNO, 10, 3.0F, 14, false);
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = focus(e);
        Vec3 sky = c.add(-20, 60, -14);
        fx(level, MOON, sky, c, 5.0F, 0.95F, Theme.INFERNO, 15);
        KLPowers.later(level, 14, () -> {
            fx(level, TINT, c, UP, 0.9F, 0, FIRE, 8);
            fx(level, DOME, c, UP, 18.0F, 0, Theme.INFERNO, 36);
            fx(level, PILLAR, c, UP, 60.0F, 6.0F, Theme.INFERNO, 40);
            fx(level, RING, c.add(0, 0.3, 0), UP, 24.0F, 0, Theme.INFERNO, 26);
            fx(level, SPARKS, c.add(0, 2, 0), UP, 140, 2.0F, Theme.INFERNO, 30);
            fx(level, SHAKE, c, UP, 4.0F, 0, Theme.INFERNO, 0);
            for (LivingEntity t : enemies(e, c, 16)) {
                KLEffects.hurt(e, t, KLEffects.baseDamage(e) * 4.5F);
                t.igniteForSeconds(12);
            }
            play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 5.0F, 0.4F);
            play(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 4.0F, 0.5F);
        });
    }

    // ================================================================== SILENT GATE (own version, used without God Wand)
    private static Vec3 gatePos(Vec3 c, int k) {
        double a = k * Math.PI / 4;
        return c.add(Math.cos(a) * 9, 6 + (k % 2) * 3, Math.sin(a) * 9);
    }

    public static void silentOpen(LivingEntityPatch<?> patch) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = focus(e);
        fx(level, TINT, e.position(), UP, 0.45F, 0, NIGHT, 190);
        for (int k = 0; k < 8; k++) {
            Vec3 g = gatePos(c, k);
            fx(level, GATE, g, c.subtract(g), 2.2F, 0, Theme.SILENT, 150);
        }
        fx(level, RING, c.add(0, 0.2, 0), UP, 10.0F, 0, Theme.SILENT, 30);
        play(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 4.0F, 0.4F);
        play(level, c, SoundEvents.BEACON_ACTIVATE, 3.0F, 0.7F);
    }

    public static void silentVolley(LivingEntityPatch<?> patch, int i) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = focus(e);
        Vec3 g = gatePos(c, i * 3);
        Vec3 at = c.add(Math.sin(i * 1.3) * 1.2, 0, Math.cos(i * 1.7) * 1.2);
        fx(level, STREAK, g, at, 0.15F, 0, Theme.SILENT, 6);
        fx(level, HIT, at, at.subtract(g), 0.9F, 0, Theme.SILENT, 6);
        for (LivingEntity t : enemies(e, at, 2.5)) {
            KLEffects.hurt(e, t, KLEffects.baseDamage(e) * 0.35F);
        }
        play(level, at, SoundEvents.TRIDENT_HIT, 1.2F, 1.0F + (i % 4) * 0.15F);
    }

    public static void silentEnd(LivingEntityPatch<?> patch) {
        KLNewUlts.devastate(patch, Theme.SILENT, 8, 3.0F, 0, false);
        LivingEntity e = patch.getOriginal();
        ServerLevel level = server(e);
        if (level == null) {
            return;
        }
        Vec3 c = focus(e);
        fx(level, GATE, c.add(0, 18, 0), new Vec3(0, -1, 0), 8.0F, 0, Theme.SILENT, 40);
        fx(level, PILLAR, c, UP, 40.0F, 2.5F, Theme.SILENT, 40);
        fx(level, CUT_X, c.add(0, 1, 0), KLEffects.forward(e), 6.0F, 0, Theme.SILENT, 24);
        fx(level, DOME, c, UP, 12.0F, 0, Theme.SILENT, 26);
        fx(level, FLASH, c, UP, 0.7F, 0, Theme.SILENT, 0);
        fx(level, SHAKE, c, UP, 3.0F, 0, Theme.SILENT, 0);
        for (LivingEntity t : enemies(e, c, 12)) {
            KLEffects.hurt(e, t, KLEffects.baseDamage(e) * 4.5F);
        }
        play(level, c, SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 0.8F);
        play(level, c, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.7F);
    }
}
