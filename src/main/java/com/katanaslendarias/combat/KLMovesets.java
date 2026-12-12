package com.katanaslendarias.combat;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.item.Theme;
import java.util.function.Supplier;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.AttackAnimation;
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

    /** the same katanas while they rest in the scabbard */
    public static final java.util.Map<Theme, DeferredMoveset> SHEATHED = new java.util.EnumMap<>(Theme.class);

    public static final DeferredMoveset AURUM = set("aurum_katana", () -> KLSkills.GOLDEN_GATE.get(), 0, 1, 2, 3, 4);
    public static final DeferredMoveset CRIMSON = set("crimson_katana", () -> KLSkills.CRIMSON_CRESCENT.get(), 3, 0, 3, 1, 4);
    public static final DeferredMoveset STORM = set("storm_katana", () -> KLSkills.STORM_FLURRY.get(), 0, 1, 0, 1, 2);
    public static final DeferredMoveset VOID = set("void_katana", () -> KLSkills.VOID_ECLIPSE.get(), 4, 2, 4);
    public static final DeferredMoveset PURPLE = set("purple_katana", unique(Theme.PURPLE), 1, 0, 4, 2);
    public static final DeferredMoveset ATOMIC = set("atomic_katana", unique(Theme.ATOMIC), 4, 4, 2);
    public static final DeferredMoveset FROST = set("frost_katana", unique(Theme.FROST), 0, 2, 1, 4);
    public static final DeferredMoveset INFERNO = set("inferno_katana", unique(Theme.INFERNO), 3, 1, 3, 2);
    public static final DeferredMoveset SILENT = set("silent_katana", unique(Theme.SILENT), 0, 1, 2, 0, 1, 2);
    public static final DeferredMoveset GRAVITY = set("gravity_katana", unique(Theme.GRAVITY), 2, 4, 3);
    public static final DeferredMoveset TERRA = set("terra_katana", unique(Theme.TERRA), 4, 3, 4);
    public static final DeferredMoveset DOMINION = set("dominion_katana", unique(Theme.DOMINION), 1, 2, 1, 4);
    public static final DeferredMoveset WIND = set("wind_katana", unique(Theme.WIND), 3, 3, 0, 1);
    public static final DeferredMoveset TIDE = set("tide_katana", unique(Theme.TIDE), 0, 4, 1, 2);
    public static final DeferredMoveset TITAN = set("titan_katana", unique(Theme.TITAN), 4, 2, 4, 2);
    public static final DeferredMoveset SHADOW = set("shadow_katana", unique(Theme.SHADOW), 3, 1, 0, 3);
    public static final DeferredMoveset NATURE = set("nature_katana", unique(Theme.NATURE), 2, 0, 2, 1);
    public static final DeferredMoveset DRAGON = set("dragon_katana", unique(Theme.DRAGON), 4, 3, 2, 4, 1);
    public static final DeferredMoveset CRYSTAL = set("crystal_katana", unique(Theme.CRYSTAL), 1, 1, 2, 4);
    public static final DeferredMoveset VENOM = set("venom_katana", unique(Theme.VENOM), 3, 0, 1, 3, 2);
    public static final DeferredMoveset LUNAR = set("lunar_katana", unique(Theme.LUNAR), 2, 1, 4, 0);

    private static Supplier<? extends Skill> unique(Theme t) {
        return () -> KLSkills.UNIQUE.get(t).get();
    }

    /** every katana has its own combo order (0 cut1, 1 cut2, 2 cut3, 3 dash cut, 4 cleave) and its own innate skill */
    private static DeferredMoveset set(String name, Supplier<? extends Skill> innate, int... combo) {
        SHEATHED.put(Theme.valueOf(name.replace("_katana", "").toUpperCase(java.util.Locale.ROOT)), MOVESETS.registerMoveset(name + "_sheathed", () -> sheathed(innate)));
        return MOVESETS.registerMoveset(name, () -> base(innate, combo));
    }

    @SuppressWarnings("unchecked")
    private static Moveset.Builder base(Supplier<? extends Skill> innate, int[] combo) {
        AnimationManager.AnimationAccessor<? extends AttackAnimation>[] pool = new AnimationManager.AnimationAccessor[] {
            KLAnimations.CUT1, KLAnimations.CUT2, KLAnimations.CUT3, KLAnimations.DASH_CUT, KLAnimations.CLEAVE};
        AnimationManager.AnimationAccessor<? extends AttackAnimation>[] list = new AnimationManager.AnimationAccessor[combo.length + 2];
        for (int i = 0; i < combo.length; i++) {
            list[i] = pool[combo[i]];
        }
        list[combo.length] = KLAnimations.DASH;
        list[combo.length + 1] = KLAnimations.AIR;
        return Moveset.builder()
            .addComboAttacks(list)
            .addMountAttacks(Animations.SWORD_MOUNT_ATTACK)
            .addLivingMotionsRecursive(KLAnimations.IDLE, LivingMotions.IDLE, LivingMotions.KNEEL, LivingMotions.SWIM, LivingMotions.FALL, LivingMotions.FLOAT)
            .addLivingMotionsRecursive(KLAnimations.WALK, LivingMotions.CHASE, LivingMotions.WALK, LivingMotions.SNEAK)
            .addLivingMotionModifier(LivingMotions.RUN, KLAnimations.RUN)
            .addLivingMotionModifier(LivingMotions.BLOCK, KLAnimations.GUARD)
            .addInnateSkill((stack, playerPatch) -> innate.get());
    }

    /** first cut straight out of the scabbard; after it the blade is drawn and the normal combo goes on */
    @SuppressWarnings("unchecked")
    private static Moveset.Builder sheathed(Supplier<? extends Skill> innate) {
        return Moveset.builder()
            .addComboAttacks(KLAnimations.IAI, KLAnimations.IAI, KLAnimations.AIR)
            .addMountAttacks(Animations.SWORD_MOUNT_ATTACK)
            .addLivingMotionsRecursive(KLAnimations.SHEATH_IDLE, LivingMotions.IDLE, LivingMotions.KNEEL, LivingMotions.SWIM, LivingMotions.FALL, LivingMotions.FLOAT)
            .addLivingMotionsRecursive(KLAnimations.SHEATH_WALK, LivingMotions.CHASE, LivingMotions.WALK, LivingMotions.SNEAK)
            .addLivingMotionModifier(LivingMotions.RUN, KLAnimations.SHEATH_RUN)
            .addLivingMotionModifier(LivingMotions.BLOCK, KLAnimations.GUARD)
            .addInnateSkill((stack, playerPatch) -> innate.get());
    }

    private KLMovesets() {
    }
}
