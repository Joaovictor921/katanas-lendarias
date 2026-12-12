package com.katanaslendarias.mixin;

import com.katanaslendarias.client.fx.NightSky;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** night on this screen while the moon falls; shader packs read the same clock */
@Mixin(ClientLevel.ClientLevelData.class)
public abstract class ClientTimeMixin {
    @Inject(method = "getDayTime", at = @At("HEAD"), cancellable = true)
    private void katanaslendarias$night(CallbackInfoReturnable<Long> cir) {
        if (NightSky.active()) {
            cir.setReturnValue(NightSky.time());
        }
    }
}
