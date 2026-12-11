package com.katanaslendarias.compat;

import net.neoforged.fml.ModList;

/** Safe to load without God Wand installed (no God Wand types referenced here). */
public final class GodWandPresence {
    private static Boolean loaded;

    private GodWandPresence() {
    }

    public static boolean loaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded("godwand");
        }
        return loaded;
    }
}
