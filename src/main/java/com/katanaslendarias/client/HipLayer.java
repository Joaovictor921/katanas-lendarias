package com.katanaslendarias.client;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.armor.ArmorSet;
import com.katanaslendarias.combat.KLAnimations;
import com.katanaslendarias.item.KatanaItem;
import com.katanaslendarias.item.Theme;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.client.animation.Layer;
import yesman.epicfight.api.utils.math.MathUtils;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.api.utils.math.Vec3f;
import yesman.epicfight.client.renderer.patched.layer.PatchedLayer;
import yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch;

/** Scabbard at the left hip (with the hilt in it while sheathed) and the wings of the flying armours. Works with and without Epic Fight's animated body. */
public class HipLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ItemStack PLAIN = new ItemStack(Items.STICK);
    /** grip frame of a sheathed katana in the space of the vanilla body part (blocks), the same place the animations were made for */
    private static final Matrix4f HIP = hip();
    /** vanilla body space -> Epic Fight's chest joint */
    private static final OpenMatrix4f BODY = new OpenMatrix4f(-1, 0, 0, 0, 0, -1, 0, 0, 0, 0, 1, 0, 0, 0.386028F, 0.000946F, 1).unmodifiable();
    private static final OpenMatrix4f GRIP = new OpenMatrix4f().translate(0, 0, -0.13F).rotateDeg(-90, Vec3f.X_AXIS).unmodifiable();

    public HipLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    private static Matrix4f hip() {
        double yaw = Math.toRadians(-168), pitch = Math.toRadians(-24);
        // right/up/forward -> body space is (-r, -u, -f)
        Vec3 d = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), -Math.cos(yaw) * Math.cos(pitch));
        Vec3 up = new Vec3(0, -1, 0), e = up.subtract(d.scale(up.dot(d))).normalize(), x = e.cross(d);
        Vec3 at = new Vec3(4.5, 10.6, -3.4).subtract(d.scale(2.76)).scale(1 / 16.0);
        return new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) -e.x, (float) -e.y, (float) -e.z, 0, (float) -d.x, (float) -d.y, (float) -d.z, 0,
            (float) at.x, (float) at.y, (float) at.z, 1).translate(0, 0, -0.13F).rotateX(-Mth.HALF_PI);
    }

    private static void model(ModelResourceLocation id, PoseStack pose, MultiBufferSource buffer, int light) {
        Minecraft mc = Minecraft.getInstance();
        mc.getItemRenderer().render(PLAIN, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffer, light, OverlayTexture.NO_OVERLAY, mc.getModelManager().getModel(id));
    }

    /** pose is already at the grip of the sheathed katana */
    private static void katana(Theme t, boolean hilt, PoseStack pose, MultiBufferSource buffer, int light) {
        model(SamuraiClient.saya(t), pose, buffer, light);
        if (hilt) {
            model(SamuraiClient.hilt(t), pose, buffer, light);
        }
    }

    /** without Epic Fight's body (its vanilla mode) */
    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer p, float limbSwing, float limbAmount, float partial, float age, float yaw, float pitch) {
        if (p.isInvisible() || p.isSpectator()) {
            return;
        }
        pose.pushPose();
        this.getParentModel().body.translateAndRotate(pose);
        Theme t = SamuraiClient.carried(p);
        if (t != null) {
            pose.pushPose();
            pose.mulPose(HIP);
            katana(t, !(p.getMainHandItem().getItem() instanceof KatanaItem), pose, buffer, light);
            pose.popPose();
        }
        wings(p, pose, buffer, light, partial);
        pose.popPose();
    }

    // ------------------------------------------------------------------ wings

    private static void wings(AbstractClientPlayer p, PoseStack pose, MultiBufferSource buffer, int light, float partial) {
        ArmorSet s = SamuraiClient.flying(p);
        if (s == null) {
            return;
        }
        float t = p.tickCount + partial;
        boolean dragon = s == ArmorSet.RYUJIN, crow = s == ArmorSet.TENGU;
        float speed = dragon ? 0.39F : crow ? 0.57F : 0.8F, span = dragon ? 2.5F : crow ? 1.75F : 1.25F;
        boolean gliding = p.getDeltaMovement().horizontalDistance() > 0.35;
        float flap = Mth.sin(t * speed) * (gliding ? 0.22F : 0.48F);
        // real feathers are solid and lit like the body (shader packs drop dark translucent ones), the wings of light glow
        var tex = KatanasLendarias.id("textures/fx/" + (dragon ? "membrane" : "feather") + ".png");
        VertexConsumer v = buffer.getBuffer(dragon ? RenderType.entityTranslucentEmissive(tex) : RenderType.entityCutoutNoCull(tex));
        int lit = crow ? light : LightTexture.FULL_BRIGHT;
        Matrix4f m = pose.last().pose();
        int[] c = dragon ? new int[] {70, 235, 215} : crow ? new int[] {74, 66, 84} : new int[] {190, 238, 255};
        int alpha = dragon ? 205 : 255;
        for (int side = -1; side <= 1; side += 2) {
            if (dragon) {
                // two bent panels: shoulder to wrist, wrist to tip
                float a0 = 0.35F + flap, a1 = a0 - 0.2F + flap * 0.7F;
                float[] root = {side * 0.13F, 0.12F, 0.17F}, wrist = out(root, side, a0, span * 0.46F, 0.16F), tip = out(wrist, side, a1, span * 0.62F, 0.30F);
                panel(v, m, root, wrist, 0, 0.46F, span * 0.62F, span * 0.78F, c, alpha);
                panel(v, m, wrist, tip, 0.46F, 1, span * 0.78F, span * 0.2F, c, alpha);
                continue;
            }
            int n = crow ? 9 : 7;
            for (int i = 0; i < n; i++) {
                float k = i / (float) (n - 1), lag = Mth.sin(t * speed - k * 0.9F) * (gliding ? 0.2F : 0.45F);
                float ang = 0.75F - k * 1.75F + lag, len = span * (1 - 0.42F * k), w = span * 0.085F;
                float sx = side * (0.14F + 0.05F * (1 - k)), sy = 0.12F + 0.22F * k, sz = 0.17F + 0.012F * i;
                float dx = side * Mth.cos(ang), dy = -Mth.sin(ang), dz = 0.22F + 0.16F * k, nx = -dy * w, ny = dx * w;
                float shade = 0.72F + 0.28F * (1 - k), ex = sx + dx * len, ey = sy + dy * len, ez = sz + dz * len;
                int[] q = {(int) (c[0] * shade), (int) (c[1] * shade), (int) (c[2] * shade)};
                quad(v, m, new float[] {sx - nx, sy - ny, sz}, new float[] {sx + nx, sy + ny, sz}, new float[] {ex + nx, ey + ny, ez}, new float[] {ex - nx, ey - ny, ez}, 0, 1, q, alpha, lit);
            }
        }
    }

    private static float[] out(float[] from, int side, float ang, float len, float back) {
        return new float[] {from[0] + side * Mth.cos(ang) * len, from[1] - Mth.sin(ang) * len, from[2] + back * len};
    }

    /** a strip of membrane hanging from the bone a-b */
    private static void panel(VertexConsumer v, Matrix4f m, float[] a, float[] b, float u0, float u1, float drop0, float drop1, int[] c, int alpha) {
        quad(v, m, a, b, new float[] {b[0], b[1] + drop1, b[2] + drop1 * 0.12F}, new float[] {a[0], a[1] + drop0, a[2] + drop0 * 0.05F}, u0, u1, c, alpha, LightTexture.FULL_BRIGHT);
    }

    private static void quad(VertexConsumer v, Matrix4f m, float[] a, float[] b, float[] c, float[] d, float u0, float u1, int[] col, int alpha, int light) {
        float[][] p = {a, b, c, d};
        float[] u = {u0, u1, u1, u0}, w = {0, 0, 1, 1};
        for (int i = 0; i < 4; i++) {
            v.addVertex(m, p[i][0], p[i][1], p[i][2]).setColor(col[0], col[1], col[2], alpha).setUv(u[i], w[i]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        }
    }

    // ------------------------------------------------------------------ on Epic Fight's body

    public static final class Patched extends PatchedLayer<AbstractClientPlayer, AbstractClientPlayerPatch<AbstractClientPlayer>, PlayerModel<AbstractClientPlayer>, HipLayer> {
        private static boolean playing(Layer l, AnimationManager.AnimationAccessor<?> anim) {
            return anim != null && !l.animationPlayer.isEmpty() && anim.get() == l.animationPlayer.getAnimation().get();
        }

        /** while the blade goes in or comes out the left hand turns the scabbard: its frame is animated in Tool_L */
        private static boolean handled(AbstractClientPlayerPatch<?> patch) {
            Layer base = patch.getClientAnimator().baseLayer, upper = patch.getClientAnimator().getCompositeLayer(Layer.Priority.MIDDLE);
            return playing(base, KLAnimations.SHEATHE) || playing(base, KLAnimations.IAI) || !upper.isOff() && playing(upper, KLAnimations.SHEATHE_QUICK);
        }

        @Override
        protected void renderLayer(AbstractClientPlayerPatch<AbstractClientPlayer> patch, AbstractClientPlayer p, HipLayer layer, PoseStack pose, MultiBufferSource buffer, int light,
                                   OpenMatrix4f[] poses, float bob, float yRot, float xRot, float partial) {
            if (p.isInvisible() || p.isSpectator()) {
                return;
            }
            Theme t = SamuraiClient.carried(p);
            var arm = patch.getArmature();
            OpenMatrix4f chest = poses[arm.searchJointByName("Chest").getId()];
            if (t != null) {
                boolean held = p.getMainHandItem().getItem() instanceof KatanaItem;
                pose.pushPose();
                if (held && handled(patch)) {
                    MathUtils.mulStack(pose, new OpenMatrix4f(GRIP).mulFront(poses[arm.searchJointByName("Tool_L").getId()]));
                } else {
                    MathUtils.mulStack(pose, new OpenMatrix4f(BODY).mulFront(chest));
                    pose.mulPose(HIP);
                }
                katana(t, !held || !KatanaRenderer.inHand(patch), pose, buffer, light);
                pose.popPose();
            }
            if (SamuraiClient.flying(p) != null) {
                pose.pushPose();
                MathUtils.mulStack(pose, new OpenMatrix4f(BODY).mulFront(chest));
                wings(p, pose, buffer, light, partial);
                pose.popPose();
            }
        }
    }
}
