package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import com.katanaslendarias.client.armor.SamuraiModels;
import com.katanaslendarias.combat.KLAnimations;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.item.SamuraiArmorItem;
import com.katanaslendarias.item.Theme;
import com.katanaslendarias.net.SamuraiPayload;
import com.katanaslendarias.registry.KLArmor;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.client.event.EpicFightClientEventHooks;
import yesman.epicfight.client.renderer.patched.entity.PatchedLivingEntityRenderer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;
import yesman.epicfight.gameasset.Animations;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Client side of the scabbard and of the armours: what every visible player carries, wears and flies with. */
public final class SamuraiClient {
    /** last state received of a player */
    private static final class Seen {
        int katana = -1;
        boolean drawn;
        int flight = -1;
        long flightEnd;
        int flightTotal = 1;
        float ceiling;
        boolean motions;
    }

    private static final Map<Integer, Seen> SEEN = new HashMap<>();

    private SamuraiClient() {
    }

    /** Epic Fight hooks have to be in place before its renderers are built */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void init() {
        EpicFightClientEventHooks.Registry.PATCHED_ITEM.registerEvent(e -> e.addItemRenderer(KatanasLendarias.id("katana"), KatanaRenderer::new));
        EpicFightClientEventHooks.Registry.MODIFY_PATCHED_ENTITY.registerEvent(e -> {
            if (e.get(EntityType.PLAYER) instanceof PatchedLivingEntityRenderer r) {
                r.addPatchedLayerAlways(HipLayer.class, new HipLayer.Patched());
            }
        });
    }

    public static void receive(SamuraiPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Seen s = SEEN.computeIfAbsent(p.entity(), k -> new Seen());
        s.katana = p.katana();
        s.drawn = p.drawn();
        if (p.flight() >= 0 && (s.flight < 0 || p.ticks() > s.flightTotal)) {
            s.flightTotal = Math.max(1, p.ticks());
        }
        s.flight = p.flight();
        s.flightEnd = mc.level.getGameTime() + p.ticks();
        s.ceiling = p.ceiling();
    }

    public static boolean drawn(Player p) {
        Seen s = SEEN.get(p.getId());
        return s != null && s.drawn;
    }

    /** theme of the katana at the hip, or null */
    static Theme carried(Player p) {
        if (p.getMainHandItem().getItem() instanceof KatanaItem k) {
            return k.theme();
        }
        Seen s = SEEN.get(p.getId());
        return s == null || s.katana < 0 ? null : Theme.byId(s.katana);
    }

    /** the set whose wings carry this player right now, or null */
    public static ArmorSet flying(Player p) {
        Seen s = SEEN.get(p.getId());
        return s == null || s.flight < 0 || p.level().getGameTime() > s.flightEnd + 10 ? null : ArmorSet.byId(s.flight);
    }

    /** fraction of the own flight that is left, 0 when not flying */
    static float flightLeft(LocalPlayer p, float partial) {
        Seen s = SEEN.get(p.getId());
        return s == null || flying(p) == null ? 0 : Math.clamp((s.flightEnd - p.level().getGameTime() - partial) / s.flightTotal, 0.0F, 1.0F);
    }

    public static ModelResourceLocation saya(Theme t) {
        return ModelResourceLocation.standalone(KatanasLendarias.id("saya/" + t.name().toLowerCase(Locale.ROOT)));
    }

    public static ModelResourceLocation hilt(Theme t) {
        return ModelResourceLocation.standalone(KatanasLendarias.id("hilt/" + t.name().toLowerCase(Locale.ROOT)));
    }

    @EventBusSubscriber(modid = KatanasLendarias.MODID, value = Dist.CLIENT)
    public static final class Game {
        private Game() {
        }

        /** the ceiling of a flight is soft: the wings simply cannot climb further */
        @SubscribeEvent
        public static void tick(ClientTickEvent.Post event) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.isPaused()) {
                return;
            }
            for (AbstractClientPlayer p : mc.level.players()) {
                wingMotions(p);
            }
            ownMist(mc.player);
            if (flying(mc.player) == null) {
                return;
            }
            double over = mc.player.getY() - SEEN.get(mc.player.getId()).ceiling;
            if (over > -1.5) {
                Vec3 v = mc.player.getDeltaMovement();
                double climb = over > 0 ? Math.min(v.y, -Math.min(0.35, over * 0.15)) : v.y > 0 ? v.y * (-over / 1.5) : v.y;
                mc.player.setDeltaMovement(v.x, climb, v.z);
            }
        }

        private static boolean veiled(net.minecraft.world.entity.Entity e) {
            return e instanceof AbstractClientPlayer p && p.isInvisible()
                && (ArmorSet.worn(p) == ArmorSet.KIRI || p.getMainHandItem().getItem() instanceof KatanaItem k && k.theme() == Theme.SHADOW);
        }

        /** the mist armour and the shadow katana hide everything: body, armour, scabbard and blade */
        @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST)
        public static void hide(net.neoforged.neoforge.client.event.RenderLivingEvent.Pre<?, ?> event) {
            if (veiled(event.getEntity())) {
                event.setCanceled(true);
            }
        }

        /** only you see the thin mist that marks where you are */
        private static void ownMist(LocalPlayer p) {
            if (veiled(p) && p.tickCount % 4 == 0) {
                com.katanaslendarias.client.fx.FxClient.spawn(new com.katanaslendarias.net.FxPayload(com.katanaslendarias.net.FxPayload.GHOST, p.position(), Vec3.ZERO, -1, ArmorSet.KIRI.ordinal(),
                    Theme.SILENT.palette(), 9));
            }
        }

        /** the armours hover and glide with their own body animations instead of Epic Fight's creative flight */
        private static void wingMotions(AbstractClientPlayer p) {
            boolean fly = flying(p) != null;
            Seen s = SEEN.get(p.getId());
            if (s == null || !fly && !s.motions) {
                return;
            }
            AbstractClientPlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(p, AbstractClientPlayerPatch.class);
            if (patch == null) {
                return;
            }
            var a = patch.getClientAnimator();
            if (fly != s.motions || fly && a.getLivingMotion(LivingMotions.CREATIVE_IDLE) != KLAnimations.FLY_HOVER) {
                a.addLivingAnimation(LivingMotions.CREATIVE_IDLE, fly ? KLAnimations.FLY_HOVER : Animations.BIPED_CREATIVE_IDLE);
                a.addLivingAnimation(LivingMotions.CREATIVE_FLY, fly ? KLAnimations.FLY_GLIDE : Animations.BIPED_CREATIVE_FLYING);
                s.motions = fly;
            }
        }

        @SubscribeEvent
        public static void quit(ClientPlayerNetworkEvent.LoggingOut event) {
            SEEN.clear();
        }
    }

    @EventBusSubscriber(modid = KatanasLendarias.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        private Setup() {
        }

        @SubscribeEvent
        public static void models(ModelEvent.RegisterAdditional event) {
            for (Theme t : Theme.values()) {
                event.register(saya(t));
                event.register(hilt(t));
            }
        }

        @SubscribeEvent
        public static void layers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer r) {
                    r.addLayer(new HipLayer(r));
                }
            }
        }

        @SubscribeEvent
        public static void armour(RegisterClientExtensionsEvent event) {
            IClientItemExtensions ext = new IClientItemExtensions() {
                @Override
                public HumanoidModel<?> getHumanoidArmorModel(LivingEntity e, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                    return stack.getItem() instanceof SamuraiArmorItem a ? SamuraiModels.model(a.set(), slot) : original;
                }
            };
            for (var pieces : KLArmor.PIECES.values()) {
                for (var piece : pieces.values()) {
                    event.registerItem(ext, piece.get());
                }
            }
        }
    }
}
