package com.whitecloud233.modid.herobrine_companion.client.gui.heroscreen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Multi-layer Neo-Constructivist renderer combining:
 * 1) Fullscreen GLSL backdrop over darkened live world
 * 2) True 3D perspective stage (End Ring monolith, curved typography ribbons, fracture branches)
 * 3) GPU SDF focal orbits, Poppy-Starburst, Klein-blue trust moon arc, and heartbeat pulse
 * 4) Foreground Klein-blue telemetry strip and vector leader lines
 */
public final class HeroPerspectiveRenderer {

    private HeroPerspectiveRenderer() {
    }

    public static void drawBackdrop(GuiGraphics guiGraphics, int width, int height,
                                    float timeSec, float reveal, float mouseNormX, float mouseNormY,
                                    float trustNorm, boolean battleMode, float alertPulse,
                                    boolean visitedEndRing, boolean drawerOpen) {
        guiGraphics.flush();
        ShaderInstance shader = HeroScreenShaders.bg();
        if (shader != null) {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            RenderSystem.setShader(() -> shader);
            shader.safeGetUniform("UiMetrics").set((float) width, (float) height, timeSec, reveal);
            shader.safeGetUniform("UiState").set(mouseNormX, mouseNormY, trustNorm, battleMode ? 1.0f : 0.0f);
            shader.safeGetUniform("UiExtra").set(alertPulse, visitedEndRing ? 1.0f : 0.0f, drawerOpen ? 1.0f : 0.0f, 0.0f);

            Matrix4f mat = guiGraphics.pose().last().pose();
            BufferBuilder buf = Tesselator.getInstance().getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buf.vertex(mat, 0, height, 0).uv(0f, 1f).endVertex();
            buf.vertex(mat, width, height, 0).uv(1f, 1f).endVertex();
            buf.vertex(mat, width, 0, 0).uv(1f, 0f).endVertex();
            buf.vertex(mat, 0, 0, 0).uv(0f, 0f).endVertex();
            BufferUploader.drawWithShader(buf.end());

            RenderSystem.enableCull();
        } else {
            // Safe software fallback if shaders are unavailable.
            guiGraphics.fillGradient(0, 0, width, height, 0xCC060A18, 0xE202030A);
        }
    }

    public static void drawBackPerspectiveStage(int width, int height, float timeSec, float reveal,
                                                float drawerAnim, float mouseNormX, float mouseNormY,
                                                boolean battleMode, float alertPulse) {
        HeroConstructTextures.ensureLoaded();

        Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting savedSort = RenderSystem.getVertexSorting();
        PoseStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushPose();

        try {
            mvStack.setIdentity();
            RenderSystem.applyModelViewMatrix();

            float aspect = (float) Math.max(1, width) / (float) Math.max(1, height);
            Matrix4f persp = new Matrix4f().perspective((float) Math.toRadians(54.0f), aspect, 0.05f, 100.0f);
            RenderSystem.setProjectionMatrix(persp, VertexSorting.DISTANCE_TO_ORIGIN);

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            float slide = 1.0f - easeOutCubic(reveal);
            float drawerShift = -drawerAnim * 0.42f;
            float yawPar = mouseNormX * 6.5f;
            float pitchPar = -mouseNormY * 4.5f;
            float chroma = alertPulse > 0.01f ? 0.008f : (battleMode ? 0.0038f : 0.0016f) + slide * 0.01f;
            float glow = battleMode ? 0.45f : 0.15f;

            PoseStack stage = new PoseStack();

            // 1. Monumental Bleed-Cropped Shear Wall Typography ("END RING // WATCHER") rising steeply behind monolith
            stage.pushPose();
            stage.translate(-0.78f + drawerShift * 0.75f - slide * 0.6f, 0.54f - mouseNormY * 0.09f, -4.35f);
            stage.mulPose(Axis.ZP.rotationDegrees(-57.0f));
            stage.mulPose(Axis.YP.rotationDegrees(18.0f + yawPar * 0.7f));
            stage.mulPose(Axis.XP.rotationDegrees(-10.0f + pitchPar * 0.5f));
            drawDecalQuad(stage.last().pose(), HeroConstructTextures.typography(),
                    -3.4f, -0.64f, 3.4f, 0.64f,
                    0.01f, 0.01f, 0.99f, 0.21f,
                    236, 244, 255, Math.round(178 * reveal), timeSec, reveal, chroma, glow);
            stage.popPose();

            // 2. Plunging Perspective Floor Wall ("THE LAST LIGHT AT THE EDGE")
            stage.pushPose();
            stage.translate(-0.92f + drawerShift * 0.65f - slide * 0.8f, -1.36f, -4.05f);
            stage.mulPose(Axis.XP.rotationDegrees(-66.0f + pitchPar * 0.6f));
            stage.mulPose(Axis.YP.rotationDegrees(22.0f + yawPar * 0.7f));
            stage.mulPose(Axis.ZP.rotationDegrees(-12.0f));
            drawDecalQuad(stage.last().pose(), HeroConstructTextures.typography(),
                    -3.3f, -0.56f, 3.4f, 0.56f,
                    0.01f, 0.22f, 0.99f, 0.39f,
                    220, 234, 255, Math.round(165 * reveal), timeSec, reveal, chroma, glow);
            stage.popPose();

            // 3. Fracture branches & poppy spores erupting outward from behind Hero's raised arm
            stage.pushPose();
            stage.translate(-0.32f + drawerShift * 0.78f + mouseNormX * 0.10f, 0.28f - mouseNormY * 0.08f + (float) Math.sin(timeSec * 0.6f) * 0.02f, -4.05f);
            stage.mulPose(Axis.YP.rotationDegrees(-14.0f + yawPar * 0.8f));
            stage.mulPose(Axis.XP.rotationDegrees(10.0f + pitchPar * 0.6f));
            stage.mulPose(Axis.ZP.rotationDegrees(-16.0f));
            drawDecalQuad(stage.last().pose(), HeroConstructTextures.branches(),
                    -1.65f, -1.65f, 1.65f, 1.65f,
                    0f, 0f, 1f, 1f,
                    240, 247, 255, Math.round(215 * reveal), timeSec, reveal, chroma, glow);
            stage.popPose();

            // 4. Colossal Hard-Edged Brutalist Split-Value Monolith & Interlocking Trusses (bleeds top & bottom edges)
            stage.pushPose();
            stage.translate(-1.35f + drawerShift * 0.85f - slide * 1.1f + mouseNormX * 0.14f, -0.04f - mouseNormY * 0.11f, -3.72f);
            stage.mulPose(Axis.YP.rotationDegrees(30.0f + yawPar));
            stage.mulPose(Axis.XP.rotationDegrees(-16.0f + pitchPar));
            stage.mulPose(Axis.ZP.rotationDegrees(-12.0f + (float) Math.sin(timeSec * 0.25f) * 1.2f));
            drawDecalQuad(stage.last().pose(), HeroConstructTextures.monolith(),
                    -2.38f, -2.38f, 2.38f, 2.38f,
                    0f, 0f, 1f, 1f,
                    245, 250, 255, Math.round(235 * reveal), timeSec, reveal, chroma, glow * 0.55f);
            stage.popPose();

            // 6. Upper Dark Ink / Klein-Blue Crossbeam Placard ("HEROBRINE // 0X4E_4F_54") cleanly clear of m7
            stage.pushPose();
            stage.translate(-0.72f + drawerShift * 0.65f + mouseNormX * 0.12f, 1.16f - mouseNormY * 0.08f, -4.45f);
            stage.mulPose(Axis.ZP.rotationDegrees(7.5f));
            stage.mulPose(Axis.YP.rotationDegrees(-22.0f + yawPar * 0.7f));
            stage.mulPose(Axis.XP.rotationDegrees(20.0f + pitchPar * 0.6f));
            drawDecalQuad(stage.last().pose(), HeroConstructTextures.typography(),
                    -2.20f, -0.23f, 2.20f, 0.23f,
                    0.01f, 0.610f, 0.99f, 0.785f,
                    255, 255, 255, Math.round(225 * reveal), timeSec, reveal, chroma * 0.8f, glow);
            stage.popPose();

            // 7. Upper-right tilted telemetry stamp & barcode ("OVERWORLD <> END_RING") tucked cleanly top-right
            stage.pushPose();
            stage.translate(2.38f + mouseNormX * 0.08f, 1.94f - mouseNormY * 0.07f, -4.95f);
            stage.mulPose(Axis.XP.rotationDegrees(18.0f + pitchPar * 0.5f));
            stage.mulPose(Axis.YP.rotationDegrees(-22.0f + yawPar * 0.6f));
            stage.mulPose(Axis.ZP.rotationDegrees(-6.0f));
            drawDecalQuad(stage.last().pose(), HeroConstructTextures.typography(),
                    -1.65f, -0.21f, 1.65f, 0.21f,
                    0.02f, 0.80f, 0.98f, 0.97f,
                    195, 222, 255, Math.round(180 * reveal), timeSec, reveal, chroma * 0.7f, glow);
            stage.popPose();
        } finally {
            mvStack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(savedProj, savedSort);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        }
    }

    /**
     * Foreground 3D architectural beam crossing IN FRONT of Hero's lower shins/boots
     * so the paper-doll embeds structurally between the monolith behind and the white placard ahead.
     */
    public static void drawFrontPerspectiveBeam(int width, int height, float timeSec, float reveal,
                                                float drawerAnim, float mouseNormX, float mouseNormY,
                                                boolean battleMode, float alertPulse) {
        HeroConstructTextures.ensureLoaded();

        Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting savedSort = RenderSystem.getVertexSorting();
        PoseStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushPose();

        try {
            mvStack.setIdentity();
            RenderSystem.applyModelViewMatrix();

            float aspect = (float) Math.max(1, width) / (float) Math.max(1, height);
            Matrix4f persp = new Matrix4f().perspective((float) Math.toRadians(54.0f), aspect, 0.05f, 100.0f);
            RenderSystem.setProjectionMatrix(persp, VertexSorting.DISTANCE_TO_ORIGIN);

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            float slide = 1.0f - easeOutCubic(reveal);
            float drawerShift = -drawerAnim * 0.42f;
            float yawPar = mouseNormX * 6.5f;
            float pitchPar = -mouseNormY * 4.5f;
            float chroma = alertPulse > 0.01f ? 0.008f : (battleMode ? 0.0038f : 0.0016f) + slide * 0.01f;
            float glow = battleMode ? 0.45f : 0.15f;

            PoseStack stage = new PoseStack();
            stage.pushPose();
            stage.translate(-0.76f + drawerShift * 0.85f + mouseNormX * 0.16f, -0.92f - mouseNormY * 0.09f, -3.02f);
            stage.mulPose(Axis.ZP.rotationDegrees(-8.0f));
            stage.mulPose(Axis.YP.rotationDegrees(16.0f + yawPar * 1.05f));
            stage.mulPose(Axis.XP.rotationDegrees(-16.0f + pitchPar * 0.85f));
            drawDecalQuad(stage.last().pose(), HeroConstructTextures.typography(),
                    -2.75f, -0.215f, 2.85f, 0.215f,
                    0.01f, 0.415f, 0.99f, 0.585f,
                    255, 255, 255, Math.round(240 * reveal), timeSec, reveal, chroma, glow * 0.5f);
            stage.popPose();
        } finally {
            mvStack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(savedProj, savedSort);
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        }
    }

    public static void drawFocalOrbits(GuiGraphics guiGraphics, float centerX, float centerY, float halfSize,
                                      float timeSec, float reveal, float mouseNormX, float mouseNormY,
                                      float trustNorm, boolean battleMode, float alertPulse, boolean visitedEndRing) {
        guiGraphics.flush();
        ShaderInstance shader = HeroScreenShaders.orbit();
        if (shader == null) {
            return;
        }
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        RenderSystem.setShader(() -> shader);
        shader.safeGetUniform("UiMetrics").set(halfSize * 2.0f, halfSize * 2.0f, timeSec, reveal);
        shader.safeGetUniform("UiState").set(mouseNormX, mouseNormY, trustNorm, battleMode ? 1.0f : 0.0f);
        shader.safeGetUniform("UiExtra").set(alertPulse, visitedEndRing ? 1.0f : 0.0f, 0.0f, 0.0f);

        Matrix4f mat = guiGraphics.pose().last().pose();
        float x0 = centerX - halfSize;
        float x1 = centerX + halfSize;
        float y0 = centerY - halfSize;
        float y1 = centerY + halfSize;

        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        buf.vertex(mat, x0, y1, 0).uv(0f, 1f).endVertex();
        buf.vertex(mat, x1, y1, 0).uv(1f, 1f).endVertex();
        buf.vertex(mat, x1, y0, 0).uv(1f, 0f).endVertex();
        buf.vertex(mat, x0, y0, 0).uv(0f, 0f).endVertex();
        BufferUploader.drawWithShader(buf.end());

        RenderSystem.enableCull();
    }

    public static void drawForegroundAccents(GuiGraphics guiGraphics, int width, int height, int stripW,
                                             HeroConstructDollRenderer.Projection heroProj, int railX,
                                             float timeSec, float reveal, boolean battleMode, float alertPulse) {
        guiGraphics.flush();

        // 1. Left electric Klein-blue procedural telemetry strip.
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        drawTexturedQuad2D(guiGraphics.pose().last().pose(), HeroConstructTextures.sidebar(),
                0, 0, stripW, height, 0f, 0f, 1f, 1f, 255, 255, 255, Math.round(240 * reveal));

        // Vertical telemetry beacon dot sliding along the seam.
        float pulseY = ((timeSec * 0.16f) % 1.0f) * Math.max(40, height - 30) + 15;
        int beaconColor = alertPulse > 0.01f ? 0xFFFF4050 : (battleMode ? 0xFF70D8FF : 0xFFFFFFFF);
        guiGraphics.fill(stripW - 2, Math.round(pulseY) - 3, stripW + 2, Math.round(pulseY) + 3, beaconColor);

        // 2. Tectonic blueprint beam & diagonal elbow conduit anchored to the 3D Hero's projected shoulder/sternum.
        int beamY = Math.round(heroProj.sternumY() - 8.0f);
        int elbowX = Math.round(Mth.lerp(0.48f, heroProj.centerX(), railX));
        int stepY = Math.round(height * 0.36f);
        int heroAnchorX = Math.round(heroProj.centerX() + heroProj.halfSpanX() * 0.42f);

        // Top horizontal datum rule bridging the left Klein-blue strip cleanly across the top header zone.
        guiGraphics.fill(stripW, 27, width, 28, 0x773B7CFF);

        // Stepped orthogonal conduit strapping the embedded 3D Hero focal point to the right slabs.
        guiGraphics.fill(heroAnchorX, beamY, elbowX, beamY + 2, 0xCCEDF3FF);
        guiGraphics.fill(elbowX, Math.min(beamY, stepY), elbowX + 1, Math.max(beamY, stepY) + 1, 0xAA3B7CFF);
        guiGraphics.fill(elbowX, stepY, width - 12, stepY + 1, 0xAA3B7CFF);

        // Crisp registration diamond at the structural elbow joint.
        guiGraphics.fill(elbowX - 2, beamY - 2, elbowX + 3, beamY + 3, 0xFF1448FF);
        guiGraphics.fill(elbowX - 1, beamY - 1, elbowX + 2, beamY + 2, 0xFFFFFFFF);

        // Open editorial viewfinder ticks at crown & lateral shoulder (never boxing the legs so the white crossbeam cuts naturally).
        int cLen = 10;
        int fx0 = Math.round(heroProj.centerX() - heroProj.halfSpanX() * 1.08f);
        int fy0 = Math.max(32, Math.round(heroProj.headTopY() - 4.0f));
        int fx1 = Math.round(heroProj.centerX() + heroProj.halfSpanX() * 1.16f);
        drawBracket(guiGraphics, fx0, fy0, cLen, 1, 1, 0xAAE2ECFF);
        drawBracket(guiGraphics, fx1, Math.round(heroProj.sternumY() - 24.0f), 8, -1, 1, 0xCC1448FF);

        // Architectural vertical spine tick rail flanking the right channel zone.
        int spineX = width - 4;
        guiGraphics.fill(spineX, 28, width, height - 16, 0xDD1244FF);
    }

    private static void drawBracket(GuiGraphics g, int x, int y, int len, int dx, int dy, int col) {
        int xEnd = x + dx * len;
        int yEnd = y + dy * len;
        g.fill(Math.min(x, xEnd), y, Math.max(x, xEnd) + 1, y + 1, col);
        g.fill(x, Math.min(y, yEnd), x + 1, Math.max(y, yEnd) + 1, col);
    }

    private static void drawDecalQuad(Matrix4f mat, ResourceLocation tex,
                                      float x0, float y0, float x1, float y1,
                                      float u0, float v0, float u1, float v1,
                                      int r, int g, int b, int a,
                                      float timeSec, float reveal, float chroma, float glow) {
        if (a <= 1) return;
        ShaderInstance decal = HeroScreenShaders.decal();
        RenderSystem.setShaderTexture(0, tex);
        if (decal != null) {
            RenderSystem.setShader(() -> decal);
            decal.safeGetUniform("DecalParams").set(timeSec, reveal, chroma, glow);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        }
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        buf.vertex(mat, x0, y1, 0).color(r, g, b, a).uv(u0, v0).endVertex();
        buf.vertex(mat, x1, y1, 0).color(r, g, b, a).uv(u1, v0).endVertex();
        buf.vertex(mat, x1, y0, 0).color(r, g, b, a).uv(u1, v1).endVertex();
        buf.vertex(mat, x0, y0, 0).color(r, g, b, a).uv(u0, v1).endVertex();
        BufferUploader.drawWithShader(buf.end());
    }

    private static void drawCurvedRibbon(Matrix4f mat, ResourceLocation tex,
                                         float radius, float ribbonHeight,
                                         float startAngle, float endAngle, int segments,
                                         float u0, float v0, float u1, float v1,
                                         int r, int g, int b, int a,
                                         float timeSec, float reveal, float chroma, float glow) {
        if (a <= 1) return;
        ShaderInstance decal = HeroScreenShaders.decal();
        RenderSystem.setShaderTexture(0, tex);
        if (decal != null) {
            RenderSystem.setShader(() -> decal);
            decal.safeGetUniform("DecalParams").set(timeSec, reveal, chroma, glow);
        } else {
            RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        }
        float halfH = ribbonHeight * 0.5f;
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        for (int i = 0; i < segments; i++) {
            float t0 = (float) i / segments;
            float t1 = (float) (i + 1) / segments;
            float a0 = Mth.lerp(t0, startAngle, endAngle);
            float a1 = Mth.lerp(t1, startAngle, endAngle);
            float x0 = (float) Math.sin(a0) * radius;
            float z0 = (float) Math.cos(a0) * radius - radius;
            float x1 = (float) Math.sin(a1) * radius;
            float z1 = (float) Math.cos(a1) * radius - radius;

            float su0 = Mth.lerp(t0, u0, u1);
            float su1 = Mth.lerp(t1, u0, u1);
            // Soft alpha taper at ribbon ends for depth immersion.
            int aStart = Math.round(a * (0.25f + 0.75f * (float) Math.sin(t0 * Math.PI)));
            int aEnd = Math.round(a * (0.25f + 0.75f * (float) Math.sin(t1 * Math.PI)));

            buf.vertex(mat, x0, halfH, z0).color(r, g, b, aStart).uv(su0, v0).endVertex();
            buf.vertex(mat, x1, halfH, z1).color(r, g, b, aEnd).uv(su1, v0).endVertex();
            buf.vertex(mat, x1, -halfH, z1).color(r, g, b, aEnd).uv(su1, v1).endVertex();
            buf.vertex(mat, x0, -halfH, z0).color(r, g, b, aStart).uv(su0, v1).endVertex();
        }
        BufferUploader.drawWithShader(buf.end());
    }

    private static void drawTexturedQuad2D(Matrix4f mat, ResourceLocation tex,
                                           float x0, float y0, float x1, float y1,
                                           float u0, float v0, float u1, float v1,
                                           int r, int g, int b, int a) {
        if (a <= 1) return;
        RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
        RenderSystem.setShaderTexture(0, tex);
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
        buf.vertex(mat, x0, y1, 0).color(r, g, b, a).uv(u0, v1).endVertex();
        buf.vertex(mat, x1, y1, 0).color(r, g, b, a).uv(u1, v1).endVertex();
        buf.vertex(mat, x1, y0, 0).color(r, g, b, a).uv(u1, v0).endVertex();
        buf.vertex(mat, x0, y0, 0).color(r, g, b, a).uv(u0, v0).endVertex();
        BufferUploader.drawWithShader(buf.end());
    }

    private static float easeOutCubic(float t) {
        float u = 1.0f - Mth.clamp(t, 0f, 1f);
        return 1.0f - u * u * u;
    }
}
