package com.katanaslendarias.combat;

import com.katanaslendarias.KatanasLendarias;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * True invisibility: while it lasts nothing can notice the player. Mobs of every mod lose their target, forget who hit them,
 * cannot pick the player again (see the mixins) and hear no vibrations.
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
public final class Veil {
    private static final String KEY = "katanaslendarias_veil";
    private static final double REACH = 128;

    private Veil() {
    }

    static void hide(ServerPlayer p, int ticks) {
        p.getPersistentData().putLong(KEY, p.level().getGameTime() + ticks);
        forget(p);
    }

    static void show(LivingEntity e) {
        e.getPersistentData().remove(KEY);
    }

    public static boolean hidden(@Nullable Entity e) {
        return e instanceof Player && !e.level().isClientSide && e.getPersistentData().getLong(KEY) > e.level().getGameTime();
    }

    /** used by the Vanguard mixin: the fighters a boss may aim its area attacks at */
    public static List<Player> visible(List<Player> list) {
        if (list == null || list.stream().noneMatch(Veil::hidden)) {
            return list;
        }
        return new java.util.ArrayList<>(list.stream().filter(p -> !hidden(p)).toList());
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void target(LivingChangeTargetEvent event) {
        if (hidden(event.getNewAboutToBeSetTarget())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p && hidden(p)) {
            forget(p);
        }
    }

    private static void forget(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        UUID id = p.getUUID();
        for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(REACH))) {
            boolean lost = false;
            if (m.getTarget() == p) {
                m.setTarget(null);
                lost = true;
            }
            if (m.getLastHurtByMob() == p) {
                m.setLastHurtByMob(null);
            }
            if (m instanceof NeutralMob n && id.equals(n.getPersistentAngerTarget())) {
                n.stopBeingAngry();
            }
            if (m instanceof Warden w) {
                w.clearAnger(p);
            }
            Brain<?> b = m.getBrain();
            lost |= drop(b, MemoryModuleType.ATTACK_TARGET, p);
            drop(b, MemoryModuleType.NEAREST_VISIBLE_PLAYER, p);
            drop(b, MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER, p);
            drop(b, MemoryModuleType.NEAREST_ATTACKABLE, p);
            drop(b, MemoryModuleType.HURT_BY_ENTITY, p);
            drop(b, MemoryModuleType.ROAR_TARGET, p);
            drop(b, MemoryModuleType.ANGRY_AT, id);
            if (lost) {
                m.getNavigation().stop();
                m.setAggressive(false);
            }
        }
    }

    private static <T> boolean drop(Brain<?> b, MemoryModuleType<T> type, Object who) {
        if (b.checkMemory(type, MemoryStatus.VALUE_PRESENT) && b.getMemory(type).filter(v -> v.equals(who)).isPresent()) {
            b.eraseMemory(type);
            return true;
        }
        return false;
    }
}
