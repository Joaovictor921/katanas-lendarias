package com.katanaslendarias.client.fx;

import java.lang.reflect.Method;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;

/** With an Iris shader pack active, plain position_color geometry is dropped; the lightning shader survives (same trick as Vanguard). */
public final class IrisCompat {
    private static Method isInUse;
    private static Object api;
    private static boolean looked;

    private IrisCompat() {
    }

    public static boolean shaderPackInUse() {
        try {
            if (!looked) {
                looked = true;
                Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                api = c.getMethod("getInstance").invoke(null);
                isInUse = c.getMethod("isShaderPackInUse");
            }
            return api != null && (boolean) isInUse.invoke(api);
        } catch (Throwable t) {
            return false;
        }
    }

    static ShaderInstance colorShader() {
        if (shaderPackInUse()) {
            ShaderInstance lightning = GameRenderer.getRendertypeLightningShader();
            if (lightning != null) {
                return lightning;
            }
        }
        return GameRenderer.getPositionColorShader();
    }
}
