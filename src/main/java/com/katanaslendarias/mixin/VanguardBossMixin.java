package com.katanaslendarias.mixin;

import com.katanaslendarias.combat.Veil;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** only with Vanguard installed: its bosses aim some attacks at everybody in the arena, not only at their target */
@Pseudo
@Mixin(targets = {"com.vanguard.entity.midas.MidasBoss", "com.vanguard.entity.fallen.FallenMage"}, remap = false)
public abstract class VanguardBossMixin {
    @Inject(method = "fighters", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private void katanaslendarias$unseen(CallbackInfoReturnable<List<Player>> cir) {
        cir.setReturnValue(Veil.visible(cir.getReturnValue()));
    }
}
