package com.katanaslendarias.mixin;

import com.katanaslendarias.combat.Veil;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** wardens and sculk do not hear somebody hidden in the mist */
@Mixin(Entity.class)
public abstract class UnheardMixin {
    @Inject(method = "dampensVibrations", at = @At("HEAD"), cancellable = true)
    private void katanaslendarias$silent(CallbackInfoReturnable<Boolean> cir) {
        if (Veil.hidden((Entity) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}
