package com.katanaslendarias.client.fx;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.net.FxPayload;
import com.katanaslendarias.registry.KLSounds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredHolder;

/** Every visual effect brings its own sound, so all powers and ultimates are heard as well as seen. */
final class FxSounds {
    private static final Map<SoundEvent, Long> LAST = new HashMap<>();

    private FxSounds() {
    }

    /** ice, crystal and other palettes that sound like something breaking */
    private static boolean icy(int t) {
        return t == 10 || t == 22;
    }

    private static boolean rocky(int t) {
        return t == 14 || t == 15 || t == 18 || t == 20;
    }

    static void play(FxPayload p) {
        int t = p.theme();
        float a = p.a();
        switch (p.kind()) {
            case BLAST -> {
                int tier = (int) p.b();
                if (tier >= 3) {
                    at(p.pos(), KLSounds.BOOM_BIG, 6, 1, 20);
                    at(p.pos(), KLSounds.ROCKS, 4, 0.6F, 20);
                } else if (tier == 2) {
                    at(p.pos(), KLSounds.BOOM_MID, 4, 0.85F, 8);
                    at(p.pos(), icy(t) ? KLSounds.ICE : KLSounds.ROCKS, 2.5F, 0.8F, 8);
                } else {
                    at(p.pos(), a > 5 ? KLSounds.BOOM_MID : KLSounds.BOOM_SMALL, a > 5 ? 2.2F : 1.2F, a > 5 ? 1.1F : 1.2F, 3);
                }
            }
            case DOME -> {
                if (a >= 2.5F) {
                    at(p.pos(), KLSounds.BOOM_SMALL, Math.min(2.2F, 0.6F + a * 0.12F), Mth.clamp(1.35F - a * 0.03F, 0.6F, 1.3F), 4);
                }
            }
            case PILLAR -> {
                if (icy(t)) {
                    at(p.pos(), KLSounds.ICE, 1.2F, 1.15F, 3);
                } else if (rocky(t)) {
                    at(p.pos(), KLSounds.ROCKS, 1.0F, 1.15F, 3);
                } else if (a > 8) {
                    at(p.pos(), KLSounds.CHARGE, 0.9F, 1.2F, 10);
                }
            }
            case GATE -> at(p.pos(), KLSounds.GATE, a > 3 ? 2.0F : 0.8F, a > 3 ? 0.85F : 1.15F, 8);
            case SOL -> {
            }
            case PORTAL_WALL -> at(p.pos(), KLSounds.GATE, 4, 0.6F, 20);
            case LIGHTNING -> at(p.vec(), KLSounds.THUNDER, 1.5F, 1.15F, 5);
            case BLACK_HOLE -> at(p.pos(), KLSounds.BLACKHOLE, a >= 1.5F ? 3 : 1.2F, a >= 1.5F ? 0.85F : 1.25F, 20);
            case AURA -> {
                if (a >= 1.2F) {
                    at(p.pos(), KLSounds.CHARGE, 0.8F, 1.0F, 20);
                }
            }
            case SPIRAL -> at(p.pos(), KLSounds.FLY, 1.2F, 0.85F, 12);
            case SUN, MOON -> {
                if (p.kind() == MOON && t == 24) {
                    at(p.vec(), KLSounds.MOON, 8, 1, 40);
                } else if (a >= 0.45F && p.vec().lengthSqr() > 0.01) {
                    at(p.vec(), KLSounds.METEOR, Math.min(3, 0.7F + a * 0.5F), Mth.clamp(1.3F - a * 0.08F, 0.6F, 1.3F), 4);
                }
            }
            case WAVE -> at(p.vec(), KLSounds.WAVE, 6, 0.95F, 40);
            case TORNADO -> at(p.pos(), KLSounds.TORNADO, 5, 1, 40);
            case HYDRA -> {
                at(p.pos(), KLSounds.HYDRA, 4, 0.9F, 20);
                later(p.pos(), KLSounds.HYDRA, 3.5F, 0.75F);
            }
            case SHATTER -> at(p.pos(), KLSounds.SHATTER, 3, 1, 10);
            case CUT_X -> at(p.pos(), KLSounds.SWING, 1.6F, 0.75F, 3);
            case SLASH -> {
                if (p.b() > 2.4F) {
                    at(p.pos(), KLSounds.SWING, 1, 0.9F, 3);
                }
            }
            case UPHEAVAL -> {
                at(p.pos(), KLSounds.GRAVITY, 5, 0.7F, 20);
                at(p.pos(), KLSounds.ROCKS, 4, 0.55F, 20);
            }
            case RING -> {
                if (a >= 7) {
                    at(p.pos(), KLSounds.FLY, 0.6F, 0.7F, 10);
                }
            }
            default -> {
            }
        }
    }

    private static void at(Vec3 p, DeferredHolder<SoundEvent, SoundEvent> sound, float volume, float pitch, int gap) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        long now = mc.level.getGameTime();
        Long last = LAST.get(sound.get());
        if (last != null && now - last >= 0 && now - last < gap) {
            return;
        }
        LAST.put(sound.get(), now);
        mc.level.playLocalSound(p.x, p.y, p.z, sound.get(), SoundSource.PLAYERS, volume, pitch * (0.95F + mc.level.random.nextFloat() * 0.1F), false);
    }

    private static void later(Vec3 p, DeferredHolder<SoundEvent, SoundEvent> sound, float volume, float pitch) {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().playDelayed(new net.minecraft.client.resources.sounds.SimpleSoundInstance(sound.get(), SoundSource.PLAYERS, volume, pitch, mc.level.random, p.x, p.y, p.z), 62);
    }
}
