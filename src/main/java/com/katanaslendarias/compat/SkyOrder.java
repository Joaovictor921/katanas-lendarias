package com.katanaslendarias.compat;

import com.katanaslendarias.KatanasLendarias;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

/**
 * In Vanguard's dimensions, with a shader pack, Vanguard paints its sky over the finished picture. God Wand's swords, gates and stars
 * were already there by then and disappeared wherever they had only sky behind them. Here the sky goes first and God Wand after it.
 */
public final class SkyOrder {
    private static RenderLevelStageEvent held;
    private static Matrix4f view, projection;
    private static VertexSorting sorting;
    private static MethodHandle sky;
    private static boolean looked, replaying;

    private SkyOrder() {
    }

    private static boolean needed() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().location().getNamespace().equals("vanguard")) {
            return false;
        }
        if (!looked) {
            looked = true;
            if (ModList.get().isLoaded("vanguard")) {
                try {
                    sky = MethodHandles.publicLookup().findStatic(Class.forName("com.vanguard.client.fx.IrisPost"), "afterLevel", MethodType.methodType(void.class));
                } catch (ReflectiveOperationException | LinkageError e) {
                    KatanasLendarias.LOGGER.warn("Vanguard sky order unavailable: {}", e.toString());
                }
            }
        }
        return sky != null && com.katanaslendarias.client.fx.IrisCompat.shaderPackInUse();
    }

    /** God Wand is about to draw in the middle of the frame: true when it has to wait for {@link #afterWorld()} */
    public static boolean hold(RenderLevelStageEvent e) {
        if (replaying || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !needed()) {
            return false;
        }
        PoseStack pose = new PoseStack();
        pose.last().pose().set(e.getPoseStack().last().pose());
        pose.last().normal().set(e.getPoseStack().last().normal());
        held = new RenderLevelStageEvent(e.getStage(), e.getLevelRenderer(), pose, new Matrix4f(e.getModelViewMatrix()), new Matrix4f(e.getProjectionMatrix()),
            e.getRenderTick(), e.getPartialTick(), e.getCamera(), e.getFrustum());
        view = new Matrix4f(RenderSystem.getModelViewMatrix());
        projection = new Matrix4f(RenderSystem.getProjectionMatrix());
        sorting = RenderSystem.getVertexSorting();
        return true;
    }

    /** right after the world, before God Wand composes its own late effects */
    public static void afterWorld() {
        RenderLevelStageEvent e = held;
        held = null;
        if (!needed()) {
            return;
        }
        try {
            // Vanguard calls this itself a moment later and finds nothing left to draw
            sky.invokeExact();
        } catch (Throwable t) {
            KatanasLendarias.LOGGER.warn("Vanguard sky order failed", t);
            sky = null;
        }
        if (e == null || !GodWandPresence.loaded()) {
            return;
        }
        Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.set(view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(projection, sorting);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        replaying = true;
        try {
            GodWandCompat.draw(e);
        } finally {
            replaying = false;
            RenderSystem.restoreProjectionMatrix();
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
        }
    }
}
