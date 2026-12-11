package com.katanaslendarias.compat;

import net.godwand.api.CastOptions;
import net.godwand.api.GodWandApi;
import net.godwand.api.GodWandSkill;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Optional integration with God Wand (by HyIsNoob, MIT-licensed API). When God Wand is installed, some katana
 * ultimates cast God Wand's own skills through its public API, so they look and sound exactly like the original.
 * No God Wand assets are bundled in this mod. Only touch the casting method after {@link GodWandPresence#loaded()} returned true.
 */
public final class GodWandCompat {
    private GodWandCompat() {
    }

    /** God Wand allows one channelled skill per caster. */
    public static boolean busy(ServerPlayer p) {
        return GodWandApi.isEntityCasting(p);
    }

    public static Vec3 aim(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition();
        Vec3 end = eye.add(p.getLookAngle().scale(reach));
        HitResult hit = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    public static boolean cast(ServerPlayer p, String skill) {
        GodWandSkill s = switch (skill) {
            case "sword_rain" -> GodWandSkill.SWORD_RAIN;
            case "supernova" -> GodWandSkill.SUPERNOVA;
            case "fuga" -> GodWandSkill.FUGA;
            case "purple" -> GodWandSkill.PURPLE;
            case "atomic" -> GodWandSkill.ATOMIC;
            case "silent_gate" -> GodWandSkill.SILENT_GATE;
            case "singularity" -> GodWandSkill.SINGULARITY;
            case "earth_drill" -> GodWandSkill.EARTH_DRILL;
            case "block_dominion" -> GodWandSkill.BLOCK_DOMINION;
            case "stone_cannon" -> GodWandSkill.STONE_CANNON;
            default -> null;
        };
        if (s == null || !GodWandApi.isSkillEnabled(s)) {
            return false;
        }
        Vec3 lock = com.katanaslendarias.combat.KLUltimates.lockPos(p);
        Vec3 target = lock != null ? lock : (s == GodWandSkill.SUPERNOVA ? aim(p, 40) : aim(p, 60));
        CastOptions opts = switch (s) {
            case PURPLE -> CastOptions.defaults().withSubAction(CastOptions.PURPLE_NUKE);
            case SINGULARITY, EARTH_DRILL, STONE_CANNON -> CastOptions.defaults().withChargeLevel(4);
            case BLOCK_DOMINION -> CastOptions.defaults().withSubAction(CastOptions.DOMINION_VOLLEY);
            default -> CastOptions.defaults();
        };
        net.minecraft.world.entity.LivingEntity locked = com.katanaslendarias.combat.KLUltimates.lockEntity(p);
        if (locked != null && GodWandApi.castAsEntity(p, s, locked, opts)) {
            return true;
        }
        return GodWandApi.castAsEntity(p, s, target, opts);
    }
}
