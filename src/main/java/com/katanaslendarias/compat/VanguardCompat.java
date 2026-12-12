package com.katanaslendarias.compat;

import com.katanaslendarias.KatanasLendarias;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.fml.ModList;

/** Vanguard's Astral Isle: our craters leave its protected tower and the gate back home standing, as every other explosion does. */
public final class VanguardCompat {
    private static MethodHandle tower, gate;
    private static boolean looked;

    private VanguardCompat() {
    }

    public static boolean isProtected(ServerLevel level, BlockPos pos) {
        if (!level.dimension().location().getNamespace().equals("vanguard")) {
            return false;
        }
        if (!looked) {
            looked = true;
            if (ModList.get().isLoaded("vanguard")) {
                try {
                    MethodType type = MethodType.methodType(boolean.class, LevelAccessor.class, BlockPos.class);
                    tower = MethodHandles.publicLookup().findStatic(Class.forName("com.vanguard.astral.tower.AstralTowerProtection"), "isProtected", type);
                    gate = MethodHandles.publicLookup().findStatic(Class.forName("com.vanguard.astral.portal.AstralTravel"), "isGateProtected", type);
                } catch (ReflectiveOperationException | LinkageError e) {
                    KatanasLendarias.LOGGER.warn("Vanguard protections unavailable: {}", e.toString());
                }
            }
        }
        try {
            return tower != null && (boolean) tower.invokeExact((LevelAccessor) level, pos) || gate != null && (boolean) gate.invokeExact((LevelAccessor) level, pos);
        } catch (Throwable t) {
            return false;
        }
    }
}
