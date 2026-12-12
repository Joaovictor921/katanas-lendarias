package com.katanaslendarias.registry;

import com.katanaslendarias.KatanasLendarias;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every sound was synthesised for this mod. */
public final class KLSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, KatanasLendarias.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> DRAW = reg("katana_draw", 0), SLIDE = reg("katana_slide", 0), CLICK = reg("katana_click", 0),
        SWING = reg("katana_swing", 0), SPIN = reg("katana_spin", 0), BLINK = reg("blink", 0), FLY = reg("fly_start", 0), FLAP = reg("wing_flap", 0), SHELL = reg("shell", 0),
        ONI = reg("oni_roar", 64), DRAGON = reg("dragon_roar", 96), HYDRA = reg("hydra", 96), SPECTER = reg("specter", 48), TIME = reg("time_stop", 48), BREATH = reg("breath", 32),
        MOON = reg("moon_fall", 256), BOOM_BIG = reg("boom_big", 256), BOOM_MID = reg("boom_mid", 128), BOOM_SMALL = reg("boom_small", 48), WAVE = reg("wave", 128),
        TORNADO = reg("tornado", 128), BLACKHOLE = reg("blackhole", 96), GRAVITY = reg("gravity_up", 128), ICE = reg("ice", 48), SHATTER = reg("shatter", 64),
        THUNDER = reg("thunder", 128), ROCKS = reg("rocks", 48), GATE = reg("gate", 48), CHARGE = reg("charge", 32), METEOR = reg("meteor", 96), BLOOM = reg("bloom", 32);

    private KLSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name, float range) {
        return SOUNDS.register(name, () -> range > 0 ? SoundEvent.createFixedRangeEvent(KatanasLendarias.id(name), range) : SoundEvent.createVariableRangeEvent(KatanasLendarias.id(name)));
    }
}
