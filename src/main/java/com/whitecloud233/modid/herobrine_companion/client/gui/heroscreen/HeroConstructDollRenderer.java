package com.whitecloud233.modid.herobrine_companion.client.gui.heroscreen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import com.whitecloud233.modid.herobrine_companion.client.render.HeroRenderer;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * Renders the Hero paper-doll directly inside the true-3D Neo-Constructivist perspective stage.
 * Draws layered screenprint offset echoes (Klein blue block & chalk halftone slice) followed by
 * the stylized primary figure and unshadowed emissive eyes so the entity merges structurally into the poster.
 */
public final class HeroConstructDollRenderer {

    private static final float FOV_DEG = 54.0f;
    private static final float TAN_HALF_FOV = (float) Math.tan(Math.toRadians(FOV_DEG * 0.5));
    private static final float STAGE_Z = -3.28f;
    private static final float DOLL_SCALE = 0.96f;

    // Front-upper-left key light ensures oblique 3/4 face & chest stay brightly readable while side planes carry halftones.
    private static final float LIGHT_X = -0.20f;
    private static final float LIGHT_Y = 0.56f;
    private static final float LIGHT_Z = 0.80f;

    public record Projection(float centerX, float sternumY, float headTopY, float footY, float halfSpanX) {
    }

    private HeroConstructDollRenderer() {
    }

    public static Projection projectMetrics(int width, int height, float drawerAnim,
                                            float mouseNormX, float mouseNormY, float hoverBob) {
        float aspect = (float) Math.max(1, width) / (float) Math.max(1, height);
        float hx = computeStageX(drawerAnim, mouseNormX);
        float hy = computeStageY(mouseNormY, hoverBob);
        float depth = -STAGE_Z;
        float halfH = depth * TAN_HALF_FOV;
        float halfW = halfH * aspect;

        float centerX = (0.5f + 0.5f * (hx / halfW)) * width;
        float sternumY = (0.5f - 0.5f * (hy / halfH)) * height;
        float headTopY = (0.5f - 0.5f * ((hy + 1.02f * DOLL_SCALE) / halfH)) * height;
        float footY = (0.5f - 0.5f * ((hy - 0.88f * DOLL_SCALE) / halfH)) * height;
        float halfSpanX = Math.max(44.0f, (0.64f * DOLL_SCALE / halfW) * width * 0.5f);
        return new Projection(centerX, sternumY, headTopY, footY, halfSpanX);
    }

    public static void render(HeroEntity dummyHero, HeroConstructPose.PoseFrame frame,
                              int width, int height, float timeSec, float reveal,
                              float drawerAnim, float mouseNormX, float mouseNormY,
                              float tension, boolean battleMode, float alertPulse) {
        if (dummyHero == null || reveal <= 0.01f) {
            return;
        }
        EntityRenderer<? super HeroEntity> raw = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummyHero);
        if (!(raw instanceof LivingEntityRenderer<?, ?> living) || !(living.getModel() instanceof PlayerModel<?> rawModel)) {
            return;
        }
        @SuppressWarnings("unchecked")
        PlayerModel<HeroEntity> model = (PlayerModel<HeroEntity>) rawModel;

        ResourceLocation skinTex = HeroRenderer.resolveSkinTexture(dummyHero);
        if (skinTex == null) {
            return;
        }
        ResourceLocation eyesTex = HeroRenderer.getEyesTexture(dummyHero);

        model.young = false;
        model.crouching = false;
        model.riding = false;
        model.attackTime = 0.0F;
        model.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        model.setupAnim(dummyHero, 0.0F, 0.0F, timeSec * 20.0F, 0.0F, 0.0F);

        float baseX = computeStageX(drawerAnim, mouseNormX);
        float baseY = computeStageY(mouseNormY, frame.hoverBob());
        float burst = tension * 0.09f + alertPulse * 0.06f;

        Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting savedSort = RenderSystem.getVertexSorting();
        PoseStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushPose();

        try {
            mvStack.setIdentity();
            RenderSystem.applyModelViewMatrix();

            float aspect = (float) Math.max(1, width) / (float) Math.max(1, height);
            Matrix4f persp = new Matrix4f().perspective((float) Math.toRadians(FOV_DEG), aspect, 0.05f, 100.0f);
            RenderSystem.setProjectionMatrix(persp, VertexSorting.DISTANCE_TO_ORIGIN);

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.enableCull();

            // 1. Klein-Blue Screenprint Offset Silhouette Echo (deeper Z, offset down-left)
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            renderDollPass(model, skinTex,
                    baseX - 0.24f - burst, baseY + 0.07f, STAGE_Z - 0.34f,
                    DOLL_SCALE * 1.02f, frame.tiltZDeg() - 1.5f, frame.yawYDeg() - 4.0f, frame.pitchXDeg(),
                    1.0f, timeSec, reveal * 0.86f, tension,
                    width, height, battleMode, alertPulse,
                    true, 18, 66, 255, Math.round(215 * reveal));

            // 2. Chalk-White Halftone Scan Slice Echo (intermediate Z, offset up-right)
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            renderDollPass(model, skinTex,
                    baseX + 0.16f + burst, baseY - 0.05f, STAGE_Z - 0.18f,
                    DOLL_SCALE * 1.005f, frame.tiltZDeg() + 1.2f, frame.yawYDeg() + 3.0f, frame.pitchXDeg(),
                    2.0f, timeSec, reveal * 0.62f, tension,
                    width, height, battleMode, alertPulse,
                    true, 224, 236, 255, Math.round(148 * reveal));

            // 3. Primary Constructivist Posterized Hero Pass
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            renderDollPass(model, skinTex,
                    baseX, baseY, STAGE_Z,
                    DOLL_SCALE, frame.tiltZDeg(), frame.yawYDeg(), frame.pitchXDeg(),
                    0.0f, timeSec, reveal, tension,
                    width, height, battleMode, alertPulse,
                    false, 255, 255, 255, Math.round(255 * reveal));

            // 4. Emissive White Eyes Pass (reuses Main Hero depth buffer to stay cleanly occluded on turned profile)
            if (eyesTex != null) {
                RenderSystem.depthMask(false);
                renderDollPass(model, eyesTex,
                        baseX, baseY, STAGE_Z + 0.004f,
                        DOLL_SCALE, frame.tiltZDeg(), frame.yawYDeg(), frame.pitchXDeg(),
                        3.0f, timeSec, reveal, tension,
                        width, height, battleMode, alertPulse,
                        true, 240, 248, 255, Math.round(255 * reveal));
                RenderSystem.depthMask(true);
            }
        } finally {
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            mvStack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(savedProj, savedSort);
        }
    }

    private static void renderDollPass(PlayerModel<HeroEntity> model, ResourceLocation texture,
                                       float hx, float hy, float hz, float scale,
                                       float tiltZ, float yawY, float pitchX,
                                       float shaderMode, float timeSec, float reveal, float tension,
                                       int width, int height, boolean battleMode, float alertPulse,
                                       boolean fallbackTintMode, int fbR, int fbG, int fbB, int fbA) {
        PoseStack pose = new PoseStack();
        pose.translate(hx, hy, hz);
        pose.mulPose(Axis.ZP.rotationDegrees(tiltZ));
        pose.mulPose(Axis.YP.rotationDegrees(yawY));
        pose.mulPose(Axis.XP.rotationDegrees(pitchX));
        // Determinant = (+1)*(-1)*(-1) = +1 so ModelPart cubes keep outside winding while flipping model +Y/-Z into camera space.
        pose.scale(scale, -scale, -scale);
        pose.translate(0.0f, -0.55f, 0.0f);

        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        ShaderInstance dollShader = HeroScreenShaders.doll();
        DollQuadCapture capture = new DollQuadCapture(
                buf, dollShader != null,
                fallbackTintMode, fbR, fbG, fbB, fbA,
                hy, scale
        );
        model.renderToBuffer(pose, capture, 0xF000F0, OverlayTexture.NO_OVERLAY, 1.0f, 1.0f, 1.0f, 1.0f);

        RenderSystem.setShaderTexture(0, texture);
        if (dollShader != null) {
            RenderSystem.setShader(() -> dollShader);
            dollShader.safeGetUniform("DollParams").set(shaderMode, timeSec, reveal, tension);
            dollShader.safeGetUniform("DollMetrics").set((float) width, (float) height, battleMode ? 1.0f : 0.0f, alertPulse);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        }
        BufferUploader.drawWithShader(buf.end());
    }

    private static float computeStageX(float drawerAnim, float mouseNormX) {
        return -0.88f - drawerAnim * 0.60f + mouseNormX * 0.12f;
    }

    private static float computeStageY(float mouseNormY, float hoverBob) {
        return -0.10f + hoverBob - mouseNormY * 0.08f;
    }

    /**
     * Captures ModelPart quad vertices in camera space and encodes per-vertex
     * directional shade (R), Fresnel rim (G), vertical height gradient (B), and alpha (A).
     */
    private static final class DollQuadCapture implements VertexConsumer {
        private final BufferBuilder out;
        private final boolean hasCustomShader;
        private final boolean flatTint;
        private final int fbR, fbG, fbB, fbA;
        private final float centerY, invHeight;

        private float x, y, z;
        private float nx, ny, nz = 1.0f;
        private float u, v;
        private int cr = 255, cg = 255, cb = 255, ca = 255;

        DollQuadCapture(BufferBuilder out, boolean hasCustomShader,
                        boolean flatTint, int fbR, int fbG, int fbB, int fbA,
                        float centerY, float scale) {
            this.out = out;
            this.hasCustomShader = hasCustomShader;
            this.flatTint = flatTint;
            this.fbR = fbR;
            this.fbG = fbG;
            this.fbB = fbB;
            this.fbA = fbA;
            this.centerY = centerY;
            this.invHeight = 1.0f / Math.max(0.5f, 2.0f * scale);
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            this.x = (float) x;
            this.y = (float) y;
            this.z = (float) z;
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            this.cr = r;
            this.cg = g;
            this.cb = b;
            this.ca = a;
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer normal(float nx, float ny, float nz) {
            float lenSq = nx * nx + ny * ny + nz * nz;
            if (lenSq > 1e-6f) {
                float inv = (float) Mth.fastInvSqrt(lenSq);
                this.nx = nx * inv;
                this.ny = ny * inv;
                this.nz = nz * inv;
            }
            return this;
        }

        @Override
        public void endVertex() {
            float ndotl = Mth.clamp((nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z) * 0.5f + 0.5f, 0.0f, 1.0f);
            float vInvLen = (float) Mth.fastInvSqrt(Math.max(1e-5f, x * x + y * y + z * z));
            float vx = -x * vInvLen;
            float vy = -y * vInvLen;
            float vz = -z * vInvLen;
            float fresnel = 1.0f - Mth.clamp(Math.abs(nx * vx + ny * vy + nz * vz), 0.0f, 1.0f);
            float rim = (float) Math.pow(fresnel, 1.65);
            float heightGrad = Mth.clamp((y - (centerY - 0.95f)) * invHeight, 0.0f, 1.0f);

            int outR, outG, outB, outA;
            if (hasCustomShader) {
                outR = Math.round(ndotl * 255.0f);
                outG = Math.round(rim * 255.0f);
                outB = Math.round(heightGrad * 255.0f);
                outA = flatTint ? fbA : ca;
            } else if (flatTint) {
                outR = fbR;
                outG = fbG;
                outB = fbB;
                outA = fbA;
            } else {
                float shade = 0.45f + ndotl * 0.55f;
                outR = Math.round(cr * shade * 0.85f);
                outG = Math.round(cg * shade * 0.92f);
                outB = Math.round(cb * Math.min(1.0f, shade * 1.08f));
                outA = ca;
            }
            out.vertex(x, y, z).color(outR, outG, outB, outA).uv(u, v).endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
        }

        @Override
        public void unsetDefaultColor() {
        }
    }
}
