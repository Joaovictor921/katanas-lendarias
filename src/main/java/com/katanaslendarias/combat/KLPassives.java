package com.katanaslendarias.combat;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.KLNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** Every katana's normal hits carry their own effect, so no two blades attack alike. */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
public final class KLPassives {
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static boolean busy;

    private KLPassives() {
    }

    @SubscribeEvent
    public static void onHit(LivingDamageEvent.Post event) {
        if (busy || !(event.getSource().getEntity() instanceof LivingEntity a) || event.getSource().getDirectEntity() != a
            || !(a.getMainHandItem().getItem() instanceof KatanaItem katana) || !(a.level() instanceof ServerLevel level)) {
            return;
        }
        LivingEntity t = event.getEntity();
        if (t == a || !t.isAlive()) {
            return;
        }
        float dealt = event.getNewDamage();
        Theme th = katana.theme();
        Vec3 c = t.position().add(0, t.getBbHeight() * 0.5, 0);
        busy = true;
        try {
            switch (th) {
                case AURUM -> {
                    if (a.getRandom().nextFloat() < 0.2F) {
                        KLNetwork.fx(level, STREAK, c.add(0, 8, 0), c, 0.2F, 0, th, 6);
                        KLEffects.hurt(a, t, dealt * 0.4F);
                    }
                }
                case CRIMSON -> a.heal(dealt * 0.12F);
                case STORM -> {
                    if (a.getRandom().nextFloat() < 0.25F) {
                        for (LivingEntity x : KLEffects.enemiesAround(a, c, 5)) {
                            if (x != t) {
                                KLNetwork.fx(level, LIGHTNING, c, x.position().add(0, 1, 0), 0, 0, th, 6);
                                KLEffects.hurt(a, x, dealt * 0.5F);
                                break;
                            }
                        }
                    }
                }
                case VOID -> t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
                case PURPLE -> {
                    Vec3 d = t.position().subtract(a.position()).normalize().scale(a.tickCount % 2 == 0 ? 0.6 : -0.4);
                    t.setDeltaMovement(d.x, 0.1, d.z);
                    t.hurtMarked = true;
                }
                case ATOMIC -> t.addEffect(new MobEffectInstance(MobEffects.POISON, 40, 0));
                case FROST -> {
                    t.setTicksFrozen(Math.max(t.getTicksFrozen(), 120));
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                }
                case INFERNO -> t.igniteForSeconds(3);
                case SILENT -> {
                    if (a.getRandom().nextFloat() < 0.2F) {
                        KLNetwork.fx(level, GATE, c.add(0, 2.5, 0), UP, 0.8F, 0, th, 10);
                        KLEffects.hurt(a, t, dealt * 0.35F);
                    }
                }
                case GRAVITY -> {
                    t.setDeltaMovement(t.getDeltaMovement().x, 0.45, t.getDeltaMovement().z);
                    t.hurtMarked = true;
                }
                case TERRA -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
                case DOMINION -> {
                    if (a.getAbsorptionAmount() < 4.0F) {
                        a.setAbsorptionAmount(Math.min(4.0F, a.getAbsorptionAmount() + 0.5F));
                    }
                }
                case WIND -> {
                    Vec3 d = t.position().subtract(a.position()).normalize().scale(1.1);
                    t.setDeltaMovement(d.x, 0.35, d.z);
                    t.hurtMarked = true;
                }
                case TIDE -> {
                    if (t.isInWaterOrRain()) {
                        KLEffects.hurt(a, t, dealt * 0.3F);
                    }
                    t.clearFire();
                }
                case TITAN -> {
                    if (t.getArmorValue() > 0) {
                        KLEffects.hurt(a, t, Math.min(t.getArmorValue(), 10) * 0.25F);
                    }
                }
                case SHADOW -> {
                    boolean behind = t.getLookAngle().dot(a.position().subtract(t.position()).normalize()) < -0.3;
                    if (behind || a.isInvisible()) {
                        KLEffects.hurt(a, t, dealt * 0.5F);
                        t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0));
                    }
                }
                case NATURE -> a.heal(1.0F);
                case DRAGON -> {
                    t.igniteForSeconds(5);
                    if (a.getRandom().nextFloat() < 0.15F) {
                        KLNetwork.fx(level, DOME, c, UP, 2.5F, 0, th, 10);
                        for (LivingEntity x : KLEffects.enemiesAround(a, c, 2.5)) {
                            KLEffects.hurt(a, x, dealt * 0.5F);
                        }
                    }
                }
                case CRYSTAL -> {
                    if (a.getRandom().nextFloat() < 0.2F) {
                        KLNetwork.fx(level, SPARKS, c, UP, 20, 0.6F, th, 10);
                        KLEffects.hurt(a, t, dealt * 0.4F);
                        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1));
                    }
                }
                case VENOM -> {
                    MobEffectInstance cur = t.getEffect(MobEffects.POISON);
                    int amp = cur == null ? 0 : Math.min(2, cur.getAmplifier() + 1);
                    t.addEffect(new MobEffectInstance(MobEffects.POISON, 80, amp));
                }
                case LUNAR -> {
                    if (level.isNight()) {
                        KLEffects.hurt(a, t, dealt * 0.3F);
                    } else if (a.getRandom().nextFloat() < 0.15F) {
                        t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 0));
                    }
                }
                default -> {
                }
            }
        } finally {
            busy = false;
        }
    }
}
