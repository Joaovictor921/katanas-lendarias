package com.katanaslendarias.combat;

import com.katanaslendarias.KatanasLendarias;
import java.util.function.Supplier;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.ex_cap.data.Moveset;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.registry.deferred.MovesetRegister;
import yesman.epicfight.registry.deferred.holders.DeferredMoveset;
import yesman.epicfight.skill.Skill;

/**
 * One moveset per katana: the same custom combo chain
 * (Vanguard: cut1, cut2, cut3, dash cut, cleave; dash attack and air cut) with a different innate skill.
 */
public final class KLMovesets {
    public static final MovesetRegister MOVESETS = MovesetRegister.create(KatanasLendarias.MODID);

    public static final DeferredMoveset AURUM = MOVESETS.registerMoveset("aurum_katana", () -> base(() -> KLSkills.GOLDEN_GATE.get()));
    public static final DeferredMoveset CRIMSON = MOVESETS.registerMoveset("crimson_katana", () -> base(() -> KLSkills.CRIMSON_CRESCENT.get()));
    public static final DeferredMoveset STORM = MOVESETS.registerMoveset("storm_katana", () -> base(() -> KLSkills.STORM_FLURRY.get()));
    public static final DeferredMoveset VOID = MOVESETS.registerMoveset("void_katana", () -> base(() -> KLSkills.VOID_ECLIPSE.get()));
    public static final DeferredMoveset PURPLE = MOVESETS.registerMoveset("purple_katana", () -> base(() -> KLSkills.VOID_ECLIPSE.get()));
    public static final DeferredMoveset FROST = MOVESETS.registerMoveset("frost_katana", () -> base(() -> KLSkills.STORM_FLURRY.get()));
    public static final DeferredMoveset INFERNO = MOVESETS.registerMoveset("inferno_katana", () -> base(() -> KLSkills.CRIMSON_CRESCENT.get()));
    public static final DeferredMoveset SILENT = MOVESETS.registerMoveset("silent_katana", () -> base(() -> KLSkills.GOLDEN_GATE.get()));
    public static final DeferredMoveset GRAVITY = MOVESETS.registerMoveset("gravity_katana", () -> base(() -> KLSkills.VOID_ECLIPSE.get()));
    public static final DeferredMoveset TERRA = MOVESETS.registerMoveset("terra_katana", () -> base(() -> KLSkills.CRIMSON_CRESCENT.get()));
    public static final DeferredMoveset DOMINION = MOVESETS.registerMoveset("dominion_katana", () -> base(() -> KLSkills.GOLDEN_GATE.get()));
    public static final DeferredMoveset ATOMIC = MOVESETS.registerMoveset("atomic_katana", () -> base(() -> KLSkills.STORM_FLURRY.get()));

    private static Moveset.Builder base(Supplier<? extends Skill> innate) {
        return Moveset.builder()
            .addComboAttacks(KLAnimations.CUT1, KLAnimations.CUT2, KLAnimations.CUT3, KLAnimations.DASH_CUT, KLAnimations.CLEAVE,
                KLAnimations.DASH, KLAnimations.AIR)
            .addMountAttacks(Animations.SWORD_MOUNT_ATTACK)
            .addLivingMotionsRecursive(KLAnimations.IDLE, LivingMotions.IDLE, LivingMotions.KNEEL, LivingMotions.SWIM, LivingMotions.FALL, LivingMotions.FLOAT)
            .addLivingMotionsRecursive(KLAnimations.WALK, LivingMotions.CHASE, LivingMotions.WALK, LivingMotions.SNEAK)
            .addLivingMotionModifier(LivingMotions.RUN, KLAnimations.RUN)
            .addLivingMotionModifier(LivingMotions.BLOCK, KLAnimations.GUARD)
            .addInnateSkill((stack, playerPatch) -> innate.get());
    }

    private KLMovesets() {
    }
}
