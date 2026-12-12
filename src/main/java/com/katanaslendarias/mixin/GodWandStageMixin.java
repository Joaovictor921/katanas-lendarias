package com.katanaslendarias.mixin;

import com.katanaslendarias.compat.SkyOrder;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** only present with God Wand installed, see {@link SkyOrder} */
@Pseudo
@Mixin(targets = "net.godwand.neoforge.client.GodWandNeoForgeClientMod$GameBusEvents", remap = false)
public abstract class GodWandStageMixin {
    @Inject(method = "onRenderLevelStage", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void katanaslendarias$wait(RenderLevelStageEvent event, CallbackInfo ci) {
        if (SkyOrder.hold(event)) {
            ci.cancel();
        }
    }
}
