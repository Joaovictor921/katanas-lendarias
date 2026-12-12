package com.katanaslendarias.mixin;

import com.katanaslendarias.compat.SkyOrder;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** low priority: runs before God Wand's and Vanguard's own hooks at the same place */
@Mixin(value = GameRenderer.class, priority = 400)
public abstract class GameRendererMixin {
    @Inject(method = "renderLevel", require = 0, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
        target = "Lnet/minecraft/client/renderer/LevelRenderer;renderLevel(Lnet/minecraft/client/DeltaTracker;ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private void katanaslendarias$skyFirst(CallbackInfo ci) {
        SkyOrder.afterWorld();
    }
}
