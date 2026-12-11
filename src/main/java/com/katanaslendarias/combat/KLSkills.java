package com.katanaslendarias.combat;

import com.katanaslendarias.KatanasLendarias;
import java.util.Set;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import yesman.epicfight.api.animation.property.AnimationProperty;
import yesman.epicfight.api.utils.math.ValueModifier;
import yesman.epicfight.registry.EpicFightRegistries;
import yesman.epicfight.skill.Skill;
import yesman.epicfight.skill.weaponinnate.SimpleWeaponInnateSkill;
import yesman.epicfight.world.damagesource.EpicFightDamageTypeTags;
import yesman.epicfight.world.damagesource.StunType;

public final class KLSkills {
    public static final DeferredRegister<Skill> SKILLS = DeferredRegister.create(EpicFightRegistries.Keys.SKILL, KatanasLendarias.MODID);

    /** Portao Dourado: a rune gate opens in the sky and rains golden blades, then three colossal swords fall. */
    public static final DeferredHolder<Skill, SimpleWeaponInnateSkill> GOLDEN_GATE = SKILLS.register("golden_gate",
        key -> SimpleWeaponInnateSkill.createSimpleWeaponInnateBuilder()
            .setAnimations(KLAnimations.GOLDEN_GATE)
            .newProperty()
            .addProperty(AnimationProperty.AttackPhaseProperty.DAMAGE_MODIFIER, ValueModifier.multiplier(2.5F))
            .addProperty(AnimationProperty.AttackPhaseProperty.ARMOR_NEGATION_MODIFIER, ValueModifier.adder(50.0F))
            .addProperty(AnimationProperty.AttackPhaseProperty.MAX_STRIKES_MODIFIER, ValueModifier.adder(8.0F))
            .addProperty(AnimationProperty.AttackPhaseProperty.IMPACT_MODIFIER, ValueModifier.multiplier(2.5F))
            .addProperty(AnimationProperty.AttackPhaseProperty.STUN_TYPE, StunType.KNOCKDOWN)
            .addProperty(AnimationProperty.AttackPhaseProperty.SOURCE_TAG, Set.of(EpicFightDamageTypeTags.WEAPON_INNATE))
            .build(key));

    /** Lua Rubra: three crimson crescent dashes; every marked enemy is cut again when the blade returns to its sheath. */
    public static final DeferredHolder<Skill, SimpleWeaponInnateSkill> CRIMSON_CRESCENT = SKILLS.register("crimson_crescent",
        key -> SimpleWeaponInnateSkill.createSimpleWeaponInnateBuilder()
            .setAnimations(KLAnimations.CRIMSON_CRESCENT)
            .newProperty()
            .addProperty(AnimationProperty.AttackPhaseProperty.DAMAGE_MODIFIER, ValueModifier.multiplier(1.6F))
            .addProperty(AnimationProperty.AttackPhaseProperty.ARMOR_NEGATION_MODIFIER, ValueModifier.adder(40.0F))
            .addProperty(AnimationProperty.AttackPhaseProperty.MAX_STRIKES_MODIFIER, ValueModifier.adder(6.0F))
            .addProperty(AnimationProperty.AttackPhaseProperty.STUN_TYPE, StunType.HOLD)
            .addProperty(AnimationProperty.AttackPhaseProperty.SOURCE_TAG, Set.of(EpicFightDamageTypeTags.WEAPON_INNATE))
            .build(key));

    /** Mil Cortes da Tempestade: a flurry of eight lightning cuts that ends in a double spin calling thunder. */
    public static final DeferredHolder<Skill, SimpleWeaponInnateSkill> STORM_FLURRY = SKILLS.register("storm_flurry",
        key -> SimpleWeaponInnateSkill.createSimpleWeaponInnateBuilder()
            .setAnimations(KLAnimations.STORM_FLURRY)
            .newProperty()
            .addProperty(AnimationProperty.AttackPhaseProperty.DAMAGE_MODIFIER, ValueModifier.multiplier(1.2F))
            .addProperty(AnimationProperty.AttackPhaseProperty.MAX_STRIKES_MODIFIER, ValueModifier.adder(4.0F))
            .addProperty(AnimationProperty.AttackPhaseProperty.STUN_TYPE, StunType.SHORT)
            .addProperty(AnimationProperty.AttackPhaseProperty.SOURCE_TAG, Set.of(EpicFightDamageTypeTags.WEAPON_INNATE))
            .build(key));

    /** Eclipse do Vazio: leap, spin in the air and dive, opening a gravity well that swallows everything nearby. */
    public static final DeferredHolder<Skill, SimpleWeaponInnateSkill> VOID_ECLIPSE = SKILLS.register("void_eclipse",
        key -> SimpleWeaponInnateSkill.createSimpleWeaponInnateBuilder()
            .setAnimations(KLAnimations.VOID_ECLIPSE)
            .newProperty()
            .addProperty(AnimationProperty.AttackPhaseProperty.DAMAGE_MODIFIER, ValueModifier.multiplier(2.2F))
            .addProperty(AnimationProperty.AttackPhaseProperty.ARMOR_NEGATION_MODIFIER, ValueModifier.adder(30.0F))
            .addProperty(AnimationProperty.AttackPhaseProperty.MAX_STRIKES_MODIFIER, ValueModifier.adder(8.0F))
            .addProperty(AnimationProperty.AttackPhaseProperty.IMPACT_MODIFIER, ValueModifier.multiplier(2.0F))
            .addProperty(AnimationProperty.AttackPhaseProperty.STUN_TYPE, StunType.KNOCKDOWN)
            .addProperty(AnimationProperty.AttackPhaseProperty.SOURCE_TAG, Set.of(EpicFightDamageTypeTags.WEAPON_INNATE))
            .build(key));

    /** the newer katanas each get their own innate skill (theme, id, damage multiplier) */
    public static final java.util.Map<com.katanaslendarias.item.Theme, DeferredHolder<Skill, SimpleWeaponInnateSkill>> UNIQUE =
        new java.util.EnumMap<>(com.katanaslendarias.item.Theme.class);

    static {
        Object[][] list = {
            {com.katanaslendarias.item.Theme.PURPLE, "hollow_collision", 2.4F},
            {com.katanaslendarias.item.Theme.ATOMIC, "radiant_core", 2.6F},
            {com.katanaslendarias.item.Theme.FROST, "glacier_wave", 1.8F},
            {com.katanaslendarias.item.Theme.INFERNO, "flame_dash", 1.9F},
            {com.katanaslendarias.item.Theme.SILENT, "triple_gate", 2.0F},
            {com.katanaslendarias.item.Theme.GRAVITY, "gravity_slam", 2.3F},
            {com.katanaslendarias.item.Theme.TERRA, "earth_split", 2.2F},
            {com.katanaslendarias.item.Theme.DOMINION, "block_barrage", 2.0F},
            {com.katanaslendarias.item.Theme.WIND, "tornado_cut", 1.5F},
            {com.katanaslendarias.item.Theme.TIDE, "tidal_slash", 1.7F},
            {com.katanaslendarias.item.Theme.TITAN, "titan_meteor", 2.5F},
            {com.katanaslendarias.item.Theme.SHADOW, "shadow_step", 2.2F},
            {com.katanaslendarias.item.Theme.NATURE, "thorn_burst", 1.8F},
            {com.katanaslendarias.item.Theme.DRAGON, "dragon_claw", 2.6F},
            {com.katanaslendarias.item.Theme.CRYSTAL, "crystal_shards", 1.8F},
            {com.katanaslendarias.item.Theme.VENOM, "venom_fangs", 2.0F},
            {com.katanaslendarias.item.Theme.LUNAR, "crescent_wave", 2.4F},
        };
        for (Object[] d : list) {
            com.katanaslendarias.item.Theme t = (com.katanaslendarias.item.Theme) d[0];
            float dmg = (Float) d[2];
            UNIQUE.put(t, SKILLS.register((String) d[1], key -> SimpleWeaponInnateSkill.createSimpleWeaponInnateBuilder()
                .setAnimations(KLAnimations.INNATE.get(t))
                .newProperty()
                .addProperty(AnimationProperty.AttackPhaseProperty.DAMAGE_MODIFIER, ValueModifier.multiplier(dmg))
                .addProperty(AnimationProperty.AttackPhaseProperty.ARMOR_NEGATION_MODIFIER, ValueModifier.adder(30.0F))
                .addProperty(AnimationProperty.AttackPhaseProperty.MAX_STRIKES_MODIFIER, ValueModifier.adder(6.0F))
                .addProperty(AnimationProperty.AttackPhaseProperty.STUN_TYPE, StunType.KNOCKDOWN)
                .addProperty(AnimationProperty.AttackPhaseProperty.SOURCE_TAG, Set.of(EpicFightDamageTypeTags.WEAPON_INNATE))
                .build(key)));
        }
    }

    private KLSkills() {
    }
}
