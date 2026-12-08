package com.whitecloud233.modid.herobrine_companion.client.gui.heroscreen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * True-3D perspective UI geometry, projection hit-testing, and crisp text batch helpers
 * for Neo-Constructivist tilted panels and extruded blades in {@link HeroConstructWidgets}.
 */
public final class HeroUi3DHelper {
    public static final float FOV_DEGREES = 54.0f;
    public static final float STAGE_DEPTH = 2.0f;
    public static final float TAN_HALF_FOV = (float) Math.tan(Math.toRadians(FOV_DEGREES * 0.5));

    private HeroUi3DHelper() {
    }

    public static Matrix4f buildPerspectiveMatrix(int width, int height) {
        float aspect = Math.max(0.5f, (float) width / Math.max(1, height));
        return new Matrix4f().perspective((float) Math.toRadians(FOV_DEGREES), aspect, 0.05f, 100.0f);
    }

    public static float pxUnit(int height) {
        return (2.0f * STAGE_DEPTH * TAN_HALF_FOV) / Math.max(1, height);
    }

    /**
     * Builds a panel transform whose local origin sits at screen GUI coordinate (anchorX, anchorY)
     * at reference depth STAGE_DEPTH, rotated in 3D space, while preserving 1:1 GUI-pixel units
     * (+lx right, +ly down, +lz toward viewer).
     */
    public static Matrix4f buildPanelMatrix(int width, int height,
                                            float anchorX, float anchorY, float anchorZPx,
                                            float yawDeg, float pitchDeg, float rollDeg) {
        float u = pxUnit(height);
        float camX = (anchorX - width * 0.5f) * u;
        float camY = -(anchorY - height * 0.5f) * u;
        return new Matrix4f()
                .translate(camX, camY, -STAGE_DEPTH + anchorZPx * u)
                .rotate(Axis.ZP.rotationDegrees(rollDeg))
                .rotate(Axis.YP.rotationDegrees(yawDeg))
                .rotate(Axis.XP.rotationDegrees(pitchDeg))
                .scale(u, -u, u);
    }

    /**
     * Derives a child 3D transform around a local pivot on an existing panel plane
     * for dynamic scroll folding, kinetic velocity lag, and individual blade hover tilt.
     */
    public static Matrix4f buildLocalTiltedMatrix(Matrix4f panelMat, float pivotX, float pivotY,
                                                  float offsetX, float offsetY, float offsetZ,
                                                  float pitchDeg, float yawDeg) {
        return new Matrix4f(panelMat)
                .translate(pivotX + offsetX, pivotY + offsetY, offsetZ)
                .rotate(Axis.YP.rotationDegrees(yawDeg))
                .rotate(Axis.XP.rotationDegrees(pitchDeg))
                .translate(-pivotX, -pivotY, 0f);
    }

    public static int withAlphaMul(int argb, float mul) {
        int a = Math.round(((argb >>> 24) & 0xFF) * Mth.clamp(mul, 0f, 1f));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static BufferBuilder beginColorQuads() {
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder buf = Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        return buf;
    }

    public static void flushColorQuads(BufferBuilder buf) {
        BufferUploader.drawWithShader(buf.end());
    }

    public static void emitQuad(BufferBuilder buf, Matrix4f mat,
                                float x0, float y0, float x1, float y1, float z, int argb) {
        emitQuad3D(buf, mat,
                x0, y0, z,
                x0, y1, z,
                x1, y1, z,
                x1, y0, z,
                argb);
    }

    public static void emitGradQuad(BufferBuilder buf, Matrix4f mat,
                                    float x0, float y0, float x1, float y1, float z,
                                    int argbLeft, int argbRight) {
        int la = (argbLeft >>> 24) & 0xFF, lr = (argbLeft >>> 16) & 0xFF, lg = (argbLeft >>> 8) & 0xFF, lb = argbLeft & 0xFF;
        int ra = (argbRight >>> 24) & 0xFF, rr = (argbRight >>> 16) & 0xFF, rg = (argbRight >>> 8) & 0xFF, rb = argbRight & 0xFF;
        buf.vertex(mat, x0, y0, z).color(lr, lg, lb, la).endVertex();
        buf.vertex(mat, x0, y1, z).color(lr, lg, lb, la).endVertex();
        buf.vertex(mat, x1, y1, z).color(rr, rg, rb, ra).endVertex();
        buf.vertex(mat, x1, y0, z).color(rr, rg, rb, ra).endVertex();
    }

    public static void emitSkewQuad(BufferBuilder buf, Matrix4f mat,
                                    float x0, float y0, float x1, float y1,
                                    float topSkewX, float z, int argb) {
        emitQuad3D(buf, mat,
                x0 + topSkewX, y0, z,
                x0, y1, z,
                x1, y1, z,
                x1 + topSkewX, y0, z,
                argb);
    }

    /**
     * Emits a horizontal sub-band [subY0, subY1] inside a parallelogram whose full height
     * [fullY0, fullY1] slants by topSkewX, guaranteeing exact collinearity with the slanted walls.
     */
    public static void emitSkewBand(BufferBuilder buf, Matrix4f mat,
                                    float x0, float x1, float fullY0, float fullY1,
                                    float subY0, float subY1, float topSkewX, float z, int argb) {
        float h = Math.max(0.001f, fullY1 - fullY0);
        float tTop = 1.0f - (subY0 - fullY0) / h;
        float tBot = 1.0f - (subY1 - fullY0) / h;
        float sTop = topSkewX * tTop;
        float sBot = topSkewX * tBot;
        emitQuad3D(buf, mat,
                x0 + sTop, subY0, z,
                x0 + sBot, subY1, z,
                x1 + sBot, subY1, z,
                x1 + sTop, subY0, z,
                argb);
    }

    /**
     * Emits a 3D bottom & left-slanted thickness rim behind a skewed parallelogram.
     */
    public static void emitSkewExtrudeRim(BufferBuilder buf, Matrix4f mat,
                                          float x0, float y0, float x1, float y1,
                                          float topSkewX, float zFront, float zBack,
                                          int sideCol, int lipCol) {
        // Slanted left wall
        emitQuad3D(buf, mat,
                x0 + topSkewX, y0, zBack,
                x0, y1, zBack,
                x0, y1, zFront,
                x0 + topSkewX, y0, zFront,
                sideCol);
        // Bottom lip
        emitQuad3D(buf, mat,
                x0, y1, zFront,
                x0, y1, zBack,
                x1, y1, zBack,
                x1, y1, zFront,
                lipCol);
    }

    public static void emitQuad3D(BufferBuilder buf, Matrix4f mat,
                                  float x0, float y0, float z0,
                                  float x1, float y1, float z1,
                                  float x2, float y2, float z2,
                                  float x3, float y3, float z3,
                                  int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        buf.vertex(mat, x0, y0, z0).color(r, g, b, a).endVertex();
        buf.vertex(mat, x1, y1, z1).color(r, g, b, a).endVertex();
        buf.vertex(mat, x2, y2, z2).color(r, g, b, a).endVertex();
        buf.vertex(mat, x3, y3, z3).color(r, g, b, a).endVertex();
    }

    /**
     * Emits a hexagon with a top-left diagonal chamfer and a bottom-right diagonal chamfer
     * sliced cleanly into 3 horizontal quad bands (zero T-junctions).
     */
    public static void emitDoubleChamfer(BufferBuilder buf, Matrix4f mat,
                                         float x, float y, float w, float h,
                                         float cutTL, float cutBR, float z, int argb) {
        float cTL = Mth.clamp(cutTL, 0f, Math.min(w * 0.45f, h * 0.48f));
        float cBR = Mth.clamp(cutBR, 0f, Math.min(w * 0.45f, h * 0.48f));
        if (cTL + cBR > h - 1f) {
            float scale = (h - 1f) / Math.max(1f, cTL + cBR);
            cTL *= scale;
            cBR *= scale;
        }
        if (cTL > 0.25f) {
            emitQuad3D(buf, mat,
                    x + cTL, y, z,
                    x, y + cTL, z,
                    x + w, y + cTL, z,
                    x + w, y, z,
                    argb);
        }
        emitQuad(buf, mat, x, y + cTL, x + w, y + h - cBR, z, argb);
        if (cBR > 0.25f) {
            emitQuad3D(buf, mat,
                    x, y + h - cBR, z,
                    x, y + h, z,
                    x + w - cBR, y + h, z,
                    x + w, y + h - cBR, z,
                    argb);
        }
    }

    /**
     * Emits an extruded 3D rim behind a double-chamfered slab (left edge, top-left chamfer slope,
     * top lip, bottom lip) so perspective angles reveal real slab thickness.
     */
    public static void emitChamferExtrudeRim(BufferBuilder buf, Matrix4f mat,
                                             float x, float y, float w, float h,
                                             float cutTL, float cutBR, float zFront, float zBack,
                                             int sideCol, int lipCol) {
        float cTL = Mth.clamp(cutTL, 0f, Math.min(w * 0.45f, h * 0.48f));
        float cBR = Mth.clamp(cutBR, 0f, Math.min(w * 0.45f, h * 0.48f));
        if (cTL + cBR > h - 1f) {
            float scale = (h - 1f) / Math.max(1f, cTL + cBR);
            cTL *= scale;
            cBR *= scale;
        }
        // Left vertical side face
        emitQuad3D(buf, mat,
                x, y + cTL, zBack,
                x, y + h, zBack,
                x, y + h, zFront,
                x, y + cTL, zFront,
                sideCol);
        // Diagonal chamfer face
        if (cTL > 0.25f) {
            emitQuad3D(buf, mat,
                    x + cTL, y, zBack,
                    x, y + cTL, zBack,
                    x, y + cTL, zFront,
                    x + cTL, y, zFront,
                    sideCol);
        }
        // Top rim
        emitQuad3D(buf, mat,
                x + cTL, y, zBack,
                x + cTL, y, zFront,
                x + w, y, zFront,
                x + w, y, zBack,
                lipCol);
        // Bottom rim
        emitQuad3D(buf, mat,
                x, y + h, zFront,
                x, y + h, zBack,
                x + w - cBR, y + h, zBack,
                x + w - cBR, y + h, zFront,
                lipCol);
    }

    /**
     * Emits a continuous beveled structural spine along the top-left chamfer and left vertical edge.
     */
    public static void emitChamferLeftSpine(BufferBuilder buf, Matrix4f mat,
                                            float x, float y, float h, float cutTL, float thick,
                                            float z, int argb) {
        float c = Mth.clamp(cutTL, 0f, h - 1f);
        if (c > 0.25f) {
            emitQuad3D(buf, mat,
                    x + c, y, z,
                    x, y + c, z,
                    x + thick, y + c, z,
                    x + c + thick, y, z,
                    argb);
        }
        emitQuad(buf, mat, x, y + c, x + thick, y + h, z, argb);
    }

    /**
     * Emits a sharp top-right chamfered command blade (no boxy bottom-right border).
     */
    public static void emitTopRightChamferBlade(BufferBuilder buf, Matrix4f mat,
                                                float x, float y, float w, float h,
                                                float cutTR, float z, int argb) {
        float c = Mth.clamp(cutTR, 0f, Math.min(w * 0.35f, h * 0.65f));
        if (c > 0.25f) {
            emitQuad3D(buf, mat,
                    x, y, z,
                    x, y + c, z,
                    x + w, y + c, z,
                    x + w - c, y, z,
                    argb);
        }
        emitQuad(buf, mat, x, y + c, x + w, y + h, z, argb);
    }

    public static void drawText3D(Font font, MultiBufferSource buffer, Matrix4f mat,
                                  String text, float x, float y, int color) {
        font.drawInBatch(text, x, y, color, false, mat, buffer,
                Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
    }

    public static void drawText3D(Font font, MultiBufferSource buffer, Matrix4f mat,
                                  Component text, float x, float y, int color) {
        font.drawInBatch(text, x, y, color, false, mat, buffer,
                Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
    }

    public static void drawCenteredText3D(Font font, MultiBufferSource buffer, Matrix4f mat,
                                          Component text, float centerX, float y, int color) {
        float w = font.width(text);
        font.drawInBatch(text, centerX - w * 0.5f, y, color, false, mat, buffer,
                Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
    }

    public static void drawCenteredText3D(Font font, MultiBufferSource buffer, Matrix4f mat,
                                          String text, float centerX, float y, int color) {
        float w = font.width(text);
        font.drawInBatch(text, centerX - w * 0.5f, y, color, false, mat, buffer,
                Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
    }

    public static float[] projectQuad(Matrix4f persp, Matrix4f panelMat, int width, int height,
                                      float x0, float y0, float x1, float y1, float z) {
        return projectSkewQuad(persp, panelMat, width, height, x0, y0, x1, y1, 0f, z);
    }

    public static float[] projectSkewQuad(Matrix4f persp, Matrix4f panelMat, int width, int height,
                                          float x0, float y0, float x1, float y1,
                                          float topSkewX, float z) {
        float[] out = new float[8];
        projectPoint(persp, panelMat, width, height, x0 + topSkewX, y0, z, out, 0);
        projectPoint(persp, panelMat, width, height, x0, y1, z, out, 2);
        projectPoint(persp, panelMat, width, height, x1, y1, z, out, 4);
        projectPoint(persp, panelMat, width, height, x1 + topSkewX, y0, z, out, 6);
        return out;
    }

    private static void projectPoint(Matrix4f persp, Matrix4f panelMat, int width, int height,
                                     float lx, float ly, float lz, float[] out, int offset) {
        Vector4f v = new Vector4f(lx, ly, lz, 1.0f);
        panelMat.transform(v);
        persp.transform(v);
        if (v.w <= 0.001f) {
            out[offset] = -99999f;
            out[offset + 1] = -99999f;
            return;
        }
        float ndcX = v.x / v.w;
        float ndcY = v.y / v.w;
        out[offset] = (0.5f + 0.5f * ndcX) * width;
        out[offset + 1] = (0.5f - 0.5f * ndcY) * height;
    }

    public static boolean pointInQuad(double mx, double my, float[] q) {
        if (q == null || q.length < 8) return false;
        boolean hasPos = false;
        boolean hasNeg = false;
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            float ax = q[i * 2];
            float ay = q[i * 2 + 1];
            if (ax < -50000f) return false;
            float bx = q[j * 2];
            float by = q[j * 2 + 1];
            double cross = (bx - ax) * (my - ay) - (by - ay) * (mx - ax);
            if (cross > 1e-3) hasPos = true;
            else if (cross < -1e-3) hasNeg = true;
            if (hasPos && hasNeg) return false;
        }
        return true;
    }
}
