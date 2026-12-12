package com.katanaslendarias.client;

import com.google.gson.JsonElement;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import yesman.epicfight.api.animation.LivingMotions;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.client.renderer.patched.item.RenderItemBase;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/** The katana leaves the hand while it rests in the scabbard (HipLayer draws it there). */
public class KatanaRenderer extends RenderItemBase {
    public KatanaRenderer(JsonElement json) {
        super(json);
    }

    static boolean inHand(LivingEntityPatch<?> patch) {
        return !(patch.getOriginal() instanceof Player p) || SamuraiClient.drawn(p) || patch.currentLivingMotion == LivingMotions.BLOCK
            || patch.currentCompositeMotion == LivingMotions.BLOCK;
    }

    @Override
    public void renderItemInHand(ItemStack stack, LivingEntityPatch<?> patch, InteractionHand hand, OpenMatrix4f[] poses, MultiBufferSource buffer, PoseStack pose, int light, float partial) {
        if (hand == InteractionHand.MAIN_HAND && !inHand(patch)) {
            return;
        }
        super.renderItemInHand(stack, patch, hand, poses, buffer, pose, light, partial);
    }
}
