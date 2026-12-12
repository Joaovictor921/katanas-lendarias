package com.katanaslendarias.mixin;

import com.katanaslendarias.combat.Veil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Warden.class)
public abstract class WardenMixin {
    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void katanaslendarias$unsensed(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (Veil.hidden(e)) {
            cir.setReturnValue(false);
        }
    }
}
