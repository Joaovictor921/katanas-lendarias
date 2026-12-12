package com.katanaslendarias.mixin;

import com.katanaslendarias.combat.Veil;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** every search for a target, of the game and of other mods, asks this first */
@Mixin(LivingEntity.class)
public abstract class UnseenMixin {
    @Inject(method = {"canBeSeenByAnyone", "canBeSeenAsEnemy"}, at = @At("HEAD"), cancellable = true)
    private void katanaslendarias$veiled(CallbackInfoReturnable<Boolean> cir) {
        if (Veil.hidden((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
