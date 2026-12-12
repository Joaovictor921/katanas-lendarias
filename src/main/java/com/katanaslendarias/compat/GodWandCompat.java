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

    /** client: lets God Wand draw its effects now (see SkyOrder) */
    public static void draw(net.neoforged.neoforge.client.event.RenderLevelStageEvent e) {
        net.godwand.neoforge.client.GodWandNeoForgeClientMod.GameBusEvents.onRenderLevelStage(e);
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

    // ---------------------------------------------------------------- Fuga: let the player aim while it charges
    private static java.lang.reflect.Field active;
    private static java.lang.reflect.Field phase;
    private static java.lang.reflect.Field target;
    private static java.lang.reflect.Field started;
    private static java.lang.reflect.Field phaseAt;
    private static java.lang.reflect.Field position;
    private static java.lang.reflect.Field origin;
    private static boolean reflectFailed;

    @javax.annotation.Nullable
    private static Object fugaTask(net.minecraft.world.entity.LivingEntity e) {
        if (reflectFailed) {
            return null;
        }
        try {
            if (active == null) {
                Class<?> runner = Class.forName("net.godwand.skill.EntitySkillRunner");
                active = runner.getDeclaredField("ACTIVE");
                active.setAccessible(true);
                Class<?> task = Class.forName("net.godwand.skill.EntitySkillRunner$EntityFugaTask");
                phase = task.getDeclaredField("phase");
                target = task.getDeclaredField("target");
                started = task.getDeclaredField("started");
                phaseAt = task.getDeclaredField("phaseAt");
                position = task.getDeclaredField("position");
                origin = task.getDeclaredField("origin");
                phaseAt.setAccessible(true);
                position.setAccessible(true);
                origin.setAccessible(true);
                phase.setAccessible(true);
                target.setAccessible(true);
                started.setAccessible(true);
            }
            Object t = ((java.util.Map<?, ?>) active.get(null)).get(e.getUUID());
            return t != null && t.getClass().getSimpleName().equals("EntityFugaTask") ? t : null;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            reflectFailed = true;
            com.katanaslendarias.KatanasLendarias.LOGGER.warn("God Wand Fuga aiming unavailable: {}", ex.toString());
            return null;
        }
    }

    /** -1 when no Fuga is running, 0 while drawing, 1 in flight, 2 exploding */
    public static int fugaPhase(net.minecraft.world.entity.LivingEntity e) {
        Object t = fugaTask(e);
        try {
            return t == null ? -1 : phase.getInt(t);
        } catch (ReflectiveOperationException ex) {
            return -1;
        }
    }

    /** points the drawn arrow at a new target */
    public static void fugaAim(net.minecraft.world.entity.LivingEntity e, Vec3 to) {
        Object t = fugaTask(e);
        try {
            if (t != null && phase.getInt(t) == 0) {
                target.set(t, to);
            }
        } catch (ReflectiveOperationException ex) {
            // keep the original target
        }
    }

    /** keeps the drawn arrow from launching by itself, so the player decides when to release it */
    public static void fugaHold(net.minecraft.world.entity.LivingEntity e) {
        Object t = fugaTask(e);
        try {
            if (t != null && phase.getInt(t) == 0) {
                long now = e.level().getGameTime();
                if (now - started.getLong(t) >= 195L) {
                    started.setLong(t, now - 195L);
                }
            }
        } catch (ReflectiveOperationException ex) {
            // God Wand launches on its own at the end of the draw
        }
    }

    /**
     * holds the arrow at the bow for the first ticks of its flight, so the "...ga!" of the release is always heard
     * (a wall right in front would otherwise make God Wand jump straight to the explosion)
     */
    public static void fugaStall(net.minecraft.world.entity.LivingEntity e) {
        Object t = fugaTask(e);
        try {
            if (t != null && phase.getInt(t) == 1) {
                phaseAt.setLong(t, e.level().getGameTime());
                position.set(t, origin.get(t));
            }
        } catch (ReflectiveOperationException ex) {
            // the arrow just flies
        }
    }

    /** lets the arrow go now ("...ga!") */
    public static void fugaFire(net.minecraft.world.entity.LivingEntity e, Vec3 to) {
        Object t = fugaTask(e);
        try {
            if (t != null && phase.getInt(t) == 0) {
                target.set(t, to);
                started.setLong(t, e.level().getGameTime() - 200L);
            }
        } catch (ReflectiveOperationException ex) {
            // God Wand launches on its own at the end of the draw
        }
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
