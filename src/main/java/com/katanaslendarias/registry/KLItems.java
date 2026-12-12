package com.katanaslendarias.registry;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.item.Theme;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class KLItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(KatanasLendarias.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, KatanasLendarias.MODID);

    /** Katana do Sol Dourado: the golden blade of the "gate of swords". */
    public static final DeferredItem<KatanaItem> AURUM_KATANA = katana("aurum_katana", Theme.AURUM, 10, -2.2F);
    /** Lua Rubra: crimson moon iai blade. */
    public static final DeferredItem<KatanaItem> CRIMSON_KATANA = katana("crimson_katana", Theme.CRIMSON, 8, -2.0F);
    /** Raiou: storm blade. */
    public static final DeferredItem<KatanaItem> STORM_KATANA = katana("storm_katana", Theme.STORM, 7, -1.8F);
    /** Eclipse: void blade. */
    public static final DeferredItem<KatanaItem> VOID_KATANA = katana("void_katana", Theme.VOID, 9, -2.3F);
    /** Hollow Purple: blue pulls, red pushes, together they erase. */
    public static final DeferredItem<KatanaItem> PURPLE_KATANA = katana("purple_katana", Theme.PURPLE, 9, -2.1F);
    /** I am Atomic. */
    public static final DeferredItem<KatanaItem> ATOMIC_KATANA = katana("atomic_katana", Theme.ATOMIC, 10, -2.4F);
    public static final DeferredItem<KatanaItem> FROST_KATANA = katana("frost_katana", Theme.FROST, 9, -2.2F);
    public static final DeferredItem<KatanaItem> INFERNO_KATANA = katana("inferno_katana", Theme.INFERNO, 10, -2.3F);
    public static final DeferredItem<KatanaItem> SILENT_KATANA = katana("silent_katana", Theme.SILENT, 9, -2.0F);
    public static final DeferredItem<KatanaItem> GRAVITY_KATANA = katana("gravity_katana", Theme.GRAVITY, 9, -2.2F);
    public static final DeferredItem<KatanaItem> TERRA_KATANA = katana("terra_katana", Theme.TERRA, 11, -2.6F);
    public static final DeferredItem<KatanaItem> DOMINION_KATANA = katana("dominion_katana", Theme.DOMINION, 9, -2.2F);
    public static final DeferredItem<KatanaItem> WIND_KATANA = katana("wind_katana", Theme.WIND, 8, -1.9F);
    public static final DeferredItem<KatanaItem> TIDE_KATANA = katana("tide_katana", Theme.TIDE, 8, -2.1F);
    public static final DeferredItem<KatanaItem> TITAN_KATANA = katana("titan_katana", Theme.TITAN, 11, -2.7F);
    public static final DeferredItem<KatanaItem> SHADOW_KATANA = katana("shadow_katana", Theme.SHADOW, 9, -1.9F);
    public static final DeferredItem<KatanaItem> NATURE_KATANA = katana("nature_katana", Theme.NATURE, 8, -2.1F);
    public static final DeferredItem<KatanaItem> DRAGON_KATANA = katana("dragon_katana", Theme.DRAGON, 12, -2.4F);
    public static final DeferredItem<KatanaItem> CRYSTAL_KATANA = katana("crystal_katana", Theme.CRYSTAL, 8, -2.0F);
    public static final DeferredItem<KatanaItem> VENOM_KATANA = katana("venom_katana", Theme.VENOM, 9, -1.9F);
    public static final DeferredItem<KatanaItem> LUNAR_KATANA = katana("lunar_katana", Theme.LUNAR, 11, -2.2F);
    /** crafting component of the strongest katanas */
    public static final DeferredItem<Item> LEGENDARY_CORE = ITEMS.registerSimpleItem("legendary_core", new Item.Properties().stacksTo(16).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));

    /** Model holder for the colossal golden swords of the Golden Gate (not obtainable). */
    public static final DeferredItem<Item> COLOSSAL_BLADE = ITEMS.registerSimpleItem("colossal_blade", new Item.Properties().stacksTo(1));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.katanaslendarias"))
        .icon(() -> new ItemStack(AURUM_KATANA.get()))
        .displayItems((params, out) -> {
            out.accept(AURUM_KATANA.get());
            out.accept(CRIMSON_KATANA.get());
            out.accept(STORM_KATANA.get());
            out.accept(VOID_KATANA.get());
            out.accept(PURPLE_KATANA.get());
            out.accept(ATOMIC_KATANA.get());
            out.accept(FROST_KATANA.get());
            out.accept(INFERNO_KATANA.get());
            out.accept(SILENT_KATANA.get());
            out.accept(GRAVITY_KATANA.get());
            out.accept(TERRA_KATANA.get());
            out.accept(DOMINION_KATANA.get());
            out.accept(WIND_KATANA.get());
            out.accept(TIDE_KATANA.get());
            out.accept(TITAN_KATANA.get());
            out.accept(SHADOW_KATANA.get());
            out.accept(NATURE_KATANA.get());
            out.accept(DRAGON_KATANA.get());
            out.accept(CRYSTAL_KATANA.get());
            out.accept(VENOM_KATANA.get());
            out.accept(LUNAR_KATANA.get());
            out.accept(LEGENDARY_CORE.get());
        })
        .build());

    private static DeferredItem<KatanaItem> katana(String name, Theme theme, int damage, float speed) {
        return ITEMS.register(name, () -> new KatanaItem(theme, new Item.Properties()
            // more stars, more bite: +5, +7 and +10
            .attributes(SwordItem.createAttributes(KatanaItem.LEGENDARY, damage + (theme.tier() == 3 ? 10 : theme.tier() == 2 ? 7 : 5), speed))
            .rarity(Rarity.EPIC)
            .fireResistant()));
    }

    private KLItems() {
    }
}
