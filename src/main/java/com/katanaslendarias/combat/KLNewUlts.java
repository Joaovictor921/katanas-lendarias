package com.katanaslendarias.combat;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.item.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * One signature ultimate per katana that has no God Wand skill (and the own versions used without God Wand):
 * Typhoon, Tsunami, Gravitational Collapse, Earth Drill, Block Dominion, Titan Cannon, Eternal Night,
 * Wrath of the Forest and Dragon's Fury. Each has a start beat, a run of beats and a finale.
 */
public final class KLNewUlts {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Map<UUID, List<Integer>> DEBRIS = new HashMap<>();

    private KLNewUlts() {
    }

    // ------------------------------------------------------------------ helpers

    private static void fx(ServerLevel l, int kind, Vec3 pos, Vec3 vec, float a, float b, Theme t, int life) {
        KLUltimates.fx(l, kind, pos, vec, a, b, t, life);
    }

    private static void fxp(ServerLevel l, int kind, Vec3 pos, Vec3 vec, float a, float b, int palette, int life) {
        KLUltimates.fx(l, kind, pos, vec, a, b, palette, life);
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float v, float p) {
        KLUltimates.play(l, at, s, v, p);
    }

    private static float dmg(LivingEntity e, float mult) {
        return KLEffects.baseDamage(e) * mult;
    }

    private static List<LivingEntity> around(LivingEntity e, Vec3 c, double r) {
        return KLUltimates.enemies(e, c, r);
    }

    private static void push(LivingEntity x, Vec3 v) {
        x.setDeltaMovement(v);
        x.hurtMarked = true;
    }

    private static List<FallingBlockEntity> debrisNear(ServerLevel level, Vec3 c, double r) {
        return level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(c, c).inflate(r));
    }

    /** the moment an ultimate lands: crater by stars, realistic explosion, damage over the whole crater, wide shot of the film camera */
    static void cataclysm(ServerLevel level, LivingEntity e, Vec3 at, Theme t) {
        Vec3 c = KLUltimates.below(level, at);
        double r = KLTerrain.impactRadius(t);
        int tier = t.tier();
        KLTerrain.impact(level, c, t);
        fx(level, BLAST, c, UP, (float) (tier == 1 ? 8.5 : tier == 2 ? r * 1.15 : r), tier, t, 0);
        for (LivingEntity x : around(e, c, r * 1.25 + 2)) {
            double k = Math.min(1, x.position().distanceTo(c) / (r * 1.25 + 2));
            KLEffects.hurt(e, x, dmg(e, (float) ((tier + 2) * (1 - 0.6 * k))));
            Vec3 out = x.position().subtract(c);
            push(x, (out.lengthSqr() < 0.01 ? UP : out.normalize()).scale(0.8 + 0.6 * tier * (1 - k)).add(0, 0.5 + 0.2 * tier, 0));
        }
        UltSounds.impact(level, c, t);
        KLUltimates.filmImpact(e, c, (float) r, t);
    }

    // ------------------------------------------------------------------ dispatch

    public static void start(LivingEntityPatch<?> patch, Theme t) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = KLUltimates.server(e);
        if (level == null) {
            return;
        }
        Vec3 c = KLUltimates.focus(e);
        KLUltimates.withGodWand(patch, t, false);
        switch (t) {
            case WIND -> {
                fx(level, TINT, e.position(), UP, 0.25F, 0, t, 170);
                fx(level, AURA, e.position(), UP, 1.4F, 0, t, 140);
                fx(level, TORNADO, c, Vec3.ZERO, 46.0F, 15.0F, t, 136);
                sound(level, c, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 3.0F, 0.4F);
            }
            case TIDE -> {
                fx(level, TINT, e.position(), UP, 0.3F, 0, t, 170);
                fx(level, RING, e.position().add(0, 0.2, 0), UP, 8.0F, 0, t, 24);
                Vec3 dir = new Vec3(c.x - e.getX(), 0, c.z - e.getZ());
                dir = dir.lengthSqr() < 1.0E-4 ? KLEffects.forward(e) : dir.normalize();
                Vec3 from = KLUltimates.ground(level, e.getX() - dir.x * 4, e.getZ() - dir.z * 4);
                fx(level, WAVE, from, c.add(dir.scale(8)), 24.0F, 15.0F, t, 122);
                sound(level, e.position(), SoundEvents.CONDUIT_ACTIVATE, 3.0F, 0.6F);
                sound(level, e.position(), SoundEvents.ELDER_GUARDIAN_CURSE, 1.5F, 0.4F);
            }
            case GRAVITY -> {
                // up is down: the ground comes loose and hangs in the air until the finale
                fxp(level, TINT, e.position(), UP, 0.22F, 0, KLUltimates.NIGHT, 140);
                fx(level, UPHEAVAL, c, Vec3.ZERO, 19.0F, 17.0F, t, 122);
                fx(level, MIST, c, UP, 18.0F, 2.5F, t, 120);
                fx(level, SHAKE, c, UP, 2.5F, 0, t, 0);
            }
            case TERRA -> {
                fx(level, SHAKE, c, UP, 1.5F, 0, t, 0);
                fx(level, RING, c.add(0, 0.2, 0), UP, 10.0F, 0, t, 30);
                sound(level, c, SoundEvents.WARDEN_DIG, 3.0F, 0.5F);
                fx(level, MIST, c, UP, 16.0F, 5.0F, t, 130);
            }
            case DOMINION -> {
                List<Integer> ids = new ArrayList<>();
                for (FallingBlockEntity fb : KLTerrain.rip(level, e.position(), 9, 18)) {
                    ids.add(fb.getId());
                }
                DEBRIS.put(e.getUUID(), ids);
                fx(level, SPIRAL, e.position(), UP, 6.0F, 0, t, 110);
                sound(level, e.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 3.0F, 0.5F);
            }
            case TITAN -> {
                List<Integer> ids = new ArrayList<>();
                for (FallingBlockEntity fb : KLTerrain.rip(level, e.position(), 10, 14)) {
                    ids.add(fb.getId());
                }
                DEBRIS.put(e.getUUID(), ids);
                fx(level, SUN, e.position().add(0, 6, 0), Vec3.ZERO, 0.8F, 0, t, 20);
                sound(level, e.position(), SoundEvents.RAVAGER_ROAR, 3.0F, 0.5F);
            }
            case SHADOW -> {
                fxp(level, TINT, e.position(), UP, 0.75F, 0, KLUltimates.BLACK, 160);
                e.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 160, 0, false, false));
                if (e instanceof net.minecraft.server.level.ServerPlayer sp) {
                    Veil.hide(sp, 160);
                }
                sound(level, e.position(), SoundEvents.WARDEN_EMERGE, 3.0F, 1.2F);
                fx(level, MIST, c, UP, 16.0F, 5.0F, t, 140);
            }
            case NATURE -> {
                fx(level, TINT, e.position(), UP, 0.25F, 0, t, 170);
                for (int k = 0; k < 16; k++) {
                    double a = k * Math.PI / 8;
                    Vec3 at = KLUltimates.ground(level, c.x + Math.cos(a) * 12, c.z + Math.sin(a) * 12);
                    fx(level, PILLAR, at.add(0, -1, 0), UP, 6.0F, 0.6F, t, 30);
                }
                sound(level, c, SoundEvents.ROOTED_DIRT_BREAK, 3.0F, 0.5F);
                fx(level, MIST, c, UP, 16.0F, 3.5F, t, 130);
            }
            case CRYSTAL -> {
                fx(level, TINT, e.position(), UP, 0.25F, 0, t, 170);
                fx(level, RING, c.add(0, 0.2, 0), UP, 12.0F, 0, t, 30);
                sound(level, c, SoundEvents.AMETHYST_BLOCK_RESONATE, 4.0F, 0.5F);
                fx(level, MIST, c, UP, 14.0F, 3.0F, t, 130);
            }
            case VENOM -> {
                fx(level, TINT, e.position(), UP, 0.3F, 0, t, 170);
                fx(level, MIST, c, UP, 15.0F, 3.5F, t, 150);
                fx(level, HYDRA, c, UP, 0, 0, t, 136);
                sound(level, c, SoundEvents.SLIME_SQUISH, 3.0F, 0.4F);
            }
            case LUNAR -> {
                fxp(level, TINT, e.position(), UP, 0.12F, 0, KLUltimates.NIGHT, 100);
                // the moon itself falls from the sky onto the target (reaches it at the finale)
                fx(level, MOON, c.add(60, 230, -40), c.add(0, 10, 0), 24.0F, 0.99F, t, 103);
                sound(level, e.position(), com.katanaslendarias.registry.KLSounds.MOON_RISE.get(), 6.0F, 1.0F);
                sound(level, c, SoundEvents.BEACON_ACTIVATE, 4.0F, 0.4F);
            }
            case DRAGON -> {
                fxp(level, TINT, e.position(), UP, 0.35F, 0, KLUltimates.FIRE, 190);
                fx(level, AURA, e.position(), UP, 1.6F, 0, t, 170);
                KLDragon.summon(level, e, c, 200);
                fx(level, MIST, c, UP, 22.0F, 4.0F, t, 170);
                sound(level, e.position(), SoundEvents.ENDER_DRAGON_GROWL, 4.0F, 0.8F);
            }
            default -> {
            }
        }
    }

    public static void beat(LivingEntityPatch<?> patch, Theme t, int i) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = KLUltimates.server(e);
        if (level == null) {
            return;
        }
        Vec3 c = KLUltimates.focus(e);
        switch (t) {
            case WIND -> windBeat(level, e, c, i);
            case TIDE -> tideBeat(level, e, c, i);
            case GRAVITY -> gravityBeat(level, e, c, i);
            case TERRA -> terraBeat(level, e, c, i);
            case DOMINION -> dominionBeat(level, e, c, i);
            case TITAN -> titanBeat(level, e, c, i);
            case SHADOW -> shadowBeat(level, e, c, i);
            case NATURE -> natureBeat(level, e, c, i);
            case DRAGON -> dragonBeat(level, e, c, i);
            case CRYSTAL -> crystalBeat(level, e, c, i);
            case VENOM -> venomBeat(level, e, c, i);
            case LUNAR -> lunarBeat(level, e, c, i);
            default -> {
            }
        }
    }

    public static void finale(LivingEntityPatch<?> patch, Theme t) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = KLUltimates.server(e);
        if (level == null) {
            return;
        }
        Vec3 c = KLUltimates.focus(e);
        KLUltimates.withGodWand(patch, t, true);
        switch (t) {
            case WIND -> windEnd(level, e, c);
            case TIDE -> tideEnd(level, e, c);
            case GRAVITY -> gravityEnd(level, e, c);
            case TERRA -> terraEnd(level, e, c);
            case DOMINION -> dominionEnd(level, e, c);
            case TITAN -> titanEnd(level, e, c);
            case SHADOW -> shadowEnd(level, e, c);
            case NATURE -> natureEnd(level, e, c);
            case DRAGON -> dragonEnd(level, e, c);
            case CRYSTAL -> crystalEnd(level, e, c);
            case VENOM -> venomEnd(level, e, c);
            case LUNAR -> lunarEnd(level, e, c);
            default -> {
            }
        }
    }

    // ================================================================== Typhoon (wind)
    private static void windBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        KLTerrain.rip(level, c, 12, 6);
        for (FallingBlockEntity fb : debrisNear(level, c, 22)) {
            Vec3 to = new Vec3(c.x - fb.getX(), 0, c.z - fb.getZ());
            double dist = Math.max(1.0, to.length());
            Vec3 swirl = new Vec3(-to.z, 0, to.x).normalize().scale(1.1).add(to.normalize().scale(dist > 6 ? 0.45 : -0.1));
            fb.setNoGravity(true);
            push2(fb, new Vec3(swirl.x, fb.getY() - c.y > 40 ? -0.2 : 0.55, swirl.z));
        }
        for (LivingEntity x : around(e, c, 22)) {
            Vec3 to = new Vec3(c.x - x.getX(), 0, c.z - x.getZ());
            Vec3 swirl = new Vec3(-to.z, 0, to.x).normalize().scale(1.0).add(to.normalize().scale(0.5));
            push(x, new Vec3(swirl.x, x.getY() - c.y > 25 ? 0.0 : 0.85, swirl.z));
            KLEffects.hurt(e, x, dmg(e, 0.45F));
        }
        sound(level, c, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 2.0F, 0.5F + i * 0.06F);
    }

    private static void push2(Entity x, Vec3 v) {
        x.setDeltaMovement(v);
        x.hurtMarked = true;
    }

    private static void windEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        for (FallingBlockEntity fb : debrisNear(level, c, 24)) {
            fb.setNoGravity(false);
            push2(fb, new Vec3(fb.getX() - c.x, -1.5, fb.getZ() - c.z).normalize().scale(1.8));
        }
        fx(level, DOME, c, UP, 14.0F, 0, Theme.WIND, 26);
        fx(level, RING, c.add(0, 0.3, 0), UP, 22.0F, 0, Theme.WIND, 24);
        fx(level, SHAKE, c, UP, 3.0F, 0, Theme.WIND, 0);
        cataclysm(level, e, c, Theme.WIND);
        for (LivingEntity x : around(e, c, 16)) {
            KLEffects.hurt(e, x, dmg(e, 4.0F));
            Vec3 out = x.position().subtract(c).normalize().scale(2.6);
            push(x, new Vec3(out.x, -1.2, out.z));
        }
        sound(level, c, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 5.0F, 0.3F);
        sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.7F);
    }

    // ================================================================== Tsunami (tide)
    private static void tideBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        if (i == 8) {
            // whirlpool at the target
            fx(level, SPIRAL, c, UP, 7.0F, 0, Theme.TIDE, 20);
            for (int k = 0; k < 4; k++) {
                KLPowers.later(level, k * 3, () -> {
                    for (LivingEntity x : around(e, c, 12)) {
                        Vec3 to = c.subtract(x.position());
                        Vec3 swirl = new Vec3(-to.z, 0, to.x).normalize().scale(0.6).add(to.normalize().scale(0.5));
                        push(x, new Vec3(swirl.x, -0.2, swirl.z));
                    }
                });
            }
            sound(level, c, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, 3.0F, 0.5F);
            return;
        }
        Vec3 from = e.position();
        Vec3 dir = new Vec3(c.x - from.x, 0, c.z - from.z);
        double len = Math.max(4.0, dir.length());
        dir = dir.normalize();
        Vec3 w = KLUltimates.ground(level, from.x + dir.x * len * (i + 1) / 8.0, from.z + dir.z * len * (i + 1) / 8.0);
        fx(level, SLASH, w.add(0, 2, 0), dir, 7.0F, 0, Theme.TIDE, 12);
        fx(level, SPARKS, w.add(0, 1, 0), UP, 40, 1.0F, Theme.TIDE, 14);
        fx(level, RING, w.add(0, 0.3, 0), UP, 5.0F, 0, Theme.TIDE, 12);
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        KLTerrain.trench(level, w.add(side.scale(-4)), w.add(side.scale(4)), 1.8, Theme.TIDE);
        for (LivingEntity x : around(e, w, 5)) {
            KLEffects.hurt(e, x, dmg(e, 0.5F));
            x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
            push(x, new Vec3(dir.x * 1.2, 0.5, dir.z * 1.2));
        }
        sound(level, w, SoundEvents.GENERIC_SPLASH, 2.5F, 0.6F);
    }

    private static void tideEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        fx(level, PILLAR, c, UP, 34.0F, 3.5F, Theme.TIDE, 40);
        fx(level, DOME, c, UP, 12.0F, 0, Theme.TIDE, 26);
        fx(level, SPARKS, c.add(0, 4, 0), UP, 150, 2.0F, Theme.TIDE, 30);
        fx(level, SHAKE, c, UP, 3.0F, 0, Theme.TIDE, 0);
        cataclysm(level, e, c, Theme.TIDE);
        for (LivingEntity x : around(e, c, 13)) {
            KLEffects.hurt(e, x, dmg(e, 4.2F));
            push(x, new Vec3(0, 2.2, 0));
        }
        KLPowers.later(level, 22, () -> {
            fx(level, RING, c.add(0, 0.3, 0), UP, 18.0F, 0, Theme.TIDE, 20);
            for (LivingEntity x : around(e, c, 16)) {
                KLEffects.hurt(e, x, dmg(e, 1.2F));
            }
            sound(level, c, SoundEvents.GENERIC_SPLASH, 4.0F, 0.4F);
        });
        sound(level, c, SoundEvents.TRIDENT_THUNDER.value(), 4.0F, 0.6F);
        sound(level, c, SoundEvents.GENERIC_SPLASH, 4.0F, 0.5F);
    }

    // ================================================================== Inverted Gravity
    private static void gravityBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        boolean rising = i < 6;
        fx(level, RING, c.add(0, 0.3 + i * 1.7, 0), UP, 15.0F - i * 0.7F, 0, Theme.GRAVITY, 16);
        fx(level, SHAKE, c, UP, 0.5F, 0, Theme.GRAVITY, 0);
        if (rising) {
            KLTerrain.rip(level, c, 14, 5);
        }
        for (FallingBlockEntity fb : debrisNear(level, c, 24)) {
            fb.setNoGravity(true);
            push2(fb, rising ? new Vec3(0, 0.22 + (fb.getId() % 5) * 0.05, 0) : Vec3.ZERO);
        }
        for (LivingEntity x : around(e, c, 19)) {
            x.setNoGravity(false);
            x.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 14, rising ? 9 : 0, false, false));
            push(x, new Vec3(0, rising ? 0.45 : 0.02, 0));
            KLEffects.hurt(e, x, dmg(e, 0.2F));
        }
    }

    private static void gravityEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        // a hundred times down
        for (FallingBlockEntity fb : debrisNear(level, c, 34)) {
            fb.setNoGravity(false);
            push2(fb, new Vec3(0, -3.2, 0));
        }
        for (LivingEntity x : around(e, c.add(0, 8, 0), 24)) {
            x.removeEffect(MobEffects.LEVITATION);
            push(x, new Vec3(0, -4.5, 0));
        }
        fx(level, RING, c.add(0, 18, 0), UP, 16.0F, 0, Theme.GRAVITY, 8);
        KLPowers.later(level, 4, () -> {
            fxp(level, FLASH, c, UP, 0.6F, 0, KLUltimates.WHITE, 0);
            fx(level, SHAKE, c, UP, 6.0F, 0, Theme.GRAVITY, 0);
            cataclysm(level, e, c, Theme.GRAVITY);
            for (LivingEntity x : around(e, c, 20)) {
                KLEffects.hurt(e, x, dmg(e, 5.0F));
            }
        });
    }

    // ================================================================== Earth Drill
    private static void terraBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        for (int k = 0; k < 3; k++) {
            double a = i * 0.9 + k * Math.PI * 2 / 3;
            Vec3 at = c.add(Math.cos(a) * 2.5, -1, Math.sin(a) * 2.5);
            fx(level, PILLAR, at, UP, 7.0F, 0.9F, Theme.TERRA, 10);
        }
        KLTerrain.crater(level, c.add(0, -i * 1.2, 0), 3.2, Theme.TERRA);
        fx(level, SHAKE, c, UP, 1.2F, 0, Theme.TERRA, 0);
        for (LivingEntity x : around(e, c, 8)) {
            Vec3 in = c.subtract(x.position()).normalize().scale(0.45);
            push(x, new Vec3(in.x, -0.4, in.z));
            KLEffects.hurt(e, x, dmg(e, 0.35F));
        }
        sound(level, c, SoundEvents.DRIPSTONE_BLOCK_BREAK, 2.5F, 0.4F);
    }

    private static void terraEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        cataclysm(level, e, c, Theme.TERRA);
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI / 5;
            Vec3 at = KLUltimates.ground(level, c.x + Math.cos(a) * 7, c.z + Math.sin(a) * 7);
            fx(level, PILLAR, at.add(0, -1, 0), UP, 14.0F, 1.6F, Theme.TERRA, 26);
        }
        fx(level, DOME, c, UP, 12.0F, 0, Theme.TERRA, 24);
        fx(level, SHAKE, c, UP, 4.5F, 0, Theme.TERRA, 0);
        for (LivingEntity x : around(e, c, 14)) {
            KLEffects.hurt(e, x, dmg(e, 4.8F));
            push(x, new Vec3(0, 1.8, 0));
        }
        sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 4.0F, 0.4F);
        sound(level, c, SoundEvents.MACE_SMASH_GROUND_HEAVY, 4.0F, 0.5F);
    }

    // ================================================================== Block Dominion (own)
    private static List<FallingBlockEntity> debris(ServerLevel level, LivingEntity e) {
        List<FallingBlockEntity> out = new ArrayList<>();
        for (int id : DEBRIS.getOrDefault(e.getUUID(), List.of())) {
            if (level.getEntity(id) instanceof FallingBlockEntity fb && fb.isAlive()) {
                out.add(fb);
            }
        }
        return out;
    }

    private static void dominionBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        List<FallingBlockEntity> blocks = debris(level, e);
        if (i < 6) {
            for (int k = 0; k < blocks.size(); k++) {
                double a = k * Math.PI * 2 / Math.max(1, blocks.size()) + i * 0.5;
                Vec3 slot = e.position().add(Math.cos(a) * 4.5, 3.0 + (k % 3) * 1.2, Math.sin(a) * 4.5);
                FallingBlockEntity fb = blocks.get(k);
                fb.setNoGravity(true);
                push2(fb, slot.subtract(fb.position()).scale(0.25));
            }
            sound(level, e.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.5F, 0.8F + i * 0.1F);
            return;
        }
        // fire two or three blocks per beat at the target
        int shots = Math.min(blocks.size(), 3);
        for (int k = 0; k < shots; k++) {
            FallingBlockEntity fb = blocks.get(k);
            Vec3 to = c.add((k - 1) * 1.2, 0.5, 0);
            Vec3 v = to.subtract(fb.position());
            double dist = v.length();
            fb.setNoGravity(true);
            push2(fb, v.normalize().scale(2.4));
            fx(level, STREAK, fb.position(), to, 0.25F, 0, Theme.DOMINION, 6);
            int travel = Math.max(2, (int) Math.ceil(dist / 2.4));
            KLPowers.later(level, travel, () -> {
                if (fb.isAlive()) {
                    fb.discard();
                }
                fx(level, DOME, to, UP, 2.6F, 0, Theme.DOMINION, 10);
                KLTerrain.crater(level, to, 2.2, Theme.DOMINION);
                for (LivingEntity x : around(e, to, 3)) {
                    KLEffects.hurt(e, x, dmg(e, 0.8F));
                }
                sound(level, to, SoundEvents.STONE_BREAK, 2.0F, 0.5F);
            });
            DEBRIS.getOrDefault(e.getUUID(), new ArrayList<>()).remove((Integer) fb.getId());
        }
    }

    private static void dominionEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        for (FallingBlockEntity fb : debris(level, e)) {
            fb.discard();
        }
        DEBRIS.remove(e.getUUID());
        Vec3 sky = c.add(0, 22, 0);
        fx(level, SUN, sky, c, 3.0F, 0.9F, Theme.DOMINION, 10);
        KLPowers.later(level, 9, () -> {
            fx(level, DOME, c, UP, 11.0F, 0, Theme.DOMINION, 24);
            fx(level, SHAKE, c, UP, 3.5F, 0, Theme.DOMINION, 0);
            cataclysm(level, e, c, Theme.DOMINION);
            for (LivingEntity x : around(e, c, 12)) {
                KLEffects.hurt(e, x, dmg(e, 4.5F));
                push(x, x.position().subtract(c).normalize().scale(1.6).add(0, 0.8, 0));
            }
            sound(level, c, SoundEvents.ANVIL_LAND, 3.0F, 0.4F);
            sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.6F);
        });
    }

    // ================================================================== Titan Cannon (own)
    private static void titanBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        Vec3 core = e.position().add(0, 6, 0);
        fx(level, MOON, core, Vec3.ZERO, 0.9F + i * 0.3F, 0, Theme.TITAN, 12);
        for (FallingBlockEntity fb : debris(level, e)) {
            fb.setNoGravity(true);
            Vec3 v = core.subtract(fb.position());
            if (v.length() < 1.2) {
                fb.discard();
            } else {
                push2(fb, v.normalize().scale(0.7));
            }
        }
        fx(level, SHAKE, e.position(), UP, 0.4F + i * 0.1F, 0, Theme.TITAN, 0);
        sound(level, core, SoundEvents.GRINDSTONE_USE, 1.5F, 0.4F + i * 0.05F);
    }

    private static void titanEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        for (FallingBlockEntity fb : debris(level, e)) {
            fb.discard();
        }
        DEBRIS.remove(e.getUUID());
        Vec3 core = e.position().add(0, 6, 0);
        fx(level, MOON, core, c, 4.0F, 0.85F, Theme.TITAN, Math.max(4, (int) (core.distanceTo(c) / 4.0)) + 3);
        fx(level, STREAK, core, c, 2.6F, 0, Theme.TITAN, 14);
        KLTerrain.trench(level, e.position().add(KLEffects.forward(e).scale(3)), c, 2.5, Theme.TITAN);
        int travel = Math.max(3, (int) (core.distanceTo(c) / 4.0));
        KLPowers.later(level, travel, () -> {
            fx(level, DOME, c, UP, 15.0F, 0, Theme.TITAN, 28);
            fx(level, SHAKE, c, UP, 5.0F, 0, Theme.TITAN, 0);
            fx(level, SPARKS, c.add(0, 2, 0), UP, 160, 2.2F, Theme.TITAN, 30);
            cataclysm(level, e, c, Theme.TITAN);
            for (LivingEntity x : around(e, c, 15)) {
                KLEffects.hurt(e, x, dmg(e, 5.5F));
                push(x, x.position().subtract(c).normalize().scale(2.5).add(0, 1.0, 0));
            }
            sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 5.0F, 0.3F);
        });
        sound(level, core, SoundEvents.FIREWORK_ROCKET_BLAST_FAR, 4.0F, 0.3F);
    }

    // ================================================================== Eternal Night (shadow)
    private static void shadowBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        double a = i * 2.39996;
        Vec3 clone = c.add(Math.cos(a) * 3.5, 1.0 + (i % 3) * 0.6, Math.sin(a) * 3.5);
        Vec3 hit = c.add(0, 1, 0);
        fx(level, STREAK, clone, hit.add(hit.subtract(clone)), 0.4F, 0, Theme.SHADOW, 6);
        fx(level, CUT_X, hit, hit.subtract(clone), 1.6F, 0, Theme.SHADOW, 8);
        for (LivingEntity x : around(e, c, 4)) {
            KLEffects.hurt(e, x, dmg(e, 0.45F));
            x.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
            x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
        }
        sound(level, hit, SoundEvents.PLAYER_ATTACK_SWEEP, 1.6F, 0.6F + (i % 4) * 0.1F);
    }

    private static void shadowEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        for (int ring = 0; ring < 3; ring++) {
            final int rr = ring;
            KLPowers.later(level, ring * 4, () -> {
                for (int k = 0; k < 8 + rr * 4; k++) {
                    double a = k * Math.PI * 2 / (8 + rr * 4);
                    Vec3 at = KLUltimates.ground(level, c.x + Math.cos(a) * (2 + rr * 3), c.z + Math.sin(a) * (2 + rr * 3));
                    fx(level, PILLAR, at.add(0, -1, 0), UP, 9.0F - rr, 0.8F, Theme.SHADOW, 20);
                }
                sound(level, c, SoundEvents.WARDEN_ATTACK_IMPACT, 3.0F, 0.6F);
            });
        }
        fx(level, DOME, c, UP, 10.0F, 0, Theme.SHADOW, 24);
        fx(level, SHAKE, c, UP, 3.0F, 0, Theme.SHADOW, 0);
        cataclysm(level, e, c, Theme.SHADOW);
        for (LivingEntity x : around(e, c, 12)) {
            KLEffects.hurt(e, x, dmg(e, 4.8F));
            x.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
            push(x, new Vec3(0, 1.4, 0));
        }
        e.removeEffect(MobEffects.INVISIBILITY);
        Veil.show(e);
        sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 0.5F);
    }

    // ================================================================== Wrath of the Forest (nature)
    private static void natureBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        double r = 12.0 - i * 1.1;
        for (int k = 0; k < 12; k++) {
            double a = k * Math.PI / 6 + i * 0.2;
            Vec3 at = KLUltimates.ground(level, c.x + Math.cos(a) * r, c.z + Math.sin(a) * r);
            fx(level, PILLAR, at.add(0, -1, 0), UP, 3.5F + i * 0.3F, 0.5F, Theme.NATURE, 14);
        }
        for (LivingEntity x : around(e, c, r + 1.5)) {
            KLEffects.hurt(e, x, dmg(e, 0.3F));
            x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 6));
            x.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
            push(x, c.subtract(x.position()).normalize().scale(0.35));
        }
        sound(level, c, SoundEvents.ROOTED_DIRT_BREAK, 2.5F, 0.5F + i * 0.05F);
    }

    private static void natureEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        fx(level, PILLAR, c.add(0, -1, 0), UP, 24.0F, 2.5F, Theme.NATURE, 30);
        fx(level, DOME, c, UP, 11.0F, 0, Theme.NATURE, 24);
        fx(level, SHAKE, c, UP, 3.0F, 0, Theme.NATURE, 0);
        cataclysm(level, e, c, Theme.NATURE);
        growTree(level, BlockPos.containing(c));
        for (LivingEntity x : around(e, c, 12)) {
            KLEffects.hurt(e, x, dmg(e, 4.6F));
            x.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 2));
            push(x, new Vec3(0, 1.6, 0));
        }
        e.heal(10.0F);
        sound(level, c, SoundEvents.AZALEA_LEAVES_PLACE, 4.0F, 0.4F);
        sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.6F);
    }

    /** a giant tree bursts out of the ground where the ultimate lands (only into air) */
    private static void growTree(ServerLevel level, BlockPos base) {
        if (!KLTerrain.enabled(level)) {
            return;
        }
        int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, base.getX(), base.getZ());
        BlockPos root = new BlockPos(base.getX(), top, base.getZ());
        int height = 12;
        for (int y = 0; y < height; y++) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    BlockPos p = root.offset(dx, y, dz);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.JUNGLE_LOG.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        BlockPos crown = root.above(height);
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    if (dx * dx + dy * dy * 2 + dz * dz > 26) {
                        continue;
                    }
                    BlockPos p = crown.offset(dx, dy, dz);
                    if (level.getBlockState(p).isAir()) {
                        level.setBlock(p, Blocks.AZALEA_LEAVES.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    // ================================================================== Dragon's Fury
    private static void dragonBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        if (i % 2 == 0) {
            // the dragon spits a fireball at the target
            Vec3 mouth = KLDragon.mouth(level, e);
            if (mouth == null) {
                mouth = c.add(0, 16, 0);
            }
            Vec3 hit = c.add(Math.sin(i * 1.7) * 3.5, 0, Math.cos(i * 1.3) * 3.5);
            hit = KLUltimates.ground(level, hit.x, hit.z);
            final Vec3 at = hit;
            int travel = Math.max(3, (int) (mouth.distanceTo(at) / 2.2));
            fx(level, SUN, mouth, at, 1.4F, 2.2F, Theme.DRAGON, travel + 2);
            fx(level, STREAK, mouth, at, 0.8F, 0, Theme.DRAGON, travel + 2);
            sound(level, mouth, SoundEvents.ENDER_DRAGON_SHOOT, 3.0F, 0.8F);
            KLPowers.later(level, travel, () -> {
                fx(level, DOME, at, UP, 5.5F, 0, Theme.DRAGON, 16);
                fx(level, SPARKS, at.add(0, 1, 0), UP, 50, 1.2F, Theme.DRAGON, 18);
                fx(level, SHAKE, at, UP, 1.6F, 0, Theme.DRAGON, 0);
                KLTerrain.crater(level, at, 3.5, Theme.DRAGON);
                for (LivingEntity x : around(e, at, 5.5)) {
                    KLEffects.hurt(e, x, dmg(e, 1.3F));
                    x.igniteForSeconds(10);
                }
                sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.7F);
            });
        }
    }

    private static void dragonEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        Vec3 mouth = KLDragon.mouth(level, e);
        Vec3 sky = mouth != null ? mouth : c.add(0, 30, -6);
        fx(level, STREAK, sky, c, 4.0F, 0, Theme.DRAGON, 24);
        fx(level, SUN, sky, c, 3.5F, 0.5F, Theme.DRAGON, 14);
        sound(level, sky, SoundEvents.ENDER_DRAGON_GROWL, 5.0F, 0.6F);
        KLPowers.later(level, 8, () -> {
            fxp(level, TINT, c, UP, 0.9F, 0, KLUltimates.FIRE, 8);
            fx(level, PILLAR, c, UP, 60.0F, 6.0F, Theme.DRAGON, 40);
            fx(level, DOME, c, UP, 17.0F, 0, Theme.DRAGON, 30);
            fx(level, RING, c.add(0, 0.3, 0), UP, 26.0F, 0, Theme.DRAGON, 26);
            fx(level, SHAKE, c, UP, 5.0F, 0, Theme.DRAGON, 0);
            cataclysm(level, e, c, Theme.DRAGON);
            for (LivingEntity x : around(e, c, 18)) {
                KLEffects.hurt(e, x, dmg(e, 6.0F));
                x.igniteForSeconds(15);
                push(x, x.position().subtract(c).normalize().scale(2.0).add(0, 1.2, 0));
            }
            sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 5.0F, 0.4F);
            sound(level, c, SoundEvents.DRAGON_FIREBALL_EXPLODE, 5.0F, 0.5F);
        });
    }

    // ================================================================== Crystal Cathedral
    private static void crystalBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        double a = i * 0.9;
        double r = 2.5 + i * 0.7;
        for (int k = 0; k < 3; k++) {
            double ang = a + k * Math.PI * 2 / 3;
            Vec3 at = KLUltimates.ground(level, c.x + Math.cos(ang) * r, c.z + Math.sin(ang) * r);
            fx(level, PILLAR, at.add(0, -1, 0), UP, 5.0F + i * 0.6F, 0.9F, Theme.CRYSTAL, 20);
            KLTerrain.spike(level, at, 3 + i / 3, net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK.defaultBlockState(),
                net.minecraft.world.level.block.Blocks.AMETHYST_CLUSTER.defaultBlockState());
        }
        for (LivingEntity x : around(e, c, r + 2)) {
            KLEffects.hurt(e, x, dmg(e, 0.3F));
            x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 5));
        }
        sound(level, c, SoundEvents.AMETHYST_CLUSTER_PLACE, 2.5F, 0.6F + i * 0.06F);
    }

    private static void crystalEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        fx(level, SHATTER, c, UP, 1.0F, 0, Theme.CRYSTAL, 40);
        fx(level, DOME, c, UP, 13.0F, 0, Theme.CRYSTAL, 26);
        fx(level, SPARKS, c.add(0, 3, 0), UP, 200, 2.4F, Theme.CRYSTAL, 34);
        fx(level, SHAKE, c, UP, 3.5F, 0, Theme.CRYSTAL, 0);
        cataclysm(level, e, c, Theme.CRYSTAL);
        for (LivingEntity x : around(e, c, 14)) {
            KLEffects.hurt(e, x, dmg(e, 5.0F));
            push(x, x.position().subtract(c).normalize().scale(1.8).add(0, 0.9, 0));
        }
        sound(level, c, SoundEvents.AMETHYST_BLOCK_BREAK, 5.0F, 0.5F);
        sound(level, c, SoundEvents.GLASS_BREAK, 5.0F, 0.4F);
    }

    // ================================================================== Venom Hydra
    private static Vec3 head(Vec3 c, int k, int i) {
        double a = k * Math.PI * 2 / 3 + i * 0.12;
        return c.add(Math.cos(a) * 6, 7 + Math.sin(i * 0.9 + k) * 1.5, Math.sin(a) * 6);
    }

    private static void venomBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        if (i % 3 == 2) {
            int k = (i / 3) % 3;
            Vec3 h = head(c, k, i);
            Vec3 bite = c.add(Math.sin(i) * 1.5, 0.5, Math.cos(i) * 1.5);
            KLPowers.later(level, 4, () -> {
                fx(level, DOME, bite, UP, 4.0F, 0, Theme.VENOM, 14);
                KLTerrain.crater(level, bite, 2.5, Theme.VENOM);
                for (LivingEntity x : around(e, bite, 4.5)) {
                    KLEffects.hurt(e, x, dmg(e, 0.9F));
                    x.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 2));
                }
                sound(level, bite, SoundEvents.EVOKER_FANGS_ATTACK, 2.0F, 0.6F);
            });
        }
        sound(level, c, SoundEvents.SLIME_SQUISH, 1.5F, 0.5F);
    }

    private static void venomEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        for (int k = 0; k < 3; k++) {
            fx(level, STREAK, head(c, k, 14), c, 1.6F, 0, Theme.VENOM, 10);
        }
        KLPowers.later(level, 5, () -> {
            fx(level, DOME, c, UP, 14.0F, 0, Theme.VENOM, 30);
            fx(level, AURA, c, UP, 6.0F, 0, Theme.VENOM, 100);
            fx(level, SHAKE, c, UP, 3.0F, 0, Theme.VENOM, 0);
            cataclysm(level, e, c, Theme.VENOM);
            for (LivingEntity x : around(e, c, 14)) {
                KLEffects.hurt(e, x, dmg(e, 4.6F));
                x.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 3));
                x.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, 1));
            }
            for (int w = 1; w <= 4; w++) {
                KLPowers.later(level, w * 20, () -> {
                    for (LivingEntity x : around(e, c, 10)) {
                        KLEffects.hurt(e, x, dmg(e, 0.4F));
                    }
                });
            }
            sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 4.0F, 0.6F);
        });
    }

    // ================================================================== Moonfall
    private static void lunarBeat(ServerLevel level, LivingEntity e, Vec3 c, int i) {
        fx(level, RING, c.add(0, 0.3, 0), UP, 16.0F - i * 0.6F, 0, Theme.LUNAR, 10);
        for (LivingEntity x : around(e, c, 16)) {
            x.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 12, 1));
            KLEffects.hurt(e, x, dmg(e, 0.2F));
        }
        if (i % 4 == 3) {
            KLTerrain.rip(level, c, 12, 4);
        }
        fx(level, SHAKE, c, UP, 0.4F + i * 0.08F, 0, Theme.LUNAR, 0);
        sound(level, c, SoundEvents.BEACON_AMBIENT, 3.0F, 0.4F + i * 0.04F);
    }

    private static void lunarEnd(ServerLevel level, LivingEntity e, Vec3 c) {
        {
            // impact: the moon hits the ground
            fxp(level, FLASH, c, UP, 1.0F, 0, KLUltimates.WHITE, 0);
            cataclysm(level, e, c, Theme.LUNAR);
            fxp(level, TINT, c, UP, 1.0F, 0, KLUltimates.WHITE, 3);
            fx(level, DOME, c, UP, 48.0F, 0, Theme.LUNAR, 50);
            fx(level, DOME, c, UP, 28.0F, 0, Theme.LUNAR, 36);
            fx(level, PILLAR, c, UP, 160.0F, 14.0F, Theme.LUNAR, 60);
            fx(level, RING, c.add(0, 0.3, 0), UP, 80.0F, 0, Theme.LUNAR, 45);
            fx(level, SPARKS, c.add(0, 4, 0), UP, 400, 3.5F, Theme.LUNAR, 45);
            fx(level, SHAKE, c, UP, 9.0F, 0, Theme.LUNAR, 0);
            for (FallingBlockEntity fb : debrisNear(level, c, 30)) {
                fb.setNoGravity(false);
                push2(fb, new Vec3(fb.getX() - c.x, 1.5, fb.getZ() - c.z).normalize().scale(2.2));
            }
            for (LivingEntity x : around(e, c, 36)) {
                double d = x.position().distanceTo(c);
                KLEffects.hurt(e, x, dmg(e, d < 18 ? 9.0F : 5.0F));
                push(x, x.position().subtract(c).normalize().scale(3.0).add(0, 1.6, 0));
            }
            sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 8.0F, 0.25F);
            sound(level, c, SoundEvents.WARDEN_SONIC_BOOM, 8.0F, 0.3F);
            sound(level, c, SoundEvents.LIGHTNING_BOLT_THUNDER, 8.0F, 0.4F);
        }
        // shockwaves rolling outwards after the impact
        for (int w = 1; w <= 4; w++) {
            final int ww = w;
            KLPowers.later(level, 3 + w * 6, () -> {
                fx(level, RING, c.add(0, 0.4, 0), UP, 40.0F + ww * 22.0F, 0, Theme.LUNAR, 30);
                fx(level, SHAKE, c, UP, 6.0F - ww, 0, Theme.LUNAR, 0);
                for (LivingEntity x : around(e, c, 36 + ww * 6)) {
                    KLEffects.hurt(e, x, dmg(e, 0.8F));
                    push(x, x.position().subtract(c).normalize().scale(1.5).add(0, 0.6, 0));
                }
                sound(level, c, SoundEvents.GENERIC_EXPLODE.value(), 6.0F, 0.35F + ww * 0.05F);
            });
        }
    }

    // ------------------------------------------------------------------ bigger finales for the older own ultimates

    /** extra crater + blast on the finales of the older own ultimates */
    public static void devastate(LivingEntityPatch<?> patch, Theme t, double r, float mult, int delay, boolean atCaster) {
        LivingEntity e = patch.getOriginal();
        ServerLevel level = KLUltimates.server(e);
        if (level == null) {
            return;
        }
        Vec3 c = atCaster ? e.position() : KLUltimates.focus(e);
        Runnable run = () -> {
            cataclysm(level, e, c, t);
            for (LivingEntity x : around(e, c, r + 3)) {
                KLEffects.hurt(e, x, dmg(e, mult));
                push(x, x.position().subtract(c).normalize().scale(1.4).add(0, 0.8, 0));
            }
        };
        if (delay <= 0) {
            run.run();
        } else {
            KLPowers.later(level, delay, run);
        }
    }
}
