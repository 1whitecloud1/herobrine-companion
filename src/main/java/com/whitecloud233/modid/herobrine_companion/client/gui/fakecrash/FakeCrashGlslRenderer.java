package com.whitecloud233.modid.herobrine_companion.client.gui.fakecrash;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * Renders FakeCrashScreen into an offscreen target and composites it through
 * a 2-pass GLSL dimensional void backdrop + 3D Voronoi glass shatter pipeline.
 */
public final class FakeCrashGlslRenderer implements AutoCloseable {
    private TextureTarget surfaceTarget;
    private int lastFilterMode = -1;

    public boolean render(GuiGraphics graphics, int guiWidth, int guiHeight,
                          float timeTicks, float finalFadeOut,
                          FakeCrashShatterMesh mesh, Runnable drawSurfaceContent) {
        if (!FakeCrashShaders.isAvailable() || guiWidth <= 0 || guiHeight <= 0 || mesh == null) {
            return false;
        }
        ShaderInstance backdropShader = FakeCrashShaders.backdrop();
        ShaderInstance shardShader = FakeCrashShaders.shard();
        if (backdropShader == null || shardShader == null) {
            return false;
        }

        graphics.flush();

        int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int[] prevViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);

        int targetW = prevViewport[2] > 0 ? prevViewport[2] : Minecraft.getInstance().getMainRenderTarget().width;
        int targetH = prevViewport[3] > 0 ? prevViewport[3] : Minecraft.getInstance().getMainRenderTarget().height;
        if (targetW <= 0 || targetH <= 0) {
            return false;
        }

        Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting savedSorting = RenderSystem.getVertexSorting();
        int savedTex0 = RenderSystem.getShaderTexture(0);
        float[] savedColor = RenderSystem.getShaderColor().clone();
        boolean savedDepth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean savedDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        boolean savedCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean savedBlend = GL11.glIsEnabled(GL11.GL_BLEND);

        RenderSystem.getModelViewStack().pushPose();
        try {
            ensureTarget(targetW, targetH);

            // 1. Draw FakeCrash terminal text cleanly into offscreen TextureTarget
            surfaceTarget.bindWrite(true);
            RenderSystem.clearColor(0.0F, 0.0F, 0.0F, 1.0F);
            RenderSystem.clearDepth(1.0);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            drawSurfaceContent.run();
            graphics.flush();

            // Restore destination framebuffer and viewport
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            RenderSystem.viewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);

            float shatterSec = Math.max(0.0F, (timeTicks - FakeCrashShatterMesh.SHATTER_TICK) / 20.0F);
            int desiredFilter = shatterSec > 0.0F ? GL11.GL_LINEAR : GL11.GL_NEAREST;
            if (lastFilterMode != desiredFilter) {
                surfaceTarget.setFilterMode(desiredFilter);
                lastFilterMode = desiredFilter;
            }

            float aspect = (float) targetW / (float) targetH;
            float impact1 = Mth.clamp((timeTicks - FakeCrashShatterMesh.IMPACT_1_TICK) / 18.0F, 0.0F, 1.0F);
            float impact2 = Mth.clamp((timeTicks - FakeCrashShatterMesh.IMPACT_2_TICK) / 18.0F, 0.0F, 1.0F);
            float impact3 = Mth.clamp((timeTicks - FakeCrashShatterMesh.IMPACT_3_TICK) / 18.0F, 0.0F, 1.0F);
            float flashStrength = (timeTicks >= FakeCrashShatterMesh.SHATTER_TICK && timeTicks < 512.0F)
                    ? Mth.clamp(1.0F - (timeTicks - FakeCrashShatterMesh.SHATTER_TICK) / 22.0F, 0.0F, 1.0F)
                    : 0.0F;
            float stressIntensity = timeTicks >= FakeCrashShatterMesh.IMPACT_1_TICK
                    ? Mth.clamp((timeTicks - FakeCrashShatterMesh.IMPACT_1_TICK) / 60.0F, 0.0F, 1.0F)
                    : 0.0F;

            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

            // 2. Backdrop pass: abyssal void + shockwave + Herobrine eyes behind the glass
            RenderSystem.setShader(() -> backdropShader);
            backdropShader.safeGetUniform("CrashMetrics").set((float) targetW, (float) targetH, timeTicks, finalFadeOut);
            backdropShader.safeGetUniform("CrashImpacts").set(impact1, impact2, impact3, shatterSec);

            Matrix4f guiMat = graphics.pose().last().pose();
            BufferBuilder buf = Tesselator.getInstance().getBuilder();
            buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            buf.vertex(guiMat, 0.0F, guiHeight, 0.0F).uv(0.0F, 1.0F).endVertex();
            buf.vertex(guiMat, guiWidth, guiHeight, 0.0F).uv(1.0F, 1.0F).endVertex();
            buf.vertex(guiMat, guiWidth, 0.0F, 0.0F).uv(1.0F, 0.0F).endVertex();
            buf.vertex(guiMat, 0.0F, 0.0F, 0.0F).uv(0.0F, 0.0F).endVertex();
            BufferUploader.drawWithShader(buf.end());

            // 3. Shard pass: 3D Voronoi glass fracture & shatter explosion
            float shakeAmp = computeShakeAmplitude(timeTicks);
            float shakeX = shakeAmp > 0.0F ? (float) Math.sin(timeTicks * 4.7F) * shakeAmp : 0.0F;
            float shakeY = shakeAmp > 0.0F ? (float) Math.cos(timeTicks * 6.3F) * shakeAmp : 0.0F;

            PoseStack mvStack = RenderSystem.getModelViewStack();
            mvStack.setIdentity();
            if (shakeAmp > 0.0F) {
                mvStack.translate(shakeX, shakeY, 0.0F);
            }
            RenderSystem.applyModelViewMatrix();

            Matrix4f persp = new Matrix4f().perspective(FakeCrashShatterMesh.FOV_Y_RADIANS, aspect, 0.05F, 50.0F);
            RenderSystem.setProjectionMatrix(persp, VertexSorting.DISTANCE_TO_ORIGIN);

            RenderSystem.setShader(() -> shardShader);
            RenderSystem.setShaderTexture(0, surfaceTarget.getColorTextureId());
            shardShader.safeGetUniform("CrashMetrics").set((float) targetW, (float) targetH, timeTicks, finalFadeOut);
            shardShader.safeGetUniform("CrashShatter").set(shatterSec, flashStrength, stressIntensity, aspect);

            buf.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR_TEX);
            mesh.emitTriangles(timeTicks, aspect, (x, y, z, r, g, b, a, u, v) ->
                    buf.vertex(x, y, z).color(r, g, b, a).uv(u, v).endVertex());
            var rendered = buf.end();
            if (!rendered.isEmpty()) {
                BufferUploader.drawWithShader(rendered);
            } else {
                rendered.release();
            }

            return true;
        } finally {
            GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            RenderSystem.viewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
            RenderSystem.setProjectionMatrix(savedProj, savedSorting);
            RenderSystem.getModelViewStack().popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderTexture(0, savedTex0);
            RenderSystem.setShaderColor(savedColor[0], savedColor[1], savedColor[2], savedColor[3]);
            RenderSystem.depthMask(savedDepthMask);
            if (savedDepth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
            if (savedCull) RenderSystem.enableCull(); else RenderSystem.disableCull();
            if (savedBlend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        }
    }

    private void ensureTarget(int width, int height) {
        if (surfaceTarget != null && surfaceTarget.width == width && surfaceTarget.height == height) {
            return;
        }
        if (surfaceTarget != null) {
            surfaceTarget.destroyBuffers();
        }
        surfaceTarget = new TextureTarget(width, height, true, Minecraft.ON_OSX);
        lastFilterMode = -1;
    }

    private static float computeShakeAmplitude(float timeTicks) {
        float shake = 0.0F;
        shake = Math.max(shake, impactPulse(timeTicks, FakeCrashShatterMesh.IMPACT_1_TICK, 8.0F, 0.014F));
        shake = Math.max(shake, impactPulse(timeTicks, FakeCrashShatterMesh.IMPACT_2_TICK, 7.0F, 0.011F));
        shake = Math.max(shake, impactPulse(timeTicks, FakeCrashShatterMesh.IMPACT_3_TICK, 7.0F, 0.011F));
        shake = Math.max(shake, impactPulse(timeTicks, FakeCrashShatterMesh.SHATTER_TICK, 14.0F, 0.024F));
        return shake;
    }

    private static float impactPulse(float timeTicks, float startTick, float durationTicks, float amplitude) {
        if (timeTicks < startTick || timeTicks > startTick + durationTicks) {
            return 0.0F;
        }
        float norm = (timeTicks - startTick) / durationTicks;
        return amplitude * (1.0F - norm) * (1.0F - norm);
    }

    @Override
    public void close() {
        TextureTarget target = surfaceTarget;
        surfaceTarget = null;
        lastFilterMode = -1;
        if (target == null) {
            return;
        }
        if (RenderSystem.isOnRenderThread()) {
            target.destroyBuffers();
        } else {
            RenderSystem.recordRenderCall(target::destroyBuffers);
        }
    }
}
