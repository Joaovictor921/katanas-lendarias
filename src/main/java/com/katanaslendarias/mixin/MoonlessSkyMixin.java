package com.katanaslendarias.mixin;

import com.katanaslendarias.client.fx.NightSky;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** the moon that falls is the moon of the sky: its place up there stays empty */
@Mixin(LevelRenderer.class)
public abstract class MoonlessSkyMixin {
    @ModifyArg(method = "renderSky", index = 1, require = 0, at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V"))
    private ResourceLocation katanaslendarias$empty(ResourceLocation tex) {
        return NightSky.skyTexture(tex);
    }
}
