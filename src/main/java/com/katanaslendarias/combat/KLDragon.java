package com.katanaslendarias.combat;

import com.katanaslendarias.KatanasLendarias;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * The dragon of the Dragon Katana ultimate: a real dragon flies in circles above the target, spitting fireballs,
 * and leaves when the ultimate ends. It is invulnerable, never targeted by katana powers and never saved with the world.
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
public final class KLDragon {
    public static final String TAG = "katanaslendarias_summon";
    private static final Map<UUID, Integer> BY_OWNER = new HashMap<>();
    private static final Set<UUID> ALIVE = new HashSet<>();

    private KLDragon() {
    }

    public static void summon(ServerLevel level, LivingEntity owner, Vec3 center, int ticks) {
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        if (dragon == null) {
            return;
        }
        Vec3 start = orbit(center, 0);
        dragon.moveTo(start.x, start.y, start.z, 0, 0);
        dragon.setInvulnerable(true);
        dragon.setSilent(false);
        dragon.addTag(TAG);
        dragon.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
        ALIVE.add(dragon.getUUID());
        level.addFreshEntity(dragon);
        BY_OWNER.put(owner.getUUID(), dragon.getId());
        for (int t = 1; t <= ticks; t++) {
            final int tt = t;
            KLPowers.later(level, t, () -> {
                if (!dragon.isAlive()) {
                    return;
                }
                Vec3 p = orbit(center, tt);
                Vec3 next = orbit(center, tt + 1);
                Vec3 d = next.subtract(p);
                float yaw = (float) (Mth.atan2(d.x, -d.z) * Mth.RAD_TO_DEG);
                dragon.setDeltaMovement(Vec3.ZERO);
                dragon.moveTo(p.x, p.y, p.z, yaw, 0);
                dragon.setYHeadRot(yaw);
            });
        }
        KLPowers.later(level, ticks + 20, () -> {
            ALIVE.remove(dragon.getUUID());
            dragon.discard();
            BY_OWNER.remove(owner.getUUID());
        });
    }

    /** a slow circle 20 blocks wide, 18 blocks above the target */
    private static Vec3 orbit(Vec3 c, int t) {
        double a = t * 0.045;
        return c.add(Math.cos(a) * 20, 18 + Math.sin(t * 0.05) * 2, Math.sin(a) * 20);
    }

    /** where the dragon's head is (for the fireballs), or null if it is gone */
    @Nullable
    public static Vec3 mouth(ServerLevel level, LivingEntity owner) {
        Integer id = BY_OWNER.get(owner.getUUID());
        if (id != null && level.getEntity(id) instanceof EnderDragon dragon && dragon.isAlive()) {
            return dragon.head.position();
        }
        return null;
    }

    /** a summoned dragon left behind by a crash or a reload is removed instead of staying in the world */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity().getTags().contains(TAG) && !ALIVE.contains(event.getEntity().getUUID())) {
            event.setCanceled(true);
        }
    }
}
