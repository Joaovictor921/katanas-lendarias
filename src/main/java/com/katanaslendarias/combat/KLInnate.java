package com.katanaslendarias.combat;

import static com.katanaslendarias.net.FxPayload.*;

import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.KLNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** The unique innate skill (hold attack) of each newer katana: one charge beat and one unique strike. */
public final class KLInnate {
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private KLInnate() {
    }

    private static void fx(ServerLevel l, int kind, Vec3 pos, Vec3 vec, float a, float b, Theme t, int life) {
        KLNetwork.fx(l, kind, pos, vec, a, b, t, life);
    }

    private static void sound(ServerLevel l, Vec3 at, SoundEvent s, float v, float pitch) {
        l.playSound(null, at.x, at.y, at.z, s, SoundSource.PLAYERS, v, pitch);
    }

    private static float dmg(LivingEntity e, float mult) {
        return KLEffects.baseDamage(e) * mult;
    }

    public static void charge(LivingEntityPatch<?> patch, Theme t) {
        LivingEntity e = patch.getOriginal();
        if (!(e.level() instanceof ServerLevel level)) {
            return;
        }
        fx(level, AURA, e.position(), UP, 1.0F, 0, t, 24);
        fx(level, RING, e.position().add(0, 0.1, 0), UP, 3.0F, 0, t, 12);
        sound(level, e.position(), SoundEvents.BEACON_POWER_SELECT, 0.8F, 1.5F);
    }

    public static void strike(LivingEntityPatch<?> patch, Theme t) {
        LivingEntity e = patch.getOriginal();
        if (!(e.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 f = KLEffects.forward(e);
        Vec3 p = e.position();
        Vec3 front = p.add(f.scale(4)).add(0, 1, 0);
        switch (t) {
            case PURPLE -> {
                // blue and red collide in front of you: the merge erases everything in a line
                Vec3 l = front.add(-f.z * 2.5, 0, f.x * 2.5);
                Vec3 r = front.add(f.z * 2.5, 0, -f.x * 2.5);
                fx(level, SUN, l, front, 0.6F, 0.5F, Theme.STORM, 8);
                fx(level, SUN, r, front, 0.6F, 0.5F, Theme.CRIMSON, 8);
                Vec3 end = front.add(f.scale(16));
                KLPowers.later(level, 6, () -> {
                    fx(level, SUN, front, end, 1.4F, 0.6F, Theme.PURPLE, 10);
                    fx(level, STREAK, front, end, 1.2F, 0, Theme.PURPLE, 12);
                    for (LivingEntity x : KLEffects.enemiesAround(e, front.add(f.scale(8)), 9)) {
                        KLEffects.hurt(e, x, dmg(e, 2.4F));
                        x.setDeltaMovement(f.x * 1.6, 0.4, f.z * 1.6);
                        x.hurtMarked = true;
                    }
                    sound(level, front, SoundEvents.WARDEN_SONIC_BOOM, 1.2F, 1.2F);
                });
            }
            case ATOMIC -> {
                fx(level, PILLAR, p, UP, 18.0F, 1.2F, Theme.ATOMIC, 24);
                fx(level, DOME, p, UP, 7.0F, 0, Theme.ATOMIC, 16);
                for (LivingEntity x : KLEffects.damageArea(e, p, 7, 2.0F)) {
                    x.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
                    x.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
                }
                KLTerrain.crater(level, p.add(f.scale(3)), 3.5, Theme.ATOMIC);
                sound(level, p, SoundEvents.GENERIC_EXPLODE.value(), 1.5F, 1.4F);
            }
            case FROST -> {
                for (int i = 1; i <= 6; i++) {
                    final int k = i;
                    KLPowers.later(level, i * 2, () -> {
                        Vec3 at = p.add(f.scale(k * 1.8));
                        fx(level, PILLAR, at.add(0, -1, 0), UP, 3.0F + k * 0.4F, 0.7F, Theme.FROST, 30);
                        for (LivingEntity x : KLEffects.damageArea(e, at, 2.0, 0.6F)) {
                            x.setTicksFrozen(Math.max(x.getTicksFrozen(), 200));
                            x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 4));
                        }
                        sound(level, at, SoundEvents.GLASS_BREAK, 1.0F, 0.6F + k * 0.1F);
                    });
                }
            }
            case INFERNO -> {
                Vec3 to = p.add(f.scale(8)).add(0, 1, 0);
                fx(level, STREAK, p.add(0, 1, 0), to, 0.9F, 0, Theme.INFERNO, 12);
                fx(level, SLASH, front, f, 3.5F, 0, Theme.INFERNO, 10);
                for (LivingEntity x : KLEffects.enemiesAround(e, p.add(f.scale(4)), 5)) {
                    KLEffects.hurt(e, x, dmg(e, 1.6F));
                    x.igniteForSeconds(8);
                }
                sound(level, p, SoundEvents.BLAZE_SHOOT, 1.5F, 0.7F);
            }
            case SILENT -> {
                for (int i = -1; i <= 1; i++) {
                    Vec3 g = p.add(0, 3.5, 0).add(-f.z * i * 2.5, 0, f.x * i * 2.5).subtract(f.scale(1.5));
                    fx(level, GATE, g, f, 1.6F, 0, Theme.SILENT, 30);
                    final Vec3 gg = g;
                    for (int k = 0; k < 3; k++) {
                        KLPowers.later(level, 4 + k * 4, () -> {
                            Vec3 at = front.add(f.scale(3));
                            fx(level, STREAK, gg, at, 0.12F, 0, Theme.SILENT, 6);
                            KLEffects.damageArea(e, at, 3.0, 0.45F);
                        });
                    }
                }
                sound(level, p, SoundEvents.AMETHYST_BLOCK_RESONATE, 2.0F, 0.7F);
            }
            case GRAVITY -> {
                fx(level, UPHEAVAL, front.add(0, -1, 0), Vec3.ZERO, 5.0F, 4.0F, Theme.GRAVITY, 24);
                for (LivingEntity x : KLEffects.enemiesAround(e, front, 9)) {
                    x.setDeltaMovement(0, 1.0, 0);
                    x.hurtMarked = true;
                }
                KLPowers.later(level, 14, () -> {
                    for (LivingEntity x : KLEffects.enemiesAround(e, front, 11)) {
                        x.setDeltaMovement(0, -3.0, 0);
                        x.hurtMarked = true;
                        KLEffects.hurt(e, x, dmg(e, 2.2F));
                    }
                    fx(level, RING, front.add(0, -0.8, 0), UP, 8.0F, 0, Theme.GRAVITY, 14);
                    sound(level, front, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.5F, 0.6F);
                });
            }
            case TERRA -> {
                for (int i = 1; i <= 5; i++) {
                    final int k = i;
                    KLPowers.later(level, i * 2, () -> {
                        Vec3 at = p.add(f.scale(k * 2.2));
                        fx(level, PILLAR, at.add(0, -1, 0), UP, 5.0F, 1.2F, Theme.TERRA, 16);
                        fx(level, SHAKE, at, UP, 0.6F, 0, Theme.TERRA, 0);
                        KLTerrain.crater(level, at, 1.8, Theme.TERRA);
                        for (LivingEntity x : KLEffects.damageArea(e, at, 2.4, 0.9F)) {
                            x.setDeltaMovement(x.getDeltaMovement().x, 1.0, x.getDeltaMovement().z);
                            x.hurtMarked = true;
                        }
                    });
                }
                sound(level, p, SoundEvents.DRIPSTONE_BLOCK_BREAK, 2.0F, 0.4F);
            }
            case DOMINION -> {
                for (int i = 0; i < 6; i++) {
                    final int k = i;
                    KLPowers.later(level, 2 + i * 3, () -> {
                        Vec3 from = p.add(Math.cos(k) * 2, 4, Math.sin(k) * 2);
                        Vec3 at = front.add(f.scale(2)).add(Math.sin(k * 2.1), -0.5, Math.cos(k * 1.7));
                        fx(level, SUN, from, at, 0.4F, 0.9F, Theme.DOMINION, 6);
                        KLEffects.damageArea(e, at, 2.2, 0.5F);
                    });
                }
                sound(level, p, SoundEvents.ILLUSIONER_CAST_SPELL, 1.2F, 0.9F);
            }
            case WIND -> {
                fx(level, SPIRAL, front, UP, 3.0F, 0, Theme.WIND, 30);
                for (int i = 0; i < 5; i++) {
                    KLPowers.later(level, i * 5, () -> {
                        for (LivingEntity x : KLEffects.damageArea(e, front, 4.5, 0.4F)) {
                            Vec3 to = front.subtract(x.position());
                            x.setDeltaMovement(-to.z * 0.2 + to.x * 0.15, 0.5, to.x * 0.2 + to.z * 0.15);
                            x.hurtMarked = true;
                        }
                    });
                }
                sound(level, front, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.5F, 0.7F);
            }
            case TIDE -> {
                fx(level, SLASH, front, f, 5.0F, 0, Theme.TIDE, 14);
                fx(level, RING, p.add(0, 0.2, 0), UP, 7.0F, 0, Theme.TIDE, 14);
                for (LivingEntity x : KLEffects.enemiesAround(e, p.add(f.scale(4)), 6.5)) {
                    KLEffects.hurt(e, x, dmg(e, 1.7F));
                    x.setDeltaMovement(f.x * 1.8, 0.5, f.z * 1.8);
                    x.hurtMarked = true;
                    x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
                }
                sound(level, p, SoundEvents.GENERIC_SPLASH, 2.0F, 0.7F);
            }
            case TITAN -> {
                Vec3 at = p.add(f.scale(6));
                Vec3 sky = at.add(0, 26, 0);
                fx(level, SUN, sky, at, 2.0F, 0.9F, Theme.TITAN, 10);
                KLPowers.later(level, 10, () -> {
                    fx(level, DOME, at, UP, 7.0F, 0, Theme.TITAN, 18);
                    fx(level, SHAKE, at, UP, 2.5F, 0, Theme.TITAN, 0);
                    KLEffects.damageArea(e, at, 6.5, 2.4F);
                    KLTerrain.crater(level, at, 4.5, Theme.TITAN);
                    sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 2.5F, 0.5F);
                });
            }
            case SHADOW -> {
                LivingEntity tgt = KLEffects.enemiesAround(e, front, 8).stream()
                    .min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(e))).orElse(null);
                if (tgt != null) {
                    Vec3 dir = new Vec3(tgt.getX() - e.getX(), 0, tgt.getZ() - e.getZ()).normalize();
                    Vec3 dest = tgt.position().add(dir.scale(1.4));
                    e.teleportTo(dest.x, dest.y, dest.z);
                    KLEffects.hurt(e, tgt, dmg(e, 2.2F));
                    tgt.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
                    fx(level, CUT_X, tgt.position().add(0, tgt.getBbHeight() * 0.55, 0), dir, 1.8F, 0, Theme.SHADOW, 12);
                }
                fx(level, STREAK, p.add(0, 1, 0), front, 0.5F, 0, Theme.SHADOW, 8);
                sound(level, p, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.5F);
            }
            case NATURE -> {
                for (int k = 0; k < 10; k++) {
                    double a = k * Math.PI / 5;
                    Vec3 at = p.add(Math.cos(a) * 4, -1, Math.sin(a) * 4);
                    fx(level, PILLAR, at, UP, 4.0F, 0.6F, Theme.NATURE, 20);
                }
                for (LivingEntity x : KLEffects.damageArea(e, p, 5.0, 1.0F)) {
                    x.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
                    x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 4));
                }
                sound(level, p, SoundEvents.SWEET_BERRY_BUSH_BREAK, 2.0F, 0.6F);
            }
            case DRAGON -> {
                for (int k = 0; k < 3; k++) {
                    final int kk = k;
                    KLPowers.later(level, k * 3, () -> {
                        fx(level, SLASH, front, f, 3.5F, (kk - 1) * 35.0F, Theme.DRAGON, 10);
                        for (LivingEntity x : KLEffects.damageArea(e, front, 3.5, 0.9F)) {
                            x.igniteForSeconds(6);
                        }
                    });
                }
                KLTerrain.crater(level, front, 2.0, Theme.DRAGON);
                sound(level, p, SoundEvents.ENDER_DRAGON_GROWL, 1.0F, 1.5F);
            }
            case CRYSTAL -> {
                for (int k = -2; k <= 2; k++) {
                    double a = k * 0.25;
                    Vec3 dir = new Vec3(f.x * Math.cos(a) - f.z * Math.sin(a), 0, f.x * Math.sin(a) + f.z * Math.cos(a));
                    Vec3 end = p.add(0, 1, 0).add(dir.scale(9));
                    fx(level, STREAK, p.add(0, 1, 0), end, 0.25F, 0, Theme.CRYSTAL, 8);
                    KLTerrain.crater(level, end.add(0, -1, 0), 1.3, Theme.CRYSTAL);
                    for (LivingEntity x : KLEffects.damageArea(e, end, 2.2, 0.6F)) {
                        x.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2));
                    }
                }
                sound(level, p, SoundEvents.AMETHYST_CLUSTER_BREAK, 2.0F, 0.7F);
            }
            case VENOM -> {
                for (int k = 0; k < 2; k++) {
                    final int kk = k;
                    KLPowers.later(level, k * 4, () -> {
                        fx(level, SLASH, front, f, 3.0F, kk == 0 ? 40.0F : -40.0F, Theme.VENOM, 10);
                        for (LivingEntity x : KLEffects.damageArea(e, front, 3.0, 1.0F)) {
                            x.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 2));
                        }
                    });
                }
                sound(level, p, SoundEvents.EVOKER_FANGS_ATTACK, 1.5F, 0.8F);
            }
            case LUNAR -> {
                for (int k = 1; k <= 6; k++) {
                    final int kk = k;
                    KLPowers.later(level, k * 2, () -> {
                        Vec3 at = p.add(0, 1, 0).add(f.scale(kk * 2.0));
                        fx(level, SLASH, at, f, 4.0F, 90.0F, Theme.LUNAR, 8);
                        for (LivingEntity x : KLEffects.damageArea(e, at, 2.5, 0.6F)) {
                            x.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 20, 0));
                        }
                    });
                }
                KLTerrain.trench(level, p.add(f.scale(2)), p.add(f.scale(12)), 1.4, Theme.LUNAR);
                sound(level, p, SoundEvents.BEACON_POWER_SELECT, 1.5F, 1.8F);
            }
            default -> {
            }
        }
    }
}
