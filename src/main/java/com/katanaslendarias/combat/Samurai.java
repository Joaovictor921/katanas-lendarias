package com.katanaslendarias.combat;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.net.SamuraiPayload;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.AttackAnimation;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

/** The scabbard: the katana rests at the hip, comes out with the first cut and goes back some seconds after the last one. */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
public final class Samurai {
    /** ticks without fighting before the blade goes home */
    private static final int CALM = 90;
    /** ticks from the start of each sheathing animation to the click */
    private static final int LONG = 51, QUICK = 15;
    private static final Map<Player, State> STATES = new WeakHashMap<>();

    static final class State {
        boolean drawn;
        long last, home;
        int still;
        double lx, lz;
        Item held;
        int carried = -2;
        int flight = -1, flightTicks, flown;
        com.katanaslendarias.armor.ArmorSet worn;
        float ceiling;
    }

    private Samurai() {
    }

    static State state(Player p) {
        return STATES.computeIfAbsent(p, k -> new State());
    }

    /** true while the katana rests in its scabbard (server: own state, client: what the server sent) */
    public static boolean sheathed(LivingEntity e) {
        if (!(e instanceof Player p)) {
            return false;
        }
        return p.level().isClientSide ? !com.katanaslendarias.client.SamuraiClient.drawn(p) : !state(p).drawn;
    }

    /** called once at start-up: every attack animation draws the blade */
    public static void init() {
        EpicFightEventHooks.Animation.START_ACTION.registerEvent(event -> {
            if (event.getEntityPatch() instanceof ServerPlayerPatch patch && event.getAnimation().get() instanceof AttackAnimation) {
                fight(patch.getOriginal());
            }
        });
    }

    public static void fight(ServerPlayer p) {
        if (!(p.getMainHandItem().getItem() instanceof KatanaItem)) {
            return;
        }
        State s = state(p);
        s.last = p.level().getGameTime();
        s.home = 0;
        if (!s.drawn) {
            set(p, s, true);
        }
    }

    private static void set(ServerPlayer p, State s, boolean drawn) {
        s.drawn = drawn;
        send(p, s);
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (patch != null) {
            patch.modifyLivingMotionByCurrentItem(false);
        }
    }

    private static SamuraiPayload payload(ServerPlayer p, State s) {
        return new SamuraiPayload(p.getId(), Math.max(-1, s.carried), s.drawn, s.flight, s.flightTicks, s.ceiling);
    }

    static void send(ServerPlayer p, State s) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, payload(p, s));
    }

    private static int carried(ServerPlayer p) {
        if (p.getMainHandItem().getItem() instanceof KatanaItem k) {
            return k.theme().ordinal();
        }
        for (int i = 0; i < 9; i++) {
            if (p.getInventory().getItem(i).getItem() instanceof KatanaItem k) {
                return k.theme().ordinal();
            }
        }
        return p.getOffhandItem().getItem() instanceof KatanaItem k ? k.theme().ordinal() : -1;
    }

    private static void play(ServerPlayerPatch patch, AnimationManager.AnimationAccessor<?> anim) {
        patch.playAnimationSynchronized((AnimationManager.AnimationAccessor) anim, 0.0F);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) {
            return;
        }
        State s = state(p);
        Item held = p.getMainHandItem().getItem();
        int carried = carried(p);
        boolean katana = held instanceof KatanaItem;
        if (held != s.held) {
            s.held = held;
            s.home = 0;
            s.carried = carried;
            set(p, s, false);
        } else if (carried != s.carried) {
            s.carried = carried;
            send(p, s);
        }
        if (!katana || !s.drawn) {
            return;
        }
        long now = p.level().getGameTime();
        double dx = p.getX() - s.lx, dz = p.getZ() - s.lz;
        s.lx = p.getX();
        s.lz = p.getZ();
        s.still = dx * dx + dz * dz < 1.0E-4 && p.onGround() ? s.still + 1 : 0;
        ServerPlayerPatch patch = EpicFightCapabilities.getEntityPatch(p, ServerPlayerPatch.class);
        if (patch == null) {
            return;
        }
        if (s.home > 0) {
            if (now >= s.home) {
                s.home = 0;
                set(p, s, false);
            } else if (s.still == 0 && s.home - now > QUICK + 2) {
                // walking away in the middle of it: finish with the short version
                s.home = now + QUICK;
                play(patch, KLAnimations.SHEATHE_QUICK);
            }
            return;
        }
        boolean busy = KLUltimates.inUltimate(p) || patch.getEntityState().inaction() || p.isUsingItem() || s.flight >= 0 || p.isPassenger();
        if (busy) {
            s.last = Math.max(s.last, now - CALM + 20);
            return;
        }
        if (now - s.last < CALM) {
            return;
        }
        if (!patch.isEpicFightMode()) {
            set(p, s, false);
        } else if (s.still >= 6) {
            s.home = now + LONG;
            play(patch, KLAnimations.SHEATHE);
        } else if (now - s.last > CALM + 30) {
            s.home = now + QUICK;
            play(patch, KLAnimations.SHEATHE_QUICK);
        }
    }

    /** a blow received keeps the blade out */
    @SubscribeEvent
    public static void hurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            State s = state(p);
            s.last = p.level().getGameTime();
            s.home = 0;
        }
    }

    @SubscribeEvent
    public static void track(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer seen && event.getEntity() instanceof ServerPlayer viewer) {
            PacketDistributor.sendToPlayer(viewer, payload(seen, state(seen)));
        }
    }

    @SubscribeEvent
    public static void join(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            send(p, state(p));
        }
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            send(p, state(p));
        }
    }

    @SubscribeEvent
    public static void travel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            send(p, state(p));
        }
    }
}
