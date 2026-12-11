package com.katanaslendarias.item;

import com.katanaslendarias.KatanasLendarias;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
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
    private static final String GIVEN = "katanaslendarias_book";

    /** the block on the tip of each katana's recipe and its rare middle item / handle (vanilla recipe) */
    private static final Object[][] RECIPES = {
        {Theme.AURUM, Items.GOLD_BLOCK, Items.NETHER_STAR, Items.BLAZE_ROD},
        {Theme.CRIMSON, Items.REDSTONE_BLOCK, Items.NETHERITE_INGOT, Items.BLAZE_ROD},
        {Theme.STORM, Items.LIGHTNING_ROD, Items.HEART_OF_THE_SEA, Items.BREEZE_ROD},
        {Theme.VOID, Items.CRYING_OBSIDIAN, Items.ECHO_SHARD, Items.END_ROD},
        {Theme.PURPLE, Items.AMETHYST_BLOCK, Items.NETHER_STAR, Items.BLAZE_ROD},
        {Theme.ATOMIC, Items.EMERALD_BLOCK, Items.NETHER_STAR, Items.END_ROD},
        {Theme.FROST, Items.BLUE_ICE, Items.NETHER_STAR, Items.BREEZE_ROD},
        {Theme.INFERNO, Items.MAGMA_BLOCK, Items.NETHER_STAR, Items.BLAZE_ROD},
        {Theme.SILENT, Items.CHISELED_QUARTZ_BLOCK, Items.ECHO_SHARD, Items.END_ROD},
        {Theme.GRAVITY, Items.OBSIDIAN, Items.NETHER_STAR, Items.END_ROD},
        {Theme.TERRA, Items.CHISELED_STONE_BRICKS, Items.NETHER_STAR, Items.BREEZE_ROD},
        {Theme.DOMINION, Items.LODESTONE, Items.NETHER_STAR, Items.BLAZE_ROD},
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

    public static ItemStack create(boolean vanguard) {
        List<Filterable<Component>> pages = new ArrayList<>();
        pages.add(Filterable.passThrough(t("§l§6Katanas Lendárias§r\n\n")
            .append(t("Lâminas lendárias com combos do Epic Fight, poderes e uma ultimate cada.\n\n"))
            .append(t("Segure uma katana para ver os botões no canto inferior esquerdo da tela."))));
        pages.add(Filterable.passThrough(t("§lControles§r\n\n§2X§r  Dash\n§2B§r  Poder 1\n§2N§r  Poder 2\n§2V§r  Ultimate\n\n")
            .append(t("A ultimate carrega batendo. Com ela cheia, aperte §2V§r: você sobe no ar e tem 8s para escolher o alvo. "))
            .append(t("Mire num mob e use o §2clique esquerdo§r (ou §2V§r) para soltar. Você não toma dano de queda depois."))));
        if (vanguard) {
            pages.add(Filterable.passThrough(t("§lForja com o Vanguard§r\n\n")
                .append(t("§61) Minérios§r (bancada, na diagonal):\nponta: bloco da katana\nmeio: Lingote de Celestita\ncabo: Barra de Astralita\n\n"))
                .append(t("§52) Feitiço da Forja Astral§r:\nEspada de Netherite + Barra de Astralita, com o bloco da katana como catalisador."))));
        } else {
            pages.add(Filterable.passThrough(t("§lComo forjar§r\n\n")
                .append(t("Na bancada, na diagonal:\n\nponta (canto de cima): bloco da katana\nmeio: item raro\ncabo (canto de baixo): vara\n\n"))
                .append(t("§8Com o mod Vanguard instalado, as katanas usam minérios e a Forja Astral."))));
        }
        for (Object[] r : RECIPES) {
            Theme th = (Theme) r[0];
            Item katana = th.item();
            String key = katana.getDescriptionId();
            MutableComponent page = Component.empty().append(Component.translatable(key).withStyle(s -> s.withBold(true))).append(t("\n§o"))
                .append(Component.translatable(key + ".lore")).append(t("§r\n\nUltimate: ")).append(Component.translatable(key + ".ult")).append(t("\n\n"));
            if (vanguard) {
                page.append(t("Bloco/catalisador:\n§6")).append(name((Item) r[1]));
            } else {
                page.append(t("Ponta: §6")).append(name((Item) r[1])).append(t("§r\nMeio: §6")).append(name((Item) r[2]))
                    .append(t("§r\nCabo: §6")).append(name((Item) r[3]));
            }
            pages.add(Filterable.passThrough(page));
        }
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Katanas Lendárias"), "Ferreiro Lendário", 0, pages, true));
        return book;
    }
}
