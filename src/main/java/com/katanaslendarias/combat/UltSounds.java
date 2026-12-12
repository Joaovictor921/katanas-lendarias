package com.katanaslendarias.combat;

import com.katanaslendarias.item.Theme;
import com.katanaslendarias.registry.KLSounds;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Sound track of the ultimates: what the place sounds like while they build up, the pressure just before the blow
 * and what the blow itself leaves ringing. The single effects bring their own sounds on top (client FxSounds).
 */
final class UltSounds {
    private UltSounds() {
    }

    private static void at(ServerLevel l, int tick, Vec3 pos, Supplier<SoundEvent> s, float volume, float pitch) {
        Runnable r = () -> KLUltimates.play(l, pos, s.get(), volume, pitch);
        if (tick <= 0) {
            r.run();
        } else {
            KLPowers.later(l, tick, r);
        }
    }

    /** `end` is the tick of the impact; long scenes repeat their bed */
    static void score(ServerLevel l, Vec3 caster, Vec3 target, Theme t, int end) {
        Vec3 c = target.add(0, 4, 0);
        Supplier<SoundEvent> bed = switch (t) {
            case TERRA, TITAN, DOMINION, GRAVITY -> KLSounds.QUAKE;
            case INFERNO, DRAGON -> KLSounds.FIRESTORM;
            case FROST, WIND -> KLSounds.BLIZZARD;
            case STORM, PURPLE, ATOMIC -> KLSounds.ELECTRIC;
            case SHADOW, CRIMSON, SILENT -> KLSounds.DREAD;
            case NATURE -> KLSounds.FOREST;
            case CRYSTAL -> KLSounds.CRYSTAL;
            case VENOM -> KLSounds.VENOM;
            case VOID -> KLSounds.BLACKHOLE;
            default -> null;  // sun, moon and tide have a score of their own
        };
        if (bed != null) {
            int length = t == Theme.NATURE ? 92 : t == Theme.VENOM ? 94 : t == Theme.VOID ? 100 : 112;
            for (int from = 10; from < end - 30; from += length) {
                at(l, from, c, bed, 4, t == Theme.TITAN || t == Theme.CRIMSON ? 0.85F : t == Theme.WIND ? 1.15F : 1);
            }
        }
        if (t != Theme.AURUM && t != Theme.LUNAR && end > 70) {
            at(l, end - 62, c, KLSounds.RISER, 5, 1);
        }
        // the blade itself is heard before anything else
        at(l, 2, caster, KLSounds.CUT_GIANT, 2, t.tier() == 3 ? 0.8F : 1.0F);
    }

    /** layers of the blow that depend on what hits the ground */
    static void impact(ServerLevel l, Vec3 c, Theme t) {
        switch (t) {
            case INFERNO, DRAGON, ATOMIC -> at(l, 0, c, KLSounds.NOVA, 8, t == Theme.ATOMIC ? 0.85F : 1.1F);
            case LUNAR -> at(l, 0, c, KLSounds.MOON_HIT, 10, 1);
            case TERRA, TITAN, DOMINION, GRAVITY -> at(l, 0, c, KLSounds.MOON_HIT, 6, 1.25F);
            case FROST, CRYSTAL -> {
                at(l, 0, c, KLSounds.SHATTER, 6, 0.6F);
                at(l, 5, c, KLSounds.ICE, 5, 0.7F);
                at(l, 12, c, KLSounds.CRYSTAL, 3, 0.8F);
            }
            case STORM, PURPLE -> {
                at(l, 0, c, KLSounds.THUNDER, 8, 0.75F);
                at(l, 9, c, KLSounds.THUNDER, 6, 0.6F);
            }
            case CRIMSON, SHADOW, SILENT -> {
                at(l, 0, c, KLSounds.CUT_GIANT, 7, 0.7F);
                at(l, 4, c, KLSounds.SWORD_GIANT, 6, 0.85F);
            }
            case WIND -> at(l, 0, c, () -> SoundEvents.LIGHTNING_BOLT_THUNDER, 6, 0.6F);
            case NATURE -> at(l, 0, c, KLSounds.FOREST, 5, 0.75F);
            case VENOM -> at(l, 0, c, KLSounds.VENOM, 5, 0.75F);
            case TIDE -> at(l, 6, c, KLSounds.WAVE, 6, 1.2F);
            default -> {
            }
        }
    }
}
