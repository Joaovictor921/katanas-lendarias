package com.katanaslendarias.item;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class SamuraiArmorItem extends ArmorItem {
    private final ArmorSet set;

    public SamuraiArmorItem(ArmorSet set, Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
        this.set = set;
    }

    /** share of every blow that one piece stops, on top of the normal armour points */
    public static float guard(int tier) {
        return tier == 3 ? 0.09F : tier == 2 ? 0.065F : 0.045F;
    }

    public ArmorSet set() {
        return this.set;
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) {
        return KatanasLendarias.id("textures/models/armor/" + this.set.id() + ".png");
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String key = "armor.katanaslendarias." + this.set.id();
        ChatFormatting star = this.set.tier == 1 ? ChatFormatting.GREEN : this.set.tier == 2 ? ChatFormatting.GOLD : ChatFormatting.LIGHT_PURPLE;
        tooltip.add(Component.literal("★".repeat(this.set.tier) + " ").withStyle(star).append(Component.translatable(key).withStyle(ChatFormatting.GRAY)));
        tooltip.add(Component.translatable("katanaslendarias.tooltip.set").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("katanaslendarias.tooltip.guard", String.format(java.util.Locale.ROOT, "%.1f", guard(this.set.tier) * 100).replace(".0", "")).withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("katanaslendarias.tooltip.passive").withStyle(ChatFormatting.BLUE).append(Component.translatable(key + ".passive")));
        for (int i = 0; i < this.set.powers(); i++) {
            tooltip.add(Component.literal("[").append(Component.keybind("key.katanaslendarias.armor_" + (char) ('a' + i))).append("] ").withStyle(ChatFormatting.YELLOW)
                .append(Component.translatable(key + ".power" + i).withStyle(ChatFormatting.GOLD))
                .append(Component.literal("  " + String.format(java.util.Locale.ROOT, "%.1f", this.set.cooldown[i] / 20.0F).replace(".0", "") + "s").withStyle(ChatFormatting.DARK_GRAY)));
            tooltip.add(Component.literal("  ").append(Component.translatable(key + ".power" + i + ".desc")).withStyle(ChatFormatting.GRAY));
        }
    }
}
