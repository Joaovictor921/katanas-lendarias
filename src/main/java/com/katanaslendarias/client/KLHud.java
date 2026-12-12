package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.net.PowerPayloads;
import com.katanaslendarias.net.UltPayloads;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Keys (X dash, B/N powers, V ultimate) and the ability buttons in the bottom-left corner, laid out like Vanguard's HUD:
 * round frames (dark while recharging, gold when ready), radial cooldown sweep with seconds, and the key on a keycap.
 */
@EventBusSubscriber(modid = KatanasLendarias.MODID, value = Dist.CLIENT)
public final class KLHud {
    private static final String CAT = "key.categories.katanaslendarias";
    public static final KeyMapping DASH = new KeyMapping("key.katanaslendarias.dash", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CAT);
    public static final KeyMapping POWER_A = new KeyMapping("key.katanaslendarias.power_a", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CAT);
    public static final KeyMapping POWER_B = new KeyMapping("key.katanaslendarias.power_b", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CAT);
    public static final KeyMapping ULTIMATE = new KeyMapping("key.katanaslendarias.ultimate", net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CAT);
    /** powers of the armour, in order */
    public static final KeyMapping[] ARMOR = {armorKey("a", GLFW.GLFW_KEY_Z), armorKey("b", GLFW.GLFW_KEY_H), armorKey("c", GLFW.GLFW_KEY_J), armorKey("d", GLFW.GLFW_KEY_I)};
    private static final String[] THEMES = {"aurum", "crimson", "storm", "void", "purple", "atomic", "frost", "inferno", "silent", "gravity", "terra", "dominion", "wind", "tide", "titan", "shadow", "nature", "dragon", "crystal", "venom", "lunar"};

    private static float charge;
    /** client game time at which the in-air target choice ends (0 = not choosing) */
    private static long aimEnd;
    /** the enemy under the reticle while choosing, or -1 */
    private static int candidate = -1;
    private static final long[] END = new long[7];
    private static final int[] TOTAL = {1, 1, 1, 1, 1, 1, 1};
    private static final int[] FLASH = {-100, -100, -100, -100, -100, -100, -100, -100};
    private static final boolean[] WAS_READY = {true, true, true, true, true, true, true, true};

    private KLHud() {
    }

    private static KeyMapping armorKey(String id, int key) {
        return new KeyMapping("key.katanaslendarias.armor_" + id, net.neoforged.neoforge.client.settings.KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, key, CAT);
    }

    public static void sync(float c, int aim) {
        charge = c;
        Minecraft mc = Minecraft.getInstance();
        aimEnd = aim > 0 && mc.level != null ? mc.level.getGameTime() + aim : 0;
        if (aim <= 0) {
            candidate = -1;
        }
    }

    public static boolean aiming() {
        Minecraft mc = Minecraft.getInstance();
        return aimEnd > 0 && mc.level != null && mc.level.getGameTime() < aimEnd;
    }

    /** releases the ultimate on the enemy under the reticle (or the point you are looking at) */
    public static void release() {
        PacketDistributor.sendToServer(new UltPayloads.Request(candidate >= 0 ? candidate : -2));
        aimEnd = 0;
        candidate = -1;
    }

    public static void cooldown(int slot, int left, int total) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && slot >= 0 && slot < 7) {
            END[slot] = mc.level.getGameTime() + left;
            TOTAL[slot] = Math.max(1, total);
        }
    }

    @EventBusSubscriber(modid = KatanasLendarias.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Keys {
        private Keys() {
        }

        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(DASH);
            event.register(POWER_A);
            event.register(POWER_B);
            event.register(ULTIMATE);
            for (KeyMapping k : ARMOR) {
                event.register(k);
            }
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            return;
        }
        boolean katana = mc.player.getMainHandItem().getItem() instanceof KatanaItem;
        while (DASH.consumeClick()) {
            if (katana) {
                PacketDistributor.sendToServer(new PowerPayloads.Request(0));
            }
        }
        while (POWER_A.consumeClick()) {
            if (katana) {
                PacketDistributor.sendToServer(new PowerPayloads.Request(1));
            }
        }
        while (POWER_B.consumeClick()) {
            if (katana) {
                PacketDistributor.sendToServer(new PowerPayloads.Request(2));
            }
        }
        for (int i = 0; i < ARMOR.length; i++) {
            while (ARMOR[i].consumeClick()) {
                PacketDistributor.sendToServer(new PowerPayloads.Request(3 + i));
            }
        }
        while (ULTIMATE.consumeClick()) {
            if (aiming()) {
                release();
            } else if (katana) {
                PacketDistributor.sendToServer(new UltPayloads.Request(-1));
            }
        }
        if (aiming()) {
            LivingEntity t = pick(mc);
            int id = t != null ? t.getId() : -1;
            if (id != candidate && id >= 0) {
                mc.player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.8F);
            }
            candidate = id;
        }
    }

    /** the living thing under the crosshair, or the one closest to it within a narrow cone */
    private static LivingEntity pick(Minecraft mc) {
        if (mc.crosshairPickEntity instanceof LivingEntity le && le.isAlive()) {
            return le;
        }
        Vec3 eye = mc.player.getEyePosition();
        Vec3 look = mc.player.getLookAngle();
        LivingEntity best = null;
        double bestDot = 0.95;
        for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(48), e -> e != mc.player && e.isAlive())) {
            double dot = e.position().add(0, e.getBbHeight() * 0.5, 0).subtract(eye).normalize().dot(look);
            if (dot > bestDot && mc.player.hasLineOfSight(e)) {
                bestDot = dot;
                best = e;
            }
        }
        return best;
    }

    /** soft aim assist: the camera leans on the enemy under the reticle while choosing */
    @SubscribeEvent
    public static void follow(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!aiming() || candidate < 0 || mc.player == null || !(mc.level.getEntity(candidate) instanceof LivingEntity t)) {
            return;
        }
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        Vec3 d = t.getPosition(pt).add(0, t.getBbHeight() * 0.6, 0).subtract(mc.player.getEyePosition(pt));
        float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90.0F;
        float pitch = (float) -(Mth.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)) * Mth.RAD_TO_DEG);
        float y = Mth.rotLerp(0.12F, mc.player.getYRot(), yaw);
        float x = Mth.lerp(0.12F, mc.player.getXRot(), pitch);
        mc.player.setYRot(y);
        mc.player.yRotO = y;
        mc.player.setXRot(x);
        mc.player.xRotO = x;
    }

    /** left click while choosing releases the ultimate */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void click(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (!aiming() || mc.player == null || mc.screen != null || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT || event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        event.setCanceled(true);
        release();
    }

    private static void reticle(GuiGraphics g, Minecraft mc) {
        if (!aiming()) {
            return;
        }
        LivingEntity t = candidate >= 0 && mc.level.getEntity(candidate) instanceof LivingEntity le ? le : null;
        int cx = g.guiWidth() / 2;
        int cy = g.guiHeight() / 2;
        float time = mc.player.tickCount + mc.getTimer().getGameTimeDeltaPartialTick(true);
        int s = (t != null ? 11 : 16) + Math.round(2 * Mth.sin(time * 0.4F));
        int c = t != null ? 0xFFFF3A4A : 0xCCFFFFFF;
        int l = 5;
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sy = -1; sy <= 1; sy += 2) {
                int x = cx + sx * s;
                int y = cy + sy * s;
                g.fill(Math.min(x, x - sx * l), y, Math.max(x, x - sx * l) + 1, y + 1, c);
                g.fill(x, Math.min(y, y - sy * l), x + 1, Math.max(y, y - sy * l) + 1, c);
            }
        }
        g.fill(cx, cy, cx + 1, cy + 1, c);
        int secs = (int) Math.ceil((aimEnd - mc.level.getGameTime()) / 20.0);
        if (t != null) {
            g.drawCenteredString(mc.font, t.getDisplayName(), cx, cy + s + 6, 0xFFFFFFFF);
        }
        g.drawCenteredString(mc.font, Component.translatable("hud.katanaslendarias.aim_hint", secs), cx, cy + s + 17, 0xFFFFD27A);
    }

    private static ResourceLocation tex(String name) {
        return KatanasLendarias.id("textures/gui/hud/" + name + ".png");
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        armor(g, mc, mc.player.getMainHandItem().getItem() instanceof KatanaItem ? 64 : 34);
        if (!(mc.player.getMainHandItem().getItem() instanceof KatanaItem katana)) {
            return;
        }
        reticle(g, mc);
        String th = THEMES[katana.theme().ordinal()];
        long now = mc.level.getGameTime();
        int x = 8;
        int y = g.guiHeight() - 34;
        String[] icons = {"dash", th + "_a", th + "_b"};
        KeyMapping[] keys = {DASH, POWER_A, POWER_B};
        for (int i = 0; i < 3; i++) {
            int left = (int) Math.max(0, END[i] - now);
            slot(g, mc, i, x, y, icons[i], left, TOTAL[i], keys[i], false);
            x += 27;
        }
        boolean full = mc.player.isCreative() || charge >= 100.0F;
        int missing = full ? 0 : Math.round(100 - charge);
        slot(g, mc, 3, x, y, th + "_ult", missing, 100, ULTIMATE, true);
    }

    /** powers of the full armour set, and the time left in the air */
    private static void armor(GuiGraphics g, Minecraft mc, int up) {
        ArmorSet set = ArmorSet.worn(mc.player);
        if (set == null) {
            return;
        }
        long now = mc.level.getGameTime();
        int x = 8, y = g.guiHeight() - up;
        for (int i = 0; i < set.powers(); i++) {
            int left = (int) Math.max(0, END[3 + i] - now);
            slot(g, mc, 4 + i, x + i * 27, y, "armor_" + set.id() + "_" + i, left, Math.max(TOTAL[3 + i], 1), ARMOR[i], false);
        }
        float air = SamuraiClient.flightLeft(mc.player, mc.getTimer().getGameTimeDeltaPartialTick(false));
        if (air > 0) {
            int w = 82, cx = g.guiWidth() / 2 - w / 2, cy = g.guiHeight() - 62;
            float[] c = {set.theme.primary.x, set.theme.primary.y, set.theme.primary.z};
            int col = 0xFF000000 | (int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255);
            g.fill(cx - 1, cy - 1, cx + w + 1, cy + 4, 0xA0000000);
            g.fill(cx, cy, cx + Math.round(w * air), cy + 3, air < 0.2F && now % 6 < 3 ? 0xFFFFFFFF : col);
        }
    }

    private static void slot(GuiGraphics g, Minecraft mc, int id, int x, int y, String icon, int left, int total, KeyMapping key, boolean ult) {
        int ticks = mc.player.tickCount;
        boolean ready = left <= 0;
        if (ready && !WAS_READY[id]) {
            FLASH[id] = ticks;
        }
        WAS_READY[id] = ready;
        boolean flash = ticks - FLASH[id] < 12 && (ticks - FLASH[id]) / 3 % 2 == 0;
        String frame = !ready ? "frame_idle" : (ult ? "frame_ult" : "frame_ready");
        if (flash) {
            frame = "frame_flash";
        }
        g.blit(tex(frame), x, y, 0, 0, 24, 24, 24, 24);
        g.blit(tex(icon), x + 4, y + 4, 0, 0, 16, 16, 16, 16);
        if (!ready && total > 0) {
            float frac = Mth.clamp((float) left / total, 0.0F, 1.0F);
            for (int cy = 0; cy < 8; cy++) {
                for (int cx = 0; cx < 8; cx++) {
                    float dx = cx - 3.5F, dy = cy - 3.5F;
                    if (dx * dx + dy * dy <= 17.5F) {
                        float ang = (float) Math.atan2(dx, -dy);
                        if (ang < 0) {
                            ang += (float) (Math.PI * 2);
                        }
                        if (ang / (float) (Math.PI * 2) < frac) {
                            g.fill(x + 4 + cx * 2, y + 4 + cy * 2, x + 6 + cx * 2, y + 6 + cy * 2, 0xB4000000);
                        }
                    }
                }
            }
            String t = ult ? (100 - left) + "%" : String.valueOf((left + 19) / 20);
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.drawCenteredString(mc.font, t, x + 12, y + 8, 0xFFFFFFFF);
            g.pose().popPose();
        }
        keycap(g, mc, x + 24, y + 25, key);
    }

    private static void keycap(GuiGraphics g, Minecraft mc, int right, int bottom, KeyMapping k) {
        String label = k.isUnbound() ? "-" : k.getTranslatedKeyMessage().getString();
        if (label.length() > 4) {
            label = label.substring(0, 4);
        }
        label = label.toUpperCase(Locale.ROOT);
        boolean small = label.length() > 1;
        float sc = small ? 0.5F : 1.0F;
        int tw = Math.max(1, Math.round(mc.font.width(label) * sc));
        int w = Math.max(7, tw + 3);
        int h = small ? 7 : 10;
        int x0 = right - w, y0 = bottom - h;
        g.pose().pushPose();
        g.pose().translate(0, 0, 210);
        g.fill(x0, y0, right, bottom, 0xFF1A1A12);
        g.fill(x0 + 1, y0 + 1, right - 1, bottom - 1, 0xFFCFC8BA);
        g.fill(x0 + 1, bottom - 2, right - 1, bottom - 1, 0xFF8E8678);
        g.pose().translate(x0 + (w - tw) / 2.0F + (small ? 0.25F : 0.5F), y0 + 1.5F, 0);
        g.pose().scale(sc, sc, 1);
        g.drawString(mc.font, label, 0, 0, 0xFF22201A, false);
        g.pose().popPose();
    }
}
