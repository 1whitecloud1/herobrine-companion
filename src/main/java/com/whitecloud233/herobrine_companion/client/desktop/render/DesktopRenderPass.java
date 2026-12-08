package com.whitecloud233.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopVisualFx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;

public final class DesktopRenderPass implements AutoCloseable {
    private static final ByteBufferBuilder QUAD_BUFFER = new ByteBufferBuilder(1_024);

    private TextureTarget target;
    private TextureTarget bodyTarget;
    private TextureTarget eyesTarget;
    private TextureTarget eyeTrailRead;
    private TextureTarget eyeTrailWrite;
    private ByteBuffer readback;
    private DesktopHeroRenderer model;
    private long shaderGeneration = -1;
    private double lastTrailSeconds = Double.NaN;
    private float trailEnergy;

    public boolean render(DesktopPose pose, ResourceLocation skin, ResourceLocation eyes, LatestFrameMailbox frames) {
        if (DesktopShaders.avatar() == null) return false;
        return render(frames, pose, prepareEyes -> model.draw(pose, DesktopShaders.avatar(), skin, eyes, prepareEyes));
    }

    public boolean render(DesktopPose pose, DesktopAvatar avatar, LatestFrameMailbox frames) {
        return render(frames, pose, prepareEyes -> model.draw(pose, avatar, prepareEyes));
    }

    @FunctionalInterface
    private interface SceneDrawer {
        void draw(Runnable prepareEyesTarget);
    }

    private boolean render(LatestFrameMailbox frames, DesktopPose pose, SceneDrawer drawer) {
        RenderSystem.assertOnRenderThread();
        LatestFrameMailbox.Frame frame = frames.beginWrite();
        if (frame == null) return false;
        boolean published = false;
        try (DesktopRenderState ignored = new DesktopRenderState()) {
            int size = frame.size();
            ensureResources(size);

            ShaderInstance composite = DesktopShaders.composite();
            boolean splitPass = composite != null && DesktopShaders.avatar() != null;

            if (!splitPass) {
                clearTarget(target, true);
                setupOrthoScene();
                DesktopAnomalyRenderer.drawBehind(pose);
                DesktopSpatialEffectsRenderer.draw(pose, false);
                drawer.draw(null);
                DesktopSpatialEffectsRenderer.draw(pose, true);
                DesktopAnomalyRenderer.drawForeground(pose);
            } else {
                // Pass 1 & 2: Render body into bodyTarget and depth-occluded eyes into eyesTarget
                clearTarget(bodyTarget, true);
                setupOrthoScene();
                drawer.draw(() -> prepareEyesPass(size));

                // Pass 3: Update ~0.15s luminance eye trail ping-pong buffer when active or decaying
                updateEyeTrail(pose, size);

                // Pass 4: Behind VFX -> Composite shader (Glitch, Rift Clip, Gaze Blink, Eye Trail) -> Front VFX
                clearTarget(target, true);
                setupOrthoScene();
                DesktopAnomalyRenderer.drawBehind(pose);
                DesktopSpatialEffectsRenderer.draw(pose, false);
                compositeScene(composite, pose);
                DesktopSpatialEffectsRenderer.draw(pose, true);
                DesktopAnomalyRenderer.drawForeground(pose);
            }

            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, target.frameBufferId);
            GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, 0);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
            readback.clear();
            GL11.glReadPixels(0, 0, size, size, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, readback);
            DesktopPixels.fromRgba(readback, size, size, frame.pixels(), true);
            DesktopWindowMask.apply(pose, frame.pixels(), size);
            frames.publish(frame);
            published = true;
            return true;
        } finally {
            if (!published) frames.discardWrite(frame);
        }
    }

    private void prepareEyesPass(int size) {
        clearTarget(eyesTarget, true);
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, bodyTarget.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, eyesTarget.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, size, size, 0, 0, size, size, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
        eyesTarget.bindWrite(true);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.disableCull();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private void updateEyeTrail(DesktopPose pose, int size) {
        ShaderInstance eyeTrailShader = DesktopShaders.eyeTrail();
        if (eyeTrailShader == null) return;

        DesktopVisualFx fx = pose.fx();
        double dt = Double.isNaN(lastTrailSeconds) ? 0.016 : Math.max(0.0, Math.min(0.1, pose.seconds() - lastTrailSeconds));
        lastTrailSeconds = pose.seconds();

        float inject = fx.eyeTrail();
        boolean needsTrail = inject > 0.01F || trailEnergy > 0.01F;
        if (!needsTrail) return;

        float decay = (float) Math.max(0.0, Math.min(0.92, Math.pow(0.012, dt / 0.16)));
        trailEnergy = Math.max(inject, trailEnergy * decay);

        clearTarget(eyeTrailWrite, false);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        setupOrthoScene();

        RenderSystem.setShaderTexture(0, eyeTrailRead.getColorTextureId());
        RenderSystem.setShaderTexture(1, eyesTarget.getColorTextureId());
        eyeTrailShader.safeGetUniform("TrailParams").set(decay, inject, 1.0F / Math.max(1, size), (float) pose.seconds());
        eyeTrailShader.safeGetUniform("TrailStride").set(fx.riftClip(), fx.riftSide(), 0.0F, (float) fx.riftPhase());
        drawFullscreenQuad(eyeTrailShader);

        // Swap ping-pong buffers
        TextureTarget temp = eyeTrailRead;
        eyeTrailRead = eyeTrailWrite;
        eyeTrailWrite = temp;

        if (trailEnergy <= 0.015F && inject <= 0.01F) {
            trailEnergy = 0F;
            clearTarget(eyeTrailRead, false);
        }
    }

    private void compositeScene(ShaderInstance composite, DesktopPose pose) {
        DesktopVisualFx fx = pose.fx();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(1, 771, 1, 771);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        setupOrthoScene();

        // VertexBuffer fills shader samplers from RenderSystem immediately before drawing.
        RenderSystem.setShaderTexture(0, bodyTarget.getColorTextureId());
        RenderSystem.setShaderTexture(1, eyesTarget.getColorTextureId());
        RenderSystem.setShaderTexture(2, eyeTrailRead.getColorTextureId());
        composite.safeGetUniform("GlitchParams").set(
                fx.glitchIntensity(), fx.scanlineSeed(), fx.silhouetteFlash(), (float) pose.seconds());
        composite.safeGetUniform("RiftParams").set(
                fx.riftClip(), fx.riftSide(), fx.riftOpen(), (float) fx.riftPhase());
        composite.safeGetUniform("BodyFxParams").set(
                fx.bodyDissolve(), fx.eyeBoost(), Math.max(fx.eyeTrail(), trailEnergy), fx.eyeDim());
        drawFullscreenQuad(composite);

        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private static void drawFullscreenQuad(ShaderInstance shader) {
        RenderSystem.setShader(() -> shader);
        BufferBuilder vertices = new BufferBuilder(QUAD_BUFFER, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        try {
            vertices.addVertex(-1.25F, -1.25F, 0).setUv(0, 0);
            vertices.addVertex(1.25F, -1.25F, 0).setUv(1, 0);
            vertices.addVertex(1.25F, 1.25F, 0).setUv(1, 1);
            vertices.addVertex(-1.25F, 1.25F, 0).setUv(0, 1);
            MeshData rendered = vertices.build();
            if (rendered != null) BufferUploader.drawWithShader(rendered);
        } finally {
            QUAD_BUFFER.clear();
        }
    }

    private static void clearTarget(TextureTarget buf, boolean withDepth) {
        buf.bindWrite(true);
        RenderSystem.disableScissor();
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.clearColor(0, 0, 0, 0);
        if (withDepth) {
            RenderSystem.depthMask(true);
            RenderSystem.clearDepth(1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL11.GL_LEQUAL);
        } else {
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
        }
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static void setupOrthoScene() {
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
        RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(-1.25F, 1.25F, -1.25F, 1.25F, -10, 10),
                VertexSorting.ORTHOGRAPHIC_Z);
        RenderSystem.getModelViewStack().identity();
        RenderSystem.applyModelViewMatrix();
    }

    private void ensureResources(int size) {
        if (target == null || target.width != size) {
            destroyTargets();
            if (readback != null) MemoryUtil.memFree(readback);
            readback = null;
            target = new TextureTarget(size, size, true, Minecraft.ON_OSX);
            bodyTarget = new TextureTarget(size, size, true, Minecraft.ON_OSX);
            eyesTarget = new TextureTarget(size, size, true, Minecraft.ON_OSX);
            eyeTrailRead = new TextureTarget(size, size, false, Minecraft.ON_OSX);
            eyeTrailWrite = new TextureTarget(size, size, false, Minecraft.ON_OSX);
            clearTarget(eyeTrailRead, false);
            clearTarget(eyeTrailWrite, false);
            readback = MemoryUtil.memAlloc(size * size * 4);
            trailEnergy = 0F;
        }
        if (model == null || shaderGeneration != DesktopShaders.generation()) {
            model = new DesktopHeroRenderer();
            shaderGeneration = DesktopShaders.generation();
        }
    }

    private void destroyTargets() {
        if (target != null) { target.destroyBuffers(); target = null; }
        if (bodyTarget != null) { bodyTarget.destroyBuffers(); bodyTarget = null; }
        if (eyesTarget != null) { eyesTarget.destroyBuffers(); eyesTarget = null; }
        if (eyeTrailRead != null) { eyeTrailRead.destroyBuffers(); eyeTrailRead = null; }
        if (eyeTrailWrite != null) { eyeTrailWrite.destroyBuffers(); eyeTrailWrite = null; }
    }

    @Override
    public void close() {
        RenderSystem.assertOnRenderThread();
        if (target != null || bodyTarget != null || eyesTarget != null || eyeTrailRead != null || eyeTrailWrite != null) {
            try (DesktopRenderState ignored = new DesktopRenderState()) { destroyTargets(); }
        }
        if (readback != null) MemoryUtil.memFree(readback);
        readback = null;
        model = null;
    }
}
