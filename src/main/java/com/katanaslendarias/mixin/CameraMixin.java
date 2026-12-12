package com.katanaslendarias.mixin;

import com.katanaslendarias.client.fx.CineCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** lets the ultimates' film camera leave the player (applied after Epic Fight's own camera changes) */
@Mixin(value = Camera.class, priority = 1500)
public abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    public abstract Vec3 getPosition();

    @Shadow
    public abstract float getYRot();

    @Shadow
    public abstract float getXRot();

    @Shadow
    protected abstract void setPosition(Vec3 pos);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch, float roll);

    @Inject(method = "setup", at = @At("TAIL"))
    private void katanaslendarias$cinema(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partial, CallbackInfo ci) {
        CineCamera.View v = CineCamera.view(this.getPosition(), this.getYRot(), this.getXRot(), partial);
        if (v != null) {
            this.detached = true;
            this.setPosition(v.pos());
            this.setRotation(v.yaw(), v.pitch(), v.roll());
        }
    }
}
