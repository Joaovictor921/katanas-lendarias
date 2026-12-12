package com.katanaslendarias.client.fx;

import com.katanaslendarias.KatanasLendarias;
import com.katanaslendarias.net.FxPayload;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = KatanasLendarias.MODID, value = Dist.CLIENT)
public final class FxClient {
    private static final List<Fx> ACTIVE = new ArrayList<>();
    private static float flash;
    private static float[] flashColor = {1, 1, 1};
    private static float shake;
    private static float tint;
    private static final List<float[]> CRACKS = new ArrayList<>();
    private static int shatterAge, shatterLife;
    private static int tintTicks;
    private static float[] tintColor = {0, 0, 0};

    private FxClient() {
    }

    public static void spawn(FxPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        int t = p.theme();
        int life = p.life();
        FxSounds.play(p);
        switch (p.kind()) {
            case FxPayload.SLASH -> add(new Fx.Slash(p.pos(), p.vec(), p.a(), p.b(), t, life));
            case FxPayload.HIT -> {
                add(new Fx.Hit(p.pos(), p.vec(), p.a(), t, life));
                add(new Fx.Sparks(p.pos(), 10, 0.45F, t, 12));
            }
            case FxPayload.CUT_X -> {
                add(new Fx.CutX(p.pos(), p.a(), t, life));
                add(new Fx.Sparks(p.pos(), 18, 0.6F, t, 14));
            }
            case FxPayload.RING -> {
                // big shockwaves are dust now (RealFx.Blast), only the small magic rings remain
                if (p.a() < 17) {
                    add(new Fx.Ring(p.pos(), p.vec(), p.a(), t, life));
                }
            }
            case FxPayload.PILLAR -> {
                if (t == 10 || t == 14 || t == 18 || t == 19 || t == 20 || t == 22) {
                    Real.add(new RealFx.Spike(p.pos(), p.a(), Math.max(0.6, p.b() * 1.25), t, life));
                } else if (p.b() < 1) {
                    // the huge light columns of the finales gave way to the realistic explosions
                    add(new Fx.Pillar(p.pos(), p.a(), p.b(), t, life));
                }
            }
            case FxPayload.GATE -> add(new Fx.Gate(p.pos(), p.vec(), p.a(), t, life));
            case FxPayload.STREAK -> add(new Fx.Streak(p.pos(), p.vec(), p.a(), t, life));
            case FxPayload.LIGHTNING -> add(new Fx.Lightning(p.pos(), p.vec(), t, life));
            case FxPayload.BLACK_HOLE -> Real.add(new RealFx.Hole(p.pos(), p.a(), p.b(), t, life));
            case FxPayload.DOME -> {
                if (p.a() < 2) {
                    add(new Fx.Dome(p.pos(), p.a(), t, life));
                } else if ((p.a() < 9 || t == 1) && !Real.blastNear(p.pos(), p.a())) {
                    // the finales' big domes are replaced by the explosion of the crater (BLAST)
                    Real.add(new RealFx.Blast(p.pos(), p.a() * 0.75, 1, t));
                }
            }
            case FxPayload.SPARKS -> add(new Fx.Sparks(p.pos(), (int) p.a(), p.b(), t, life));
            case FxPayload.AURA -> add(new Fx.Aura(p.pos(), p.a(), t, life));
            case FxPayload.PORTAL_WALL -> add(new Fx.PortalWall(p.pos(), p.vec(), p.a(), t, life));
            case FxPayload.SPIRAL -> add(new Fx.Spiral(p.pos(), p.a(), t, life));
            case FxPayload.SHATTER -> {
                if (mc.player != null && viewer(mc, p.pos()) < 100) {
                    startShatter(life);
                }
            }
            case FxPayload.SUN -> {
                if (p.a() < 0.6F) {
                    add(new Fx.Sun(p.pos(), p.vec(), p.a(), p.b(), t, life));
                } else {
                    RealFx.Body.Kind k = t == 1 && p.a() >= 5 ? RealFx.Body.Kind.BLOODMOON : t == 21 ? RealFx.Body.Kind.METEOR
                        : t == 15 ? RealFx.Body.Kind.ROCK : RealFx.Body.Kind.ORB;
                    Real.add(new RealFx.Body(k, p.pos(), p.vec(), p.a(), p.b(), t, life));
                }
            }
            case FxPayload.BLAST -> Real.add(new RealFx.Blast(p.pos(), p.a(), (int) p.b(), t));
            case FxPayload.MIST -> Real.add(new RealFx.Mist(p.pos(), p.a(), p.b(), t, life));
            case FxPayload.HYDRA -> Real.add(new RealHydra(p.pos(), life));
            case FxPayload.CINE -> CineCamera.cue(p);
            case FxPayload.GHOST -> Real.add(new ArmorFx.Ghost(p.pos(), p.vec(), (int) p.a(), com.katanaslendarias.armor.ArmorSet.byId((int) p.b()), t, life));
            case FxPayload.SPECTER -> Real.add(new ArmorFx.Specter(p.pos(), p.vec(), (int) p.a(), p.b() > 0, life));
            case FxPayload.SHELL -> Real.add(new ArmorFx.Shell(p.pos(), (int) p.a(), p.b(), t, life));
            case FxPayload.SOL -> Real.add(new RealFx.Sol(p.pos(), p.vec(), p.a(), p.b(), life));
            case FxPayload.UPHEAVAL -> Real.add(new ArmorFx.Upheaval(p.pos(), p.a(), p.b(), life));
            case FxPayload.MOON -> {
                Vec3 from = p.pos();
                if (t == 24) {
                    // the moon of the game itself leaves the sky: same direction, same apparent size
                    Vec3 sky = NightSky.begin(life);
                    if (sky != null && mc.player != null) {
                        from = mc.player.getEyePosition().add(sky.scale(Math.min(p.a() / 0.05, mc.gameRenderer.getDepthFar() * 0.8)));
                    }
                }
                Real.add(new RealFx.Body(t == 24 ? RealFx.Body.Kind.MOON : t == 11 ? RealFx.Body.Kind.METEOR : RealFx.Body.Kind.ROCK, from, p.vec(), p.a(), p.b(), t, life));
            }
            case FxPayload.WAVE -> Real.add(new RealFx.Wave(p.pos(), p.vec(), p.a(), p.b(), life));
            case FxPayload.TORNADO -> Real.add(new RealFx.Tornado(p.pos(), p.a(), p.b(), life));
            case FxPayload.TINT -> {
                if (mc.player != null && viewer(mc, p.pos()) < 100) {
                    tint = p.a();
                    tintTicks = life;
                    tintColor = Fx.PALETTE[Math.floorMod(t, Fx.PALETTE.length)][2];
                }
            }
            case FxPayload.FLASH -> {
                if (mc.player != null && viewer(mc, p.pos()) < 90) {
                    float[] c = Fx.PALETTE[Math.floorMod(t, Fx.PALETTE.length)][0];
                    flash = Math.max(flash, p.a());
                    flashColor = c;
                }
            }
            case FxPayload.SHAKE -> {
                if (mc.player != null) {
                    double d = viewer(mc, p.pos()) * 0.6;
                    shake = Math.max(shake, (float) (p.a() * Mth.clamp(1 - d / 40.0, 0, 1)));
                }
            }
            default -> {
            }
        }
    }

    /** distance from the player or from the film camera, whichever is closer */
    private static double viewer(Minecraft mc, Vec3 p) {
        return Math.min(mc.player.position().distanceTo(p), mc.gameRenderer.getMainCamera().getPosition().distanceTo(p));
    }

    static float shake() {
        return shake;
    }

    static void kick(float v) {
        shake = Math.max(shake, v);
        flash = Math.max(flash, Math.min(1, v * 0.25F));
        flashColor = new float[] {1, 0.97F, 0.9F};
    }

    /** the film is over: leftovers on the screen go away */
    static void refresh() {
        tintTicks = Math.min(tintTicks, 5);
    }

    private static void startShatter(int life) {
        CRACKS.clear();
        java.util.Random r = new java.util.Random();
        float cx = 0.45F + r.nextFloat() * 0.1F, cy = 0.4F + r.nextFloat() * 0.2F;
        for (int i = 0; i < 16; i++) {
            double ang = i * Math.PI * 2 / 16 + r.nextGaussian() * 0.12;
            float x = cx, y = cy;
            for (int j = 0; j < 7; j++) {
                float len = 0.05F + r.nextFloat() * 0.09F;
                double a2 = ang + r.nextGaussian() * 0.25;
                float nx = x + (float) Math.cos(a2) * len, ny = y + (float) Math.sin(a2) * len * 1.6F;
                CRACKS.add(new float[]{x, y, nx, ny, 1.0F - j * 0.08F});
                if (r.nextFloat() < 0.35F) {
                    double b2 = a2 + (r.nextBoolean() ? 1.2 : -1.2);
                    CRACKS.add(new float[]{nx, ny, nx + (float) Math.cos(b2) * len * 0.7F, ny + (float) Math.sin(b2) * len, 0.6F});
                }
                x = nx;
                y = ny;
            }
        }
        // concentric breaks
        for (int ring = 1; ring <= 3; ring++) {
            float rr = 0.06F * ring + 0.03F;
            for (int i = 0; i < 16; i++) {
                if (r.nextFloat() < 0.3F) {
                    continue;
                }
                double a0 = i * Math.PI * 2 / 16, a1 = (i + 1) * Math.PI * 2 / 16;
                CRACKS.add(new float[]{cx + (float) Math.cos(a0) * rr, cy + (float) Math.sin(a0) * rr * 1.6F,
                    cx + (float) Math.cos(a1) * rr, cy + (float) Math.sin(a1) * rr * 1.6F, 0.7F});
            }
        }
        shatterAge = 0;
        shatterLife = Math.max(8, life);
        flash = Math.max(flash, 0.9F);
        flashColor = new float[]{1, 1, 1};
    }

    public static void add(Fx fx) {
        if (ACTIVE.size() < 600) {
            ACTIVE.add(fx);
        }
    }

    /** Light trail behind a flying blade, called from the entity's client tick. */
    public static void bladeTrail(Vec3 from, Vec3 to, float scale, int theme) {
        add(new Fx.Streak(from, to, 0.05F + scale * 0.05F, theme, 6));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ACTIVE.clear();
            Real.OBJS.clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        ACTIVE.removeIf(fx -> !fx.tick());
        Real.tick();
        NightSky.tick();
        flash *= 0.8F;
        if (shatterAge < shatterLife) {
            shatterAge++;
        }
        if (tintTicks > 0) {
            tintTicks--;
        } else {
            tint *= 0.85F;
        }
        shake *= 0.86F;
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        // Real effects go after the clouds. With a shader pack everything waits for the finished frame: in the middle of it the
        // pack would relight, fog or drop our geometry, above all in other mods' dimensions (Vanguard's isle, the End, ...).
        boolean pack = IrisCompat.shaderPackInUse();
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (pack && stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
            glow(event);
            Real.render(event);
        } else if (!pack && stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            glow(event);
        } else if (!pack && stage == RenderLevelStageEvent.Stage.AFTER_WEATHER) {
            Real.render(event);
        }
    }

    private static void glow(RenderLevelStageEvent event) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 up = new Vec3(camera.getUpVector());
        Vec3 left = new Vec3(camera.getLeftVector());

        boolean anyAlpha = false;
        for (Fx fx : ACTIVE) {
            anyAlpha |= fx.hasAlpha();
        }
        if (anyAlpha) {
            BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            for (Fx fx : ACTIVE) {
                if (fx.hasAlpha() && !hidden(fx)) {
                    fx.alpha(b, cam, partial, up, left);
                }
            }
            draw(event, b, false);
        }
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Fx fx : ACTIVE) {
            if (!hidden(fx)) {
                fx.add(b, cam, partial, up, left);
            }
        }
        draw(event, b, true);
    }

    /** the rising light of the aiming stance would cover the close shots */
    private static boolean hidden(Fx fx) {
        return fx instanceof Fx.Aura && CineCamera.active();
    }

    private static void draw(RenderLevelStageEvent event, BufferBuilder b, boolean additive) {
        MeshData mesh = b.build();
        if (mesh == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ShaderInstance shader = GameRenderer.getPositionColorShader();
        shader.setDefaultUniforms(VertexFormat.Mode.QUADS, event.getModelViewMatrix(), event.getProjectionMatrix(), mc.getWindow());
        RenderSystem.enableBlend();
        if (additive) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        }
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        shader.apply();
        BufferUploader.draw(mesh);
        shader.clear();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    @SubscribeEvent
    public static void gui(RenderGuiEvent.Post event) {
        overlay(event.getGuiGraphics());
    }

    static void overlay(net.minecraft.client.gui.GuiGraphics g) {
        if (tint > 0.01F) {
            // the film shows the real sky: only a hint of the colour grading stays
            int a = (int) (Mth.clamp(CineCamera.active() ? tint * 0.3F : tint, 0, 1) * 255);
            int col = a << 24 | (int) (tintColor[0] * 255) << 16 | (int) (tintColor[1] * 255) << 8 | (int) (tintColor[2] * 255);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), col);
        }
        if (shatterAge < shatterLife && !CRACKS.isEmpty()) {
            float w = g.guiWidth(), h = g.guiHeight();
            float fade = 1 - shatterAge / (float) shatterLife;
            var vc = g.bufferSource().getBuffer(net.minecraft.client.renderer.RenderType.gui());
            var m = g.pose().last().pose();
            for (float[] c : CRACKS) {
                float x0 = c[0] * w, y0 = c[1] * h, x1 = c[2] * w, y1 = c[3] * h;
                float dx = x1 - x0, dy = y1 - y0;
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                if (len < 0.01F) {
                    continue;
                }
                float th = 0.9F * c[4];
                float nx = -dy / len * th, ny = dx / len * th;
                int a = (int) (255 * fade * c[4]);
                int col = a << 24 | 0xFFFFFF;
                vc.addVertex(m, x0 + nx, y0 + ny, 0).setColor(col);
                vc.addVertex(m, x0 - nx, y0 - ny, 0).setColor(col);
                vc.addVertex(m, x1 - nx, y1 - ny, 0).setColor(col);
                vc.addVertex(m, x1 + nx, y1 + ny, 0).setColor(col);
            }
            g.flush();
        }
        if (flash > 0.01F) {
            int a = (int) (Mth.clamp(flash, 0, 1) * 200);
            int col = a << 24 | (int) (flashColor[0] * 255) << 16 | (int) (flashColor[1] * 255) << 8 | (int) (flashColor[2] * 255);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), col);
        }
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (shake > 0.01F && !CineCamera.active()) {
            double t = (Minecraft.getInstance().level != null ? Minecraft.getInstance().level.getGameTime() : 0) + event.getPartialTick();
            event.setYaw(event.getYaw() + (float) (Math.sin(t * 2.7) * shake * 1.6));
            event.setPitch(event.getPitch() + (float) (Math.cos(t * 3.3) * shake * 1.3));
            event.setRoll(event.getRoll() + (float) (Math.sin(t * 4.1) * shake * 1.0));
        }
    }

    static Iterator<Fx> iterator() {
        return ACTIVE.iterator();
    }
}
