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

    private KLSkills() {
    }
}
