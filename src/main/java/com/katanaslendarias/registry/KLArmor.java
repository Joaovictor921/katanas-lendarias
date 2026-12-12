package com.katanaslendarias.registry;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import com.katanaslendarias.item.SamuraiArmorItem;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KLArmor {
    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, KatanasLendarias.MODID);
    public static final Map<ArmorSet, Map<ArmorItem.Type, DeferredItem<SamuraiArmorItem>>> PIECES = new EnumMap<>(ArmorSet.class);
    private static final ArmorItem.Type[] TYPES = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
    /** defense of helmet, chestplate, leggings, boots by stars */
    private static final int[][] DEFENSE = {{3, 8, 6, 3}, {4, 9, 7, 4}, {5, 10, 8, 5}};

    static {
        for (ArmorSet set : ArmorSet.values()) {
            int t = set.tier;
            DeferredHolder<ArmorMaterial, ArmorMaterial> material = MATERIALS.register(set.id(), () -> {
                Map<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
                for (int i = 0; i < 4; i++) {
                    defense.put(TYPES[i], DEFENSE[t - 1][i]);
                }
                defense.put(ArmorItem.Type.BODY, 11);
                return new ArmorMaterial(defense, 14 + t * 4, SoundEvents.ARMOR_EQUIP_NETHERITE, () -> Ingredient.of(t == 1 ? Items.DIAMOND : Items.NETHERITE_INGOT),
                    List.of(new ArmorMaterial.Layer(KatanasLendarias.id(set.id()))), 1.5F + t, t == 1 ? 0.0F : 0.05F * t);
            });
            Map<ArmorItem.Type, DeferredItem<SamuraiArmorItem>> pieces = new EnumMap<>(ArmorItem.Type.class);
            for (ArmorItem.Type type : TYPES) {
                pieces.put(type, KLItems.ITEMS.register(set.id() + "_" + type.getName(), () -> {
                    Item.Properties p = new Item.Properties().durability(type.getDurability(t == 1 ? 35 : t == 2 ? 45 : 60)).rarity(t == 1 ? Rarity.UNCOMMON : t == 2 ? Rarity.RARE : Rarity.EPIC);
                    return new SamuraiArmorItem(set, material, type, t == 1 ? p : p.fireResistant());
                }));
            }
            PIECES.put(set, pieces);
        }
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = KLItems.TABS.register("armor", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.katanaslendarias.armor"))
        .icon(() -> piece(ArmorSet.SHOGUN, ArmorItem.Type.HELMET))
        .displayItems((params, out) -> {
            for (ArmorSet s : ArmorSet.values()) {
                for (ArmorItem.Type type : TYPES) {
                    out.accept(piece(s, type));
                }
            }
        })
        .build());

    private KLArmor() {
    }

    public static ItemStack piece(ArmorSet set, ArmorItem.Type type) {
        return new ItemStack(PIECES.get(set).get(type).get());
    }

    public static void init() {
    }
}
