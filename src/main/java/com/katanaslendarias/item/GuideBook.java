package com.katanaslendarias.item;

import com.katanaslendarias.KatanasLendarias;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Every player gets a guide book the first time they join a world. */
@EventBusSubscriber(modid = KatanasLendarias.MODID)
public final class GuideBook {
    private static final String GIVEN = "katanaslendarias_book_v5";

    /** how each katana is forged: tier 1 crafting, tier 2 upgrade of a tier-1 katana, tier 3 upgrade of a tier-2 katana */
    private record Recipe(Theme theme, int tier, Theme base, String[] vanilla, String vanguard) {
    }

    private static final Recipe[] RECIPES = {
        new Recipe(Theme.STORM, 1, null, new String[] {"lightning_rod", "heart_of_the_sea", "copper_block", "breeze_rod"}, null),
        new Recipe(Theme.FROST, 1, null, new String[] {"blue_ice", "diamond_block", "packed_ice", "breeze_rod"}, null),
        new Recipe(Theme.INFERNO, 1, null, new String[] {"magma_block", "diamond_block", "ghast_tear", "blaze_rod"}, null),
        new Recipe(Theme.WIND, 1, null, new String[] {"wind_charge", "diamond_block", "phantom_membrane", "breeze_rod"}, null),
        new Recipe(Theme.TIDE, 1, null, new String[] {"sea_lantern", "heart_of_the_sea", "nautilus_shell", "breeze_rod"}, null),
        new Recipe(Theme.NATURE, 1, null, new String[] {"flowering_azalea", "diamond_block", "golden_apple", "blaze_rod"}, null),
        new Recipe(Theme.CRYSTAL, 1, null, new String[] {"amethyst_cluster", "diamond_block", "amethyst_block", "blaze_rod"}, null),
        new Recipe(Theme.CRIMSON, 2, Theme.INFERNO, new String[] {"netherite_block"}, "vanguard:captured_soul"),
        new Recipe(Theme.TERRA, 2, Theme.STORM, new String[] {"heavy_core"}, "vanguard:celestite_block"),
        new Recipe(Theme.TITAN, 2, Theme.WIND, new String[] {"ominous_trial_key"}, "vanguard:astralite_block"),
        new Recipe(Theme.DOMINION, 2, Theme.TIDE, new String[] {"lodestone"}, "vanguard:golden_tribute"),
        new Recipe(Theme.SILENT, 2, Theme.FROST, new String[] {"recovery_compass"}, "vanguard:astral_key"),
        new Recipe(Theme.SHADOW, 2, Theme.NATURE, new String[] {"sculk_catalyst"}, "vanguard:fallen_mage_cloak"),
        new Recipe(Theme.VENOM, 2, Theme.CRYSTAL, new String[] {"wither_rose"}, "vanguard:astralite_apple"),
        new Recipe(Theme.AURUM, 3, Theme.SILENT, new String[] {"enchanted_golden_apple"}, "vanguard:eye_of_midas"),
        new Recipe(Theme.VOID, 3, Theme.CRIMSON, new String[] {"dragon_head"}, "vanguard:mini_galaxy"),
        new Recipe(Theme.PURPLE, 3, Theme.DOMINION, new String[] {"nether_star"}, "vanguard:star_spoils"),
        new Recipe(Theme.ATOMIC, 3, Theme.TITAN, new String[] {"beacon"}, "vanguard:midas_crown"),
        new Recipe(Theme.GRAVITY, 3, Theme.TERRA, new String[] {"end_crystal"}, "vanguard:corrupted_singularity"),
        new Recipe(Theme.DRAGON, 3, Theme.SHADOW, new String[] {"dragon_egg"}, "vanguard:fallen_mage_staff"),
        new Recipe(Theme.LUNAR, 3, Theme.VENOM, new String[] {"elytra"}, "vanguard:cosmic_staff"),
    };

    private GuideBook() {
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        Player p = event.getEntity();
        CompoundTag keep = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (keep.getBoolean(GIVEN)) {
            return;
        }
        keep.putBoolean(GIVEN, true);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
        ItemStack book = create(ModList.get().isLoaded("vanguard"));
        if (!p.getInventory().add(book)) {
            p.drop(book, false);
        }
    }

    private static MutableComponent t(String s) {
        return Component.literal(s);
    }

    private static Component name(Item item) {
        return Component.translatable(item.getDescriptionId());
    }

    private static Component item(String id) {
        ResourceLocation rl = ResourceLocation.parse(id.contains(":") ? id : "minecraft:" + id);
        return BuiltInRegistries.ITEM.containsKey(rl) ? name(BuiltInRegistries.ITEM.get(rl)) : t(id);
    }

    public static ItemStack create(boolean vanguard) {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(t("§l§6Tsukikage§r\n§oKatanas Lendárias§r\n\n")
            .append(t("Cada katana tem seus próprios combos, habilidade inata, poderes e ultimate.\n\n"))
            .append(t("Quanto mais forte, mais difícil de forjar: §2★§r se cria na bancada, §6★★§r evolui de uma ★, §5★★★§r evolui de uma ★★."))));
        pages.add(Filterable.passThrough(t("§lControles§r\n\n§2X§r  Dash\n§2B§r  Poder 1\n§2N§r  Poder 2\n§2V§r  Ultimate\n§2Segurar clique§r  Habilidade inata\n\n")
            .append(t("Na ultimate você sobe no ar e tem 8s para escolher o alvo: §2clique esquerdo§r solta. Sem dano de queda."))));
        pages.add(Filterable.passThrough(t("§l§5Núcleo Lendário§r\n\nNecessário para as katanas ★★★.\n\nBancada:\ncantos: Lingote de Netherite\nlados: Bloco de Diamante\ncentro: Estrela do Nether")));
        for (Recipe r : RECIPES) {
            String key = r.theme().item().getDescriptionId();
            String stars = r.tier() == 1 ? "§2★" : r.tier() == 2 ? "§6★★" : "§5★★★";
            MutableComponent page = Component.empty().append(Component.translatable(key).withStyle(st -> st.withBold(true)))
                .append(t("\n" + stars + "§r  Ultimate: ")).append(Component.translatable(key + ".ult")).append(t("\n\n"));
            if (r.tier() == 1) {
                page.append(t("§lBancada§r\nponta: ")).append(item(r.vanilla()[0])).append(t("\ncentro: "))
                    .append(vanguard ? item("vanguard:celestite_ingot") : item(r.vanilla()[1])).append(t("\n4x em volta: "))
                    .append(vanguard ? item("vanguard:astralite_ingot") : item(r.vanilla()[2])).append(t("\ncabo: "))
                    .append(vanguard ? item("vanguard:astralite_rod") : item(r.vanilla()[3]));
            } else if (vanguard) {
                page.append(t("§lForja Astral§r\nbase: ")).append(name(r.base().item())).append(t("\n+ "))
                    .append(r.tier() == 3 ? Component.translatable("item.katanaslendarias.legendary_core") : item("vanguard:astralite_rod"))
                    .append(t("\ncatalisador: ")).append(item(r.vanguard()));
            } else {
                page.append(t("§lMesa de Ferraria§r\nmolde: "))
                    .append(r.tier() == 3 ? Component.translatable("item.katanaslendarias.legendary_core") : item("netherite_upgrade_smithing_template"))
                    .append(t("\nbase: ")).append(name(r.base().item())).append(t("\n+ ")).append(item(r.vanilla()[0]));
            }
            pages.add(Filterable.passThrough(page));
        }
        pages.add(Filterable.passThrough(t("§l§6Armaduras§r\n\nVista as 4 peças para ter os poderes.\n\n§2Z H J I§r  Poderes 1 a 4\n\n§2★§r 2 poderes\n§6★★§r 3 poderes\n§5★★★§r 4 poderes\n\nCada poder tem a própria recarga: quanto mais forte, mais demora.")));
        pages.add(Filterable.passThrough(t("§l§6Forjar armaduras§r\n\n§2★§r Bancada: peça de diamante no meio e os materiais em volta.\n\n§6★★§r Ferraria: molde de netherite + peça ★ + material.\n\n§5★★★§r Ferraria: Núcleo Lendário + peça ★★ + material.")));
        String[][] mats = {{"phantom_membrane", "feather"}, {"ender_pearl", "iron_ingot"}, {"turtle_scute", "leather"}, {"wither_skeleton_skull"}, {"netherite_ingot"}, {"echo_shard"}, {"dragon_breath"}, {"end_crystal"}, {"netherite_block"}};
        com.katanaslendarias.armor.ArmorSet[] base = {null, null, null, com.katanaslendarias.armor.ArmorSet.TSUBAME, com.katanaslendarias.armor.ArmorSet.KAME, com.katanaslendarias.armor.ArmorSet.KIRI,
            com.katanaslendarias.armor.ArmorSet.TENGU, com.katanaslendarias.armor.ArmorSet.KITSUNE, com.katanaslendarias.armor.ArmorSet.ONI};
        for (com.katanaslendarias.armor.ArmorSet a : com.katanaslendarias.armor.ArmorSet.values()) {
            String key = "armor.katanaslendarias." + a.id(), stars = a.tier == 1 ? "§2★" : a.tier == 2 ? "§6★★" : "§5★★★";
            MutableComponent page = Component.empty().append(Component.translatable(key).withStyle(st -> st.withBold(true))).append(t("\n" + stars + "§r\n"));
            for (int i = 0; i < a.powers(); i++) {
                page.append(Component.keybind("key.katanaslendarias.armor_" + (char) ('a' + i)).withStyle(net.minecraft.ChatFormatting.DARK_GREEN)).append(t(" ")).append(Component.translatable(key + ".power" + i)).append(t(" §8" + String.format(java.util.Locale.ROOT, "%.1f", a.cooldown[i] / 20.0F).replace(".0", "") + "s§r\n"));
            }
            page.append(t("\n"));
            int n = a.ordinal();
            if (base[n] == null) {
                page.append(t("4x ")).append(item(mats[n][0])).append(t("\n4x ")).append(item(mats[n][1]));
            } else {
                page.append(t("base: ")).append(Component.translatable("armor.katanaslendarias." + base[n].id())).append(t("\n+ ")).append(item(mats[n][0]));
            }
            pages.add(Filterable.passThrough(page));
        }
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Tsukikage"), "Ferreiro Lendário", 0, pages, true));
        return book;
    }
}
