package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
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
    public static final KeyMapping DASH = new KeyMapping("key.katanaslendarias.dash", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X, CAT);
    public static final KeyMapping POWER_A = new KeyMapping("key.katanaslendarias.power_a", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CAT);
    public static final KeyMapping POWER_B = new KeyMapping("key.katanaslendarias.power_b", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CAT);
    public static final KeyMapping ULTIMATE = new KeyMapping("key.katanaslendarias.ultimate", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CAT);
    private static final String[] THEMES = {"aurum", "crimson", "storm", "void", "purple", "atomic"};

    private static float charge;
    private static final long[] END = new long[3];
    private static final int[] TOTAL = {1, 1, 1};
    private static final int[] FLASH = {-100, -100, -100, -100};
    private static final boolean[] WAS_READY = {true, true, true, true};

    private KLHud() {
    }

    public static void setCharge(float c) {
        charge = c;
    }

    public static void cooldown(int slot, int left, int total) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && slot >= 0 && slot < 3) {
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
        while (ULTIMATE.consumeClick()) {
            if (katana) {
                PacketDistributor.sendToServer(new UltPayloads.Request());
            }
        }
    }

    private static ResourceLocation tex(String name) {
        return KatanasLendarias.id("textures/gui/hud/" + name + ".png");
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || !(mc.player.getMainHandItem().getItem() instanceof KatanaItem katana)) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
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
