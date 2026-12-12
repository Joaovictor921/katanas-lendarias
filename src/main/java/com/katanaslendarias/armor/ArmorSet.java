package com.katanaslendarias.armor;

import com.katanaslendarias.item.Theme;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/** The nine samurai armours; like the katanas, more stars mean more power and a harder recipe. */
public enum ArmorSet {
    // two, three and four powers by stars, each on its own cooldown (ticks): the stronger it is in a fight, the longer it takes
    TSUBAME(1, Theme.WIND, 200, 40), KIRI(1, Theme.SILENT, 30, 500), KAME(1, Theme.NATURE, 70, 120),
    TENGU(2, Theme.CRIMSON, 280, 80, 140), ONI(2, Theme.INFERNO, 180, 360, 60), KITSUNE(2, Theme.STORM, 30, 180, 400),
    RYUJIN(3, Theme.TIDE, 440, 280, 300, 320), TSUKUYOMI(3, Theme.LUNAR, 30, 600, 120, 500), SHOGUN(3, Theme.FROST, 280, 360, 110, 260);

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public final int tier;
    public final Theme theme;
    /** cooldown in ticks of each power */
    public final int[] cooldown;

    ArmorSet(int tier, Theme theme, int... cooldown) {
        this.tier = tier;
        this.theme = theme;
        this.cooldown = cooldown;
    }

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public int powers() {
        return this.cooldown.length;
    }

    /** the set whose four pieces are all worn, or null */
    @Nullable
    public static ArmorSet worn(LivingEntity e) {
        ArmorSet set = null;
        for (EquipmentSlot s : SLOTS) {
            if (!(e.getItemBySlot(s).getItem() instanceof com.katanaslendarias.item.SamuraiArmorItem a) || set != null && a.set() != set) {
                return null;
            }
            set = a.set();
        }
        return set;
    }

    @Nullable
    public static ArmorSet byId(int i) {
        return i >= 0 && i < values().length ? values()[i] : null;
    }
}
