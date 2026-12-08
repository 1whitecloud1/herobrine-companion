package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.BlendMode;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.whitecloud233.modid.herobrine_companion.mixin.client.BlendModeAccessor;
import com.whitecloud233.modid.herobrine_companion.mixin.client.DesktopLightingAccessor;
import net.minecraft.client.renderer.ShaderInstance;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;

final class DesktopRenderState implements AutoCloseable {
    private final int drawFramebuffer = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
    private final int readFramebuffer = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
    private final int readBuffer = GL11.glGetInteger(GL11.GL_READ_BUFFER);
    private final int packAlignment = GL11.glGetInteger(GL11.GL_PACK_ALIGNMENT);
    private final int packRowLength = GL11.glGetInteger(GL11.GL_PACK_ROW_LENGTH);
    private final int packSkipPixels = GL11.glGetInteger(GL11.GL_PACK_SKIP_PIXELS);
    private final int packSkipRows = GL11.glGetInteger(GL11.GL_PACK_SKIP_ROWS);
    private final int pixelPackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
    private final int vertexArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
    private final int arrayBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
    private final int[] viewport = new int[4];
    private final int[] scissorBox = new int[4];
    private final float[] clearColor = new float[4];
    private final float[] shaderColor = RenderSystem.getShaderColor().clone();
    private final float fogStart = RenderSystem.getShaderFogStart();
    private final float fogEnd = RenderSystem.getShaderFogEnd();
    private final Matrix4f textureMatrix = new Matrix4f(RenderSystem.getTextureMatrix());
    private final org.joml.Vector3f[] lights = DesktopLightingAccessor.desktop$getLightDirections().clone();
    private final double clearDepth = GL11.glGetDouble(GL11.GL_DEPTH_CLEAR_VALUE);
    private final boolean[] colorMask = new boolean[4];
    private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
    private final boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
    private final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
    private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
    private final boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
    private final boolean stencil = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
    private final boolean srgb = GL11.glIsEnabled(GL30.GL_FRAMEBUFFER_SRGB);
    private final int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
    private final int sourceRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
    private final int destRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
    private final int sourceAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
    private final int destAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
    private final int rgbEquation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
    private final int alphaEquation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
    private final int activeTexture = GlStateManager._getActiveTexture();
    private final int[] shaderTextures = new int[12];
    private final int[] boundTextures = new int[12];
    private final ShaderInstance shader = RenderSystem.getShader();
    private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
    private final BlendMode cachedBlend = BlendModeAccessor.poem$getLastApplied();
    private final Matrix4f projection = new Matrix4f(RenderSystem.getProjectionMatrix());
    private final VertexSorting sorting = RenderSystem.getVertexSorting();

    DesktopRenderState() {
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);
        GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, scissorBox);
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clearColor);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer channels = stack.malloc(4);
            GL11.glGetBooleanv(GL11.GL_COLOR_WRITEMASK, channels);
            for (int i = 0; i < 4; i++) colorMask[i] = channels.get(i) != 0;
        }
        for (int i = 0; i < boundTextures.length; i++) {
            shaderTextures[i] = RenderSystem.getShaderTexture(i);
            RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
            boundTextures[i] = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        }
        RenderSystem.activeTexture(activeTexture);
        RenderSystem.getModelViewStack().pushPose();
    }

    @Override
    public void close() {
        BlendModeAccessor.poem$setLastApplied(cachedBlend);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFramebuffer);
        GL11.glReadBuffer(readBuffer);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pixelPackBuffer);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, packAlignment);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, packRowLength);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, packSkipPixels);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, packSkipRows);
        RenderSystem.viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
        RenderSystem.clearColor(clearColor[0], clearColor[1], clearColor[2], clearColor[3]);
        RenderSystem.clearDepth(clearDepth);
        RenderSystem.colorMask(colorMask[0], colorMask[1], colorMask[2], colorMask[3]);
        RenderSystem.depthMask(depthMask);
        RenderSystem.depthFunc(depthFunc);
        if (depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
        GL20.glBlendEquationSeparate(rgbEquation, alphaEquation);
        RenderSystem.blendFuncSeparate(sourceRgb, destRgb, sourceAlpha, destAlpha);
        if (blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
        if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
        if (scissor) RenderSystem.enableScissor(scissorBox[0], scissorBox[1], scissorBox[2], scissorBox[3]);
        else RenderSystem.disableScissor();
        if (stencil) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
        if (srgb) GL11.glEnable(GL30.GL_FRAMEBUFFER_SRGB); else GL11.glDisable(GL30.GL_FRAMEBUFFER_SRGB);
        for (int i = 0; i < boundTextures.length; i++) {
            RenderSystem.setShaderTexture(i, shaderTextures[i]);
            RenderSystem.activeTexture(GL13.GL_TEXTURE0 + i);
            RenderSystem.bindTexture(boundTextures[i]);
        }
        RenderSystem.activeTexture(activeTexture);
        RenderSystem.getModelViewStack().popPose();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(projection, sorting);
        RenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], shaderColor[3]);
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        RenderSystem.setTextureMatrix(textureMatrix);
        RenderSystem.setShaderLights(lights[0], lights[1]);
        RenderSystem.setShader(() -> shader);
        GlStateManager._glUseProgram(program);
        BufferUploader.invalidate();
        GlStateManager._glBindVertexArray(vertexArray);
        GlStateManager._glBindBuffer(GL15.GL_ARRAY_BUFFER, arrayBuffer);
    }
}
