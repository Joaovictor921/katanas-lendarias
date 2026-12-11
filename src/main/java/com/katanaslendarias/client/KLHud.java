package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.net.UltPayloads;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Ultimate key (V) and the ultimate charge bar above the hotbar. */
@EventBusSubscriber(modid = KatanasLendarias.MODID, value = Dist.CLIENT)
public final class KLHud {
    public static final KeyMapping ULTIMATE = new KeyMapping("key.katanaslendarias.ultimate", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V,
        "key.categories.katanaslendarias");
    private static float charge;
    private static float shown;

    private static final int[][] COLORS = {
        {0xFFFFC23A, 0xFFFFF6C8}, {0xFFE0102A, 0xFFFF8A96}, {0xFF55D8FF, 0xFFE6FBFF}, {0xFFA24CFF, 0xFFE9D2FF}};

    private KLHud() {
    }

    public static void setCharge(float c) {
        charge = c;
    }

    @EventBusSubscriber(modid = KatanasLendarias.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Keys {
        private Keys() {
        }

        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            event.register(ULTIMATE);
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        shown += (charge - shown) * 0.25F;
        while (ULTIMATE.consumeClick()) {
            if (mc.player.getMainHandItem().getItem() instanceof KatanaItem) {
                PacketDistributor.sendToServer(new UltPayloads.Request());
            }
        }
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !(mc.player.getMainHandItem().getItem() instanceof KatanaItem katana)) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        boolean creative = mc.player.isCreative();
        float k = creative ? 1.0F : Mth.clamp(shown / 100.0F, 0, 1);
        boolean full = creative || charge >= 100.0F;
        int[] col = COLORS[katana.theme().ordinal()];
        int w = 120, h = 6;
        int x = g.guiWidth() / 2 - w / 2;
        int y = g.guiHeight() - 60;
        float pulse = full ? 0.5F + 0.5F * Mth.sin((mc.player.tickCount + event.getPartialTick().getGameTimeDeltaPartialTick(false)) * 0.3F) : 0;
        if (full) {
            int ga = (int) (90 * pulse);
            g.fill(x - 3, y - 3, x + w + 3, y + h + 3, ga << 24 | (col[0] & 0xFFFFFF));
        }
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xC0000000);
        int fw = (int) (w * k);
        g.fill(x, y, x + fw, y + h, col[0]);
        g.fill(x, y, x + fw, y + 2, col[1]);
        String label = full ? "[" + ULTIMATE.getTranslatedKeyMessage().getString().toUpperCase() + "] " + Component.translatable("katanaslendarias.hud.ready").getString()
            : Component.translatable("katanaslendarias.hud.ultimate").getString() + " " + (int) (k * 100) + "%";
        int tw = mc.font.width(label);
        int tc = full ? (0xFF000000 | (col[1] & 0xFFFFFF)) : 0xFFDDDDDD;
        g.drawString(mc.font, label, g.guiWidth() / 2 - tw / 2, y - 11, tc, true);
    }
}
