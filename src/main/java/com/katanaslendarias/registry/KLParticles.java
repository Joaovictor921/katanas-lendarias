package com.katanaslendarias.registry;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.combat.KLEffects;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Vector3d;
import yesman.epicfight.particle.HitParticleType;

/**
 * Epic Fight sends a "hit particle" on every weapon hit. Ours carries (theme, attacker yaw) and is turned into the
 * mod's own impact effect on the client instead of Epic Fight's default blade particles.
 */
public final class KLParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, KatanasLendarias.MODID);

    public static final DeferredHolder<ParticleType<?>, HitParticleType> HIT = PARTICLES.register("katana_hit",
        () -> new HitParticleType(true, HitParticleType.CENTER_OF_TARGET, (target, attacker) -> new Vector3d(
            attacker instanceof LivingEntity living ? KLEffects.theme(living).palette() : 0,
            attacker.getYRot(),
            0.0)));

    private KLParticles() {
    }
}
