package com.katanaslendarias.client;

import com.katanaslendarias.entity.FallingBladeEntity;
import com.katanaslendarias.registry.KLItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Renders a summoned blade with the 3D colossal sword model, full-bright, tip first along its flight. */
public class FallingBladeRenderer extends EntityRenderer<FallingBladeEntity> {
    private static final int FULL_BRIGHT = 0xF000F0;
    /** colossal_blade model: tip at model y=29.6, pommel at y=-4.6 (block units after the item's -0.5 centring) */
    private static final float TIP = 29.6F / 16.0F - 0.5F;
    private static final float LENGTH = 34.2F / 16.0F;
    private final ItemRenderer itemRenderer;
    private ItemStack stack;

    public FallingBladeRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
        this.shadowRadius = 0.0F;
    }

    @Override
    public void render(FallingBladeEntity entity, float entityYaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight) {
        if (this.stack == null) {
            this.stack = new ItemStack(KLItems.COLOSSAL_BLADE.get());
        }
        Vec3 v = entity.getDeltaMovement();
        Vector3f dir = v.lengthSqr() < 1.0E-6 ? new Vector3f(0, -1, 0) : new Vector3f((float) v.x, (float) v.y, (float) v.z).normalize();
        float s = entity.getScale() / LENGTH;
        pose.pushPose();
        pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), dir));
        pose.mulPose(Axis.YP.rotationDegrees(entity.getId() * 37 % 360));
        pose.scale(s, s, s);
        pose.translate(0.0F, -TIP, 0.0F);
        this.itemRenderer.renderStatic(this.stack, ItemDisplayContext.NONE, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, entity.level(), entity.getId());
        pose.popPose();
        super.render(entity, entityYaw, partialTick, pose, buffers, packedLight);
    }

    @Override
    public boolean shouldRender(FallingBladeEntity entity, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(FallingBladeEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
