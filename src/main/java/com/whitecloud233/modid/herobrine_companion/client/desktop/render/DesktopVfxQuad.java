package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.vertex.BufferBuilder;

/**
 * Shared canvas coordinate mapping and quad emission helpers for procedural desktop VFX.
 */
final class DesktopVfxQuad {
    private DesktopVfxQuad() { }

    static float worldX(float uvX) {
        return (uvX - 0.5F) * 2.5F;
    }

    static float worldY(float uvY) {
        return (0.5F - uvY) * 2.5F;
    }

    static void quad(BufferBuilder buffer, float x, float y, float w, float h,
                     int r, int g, int b, float alpha) {
        int a = Math.round(clamp01(alpha) * 255F);
        if (a <= 0) return;
        float x0 = worldX(x), x1 = worldX(x + w);
        float y0 = worldY(y), y1 = worldY(y + h);
        buffer.vertex(x0, y1, 0).color(r, g, b, a).uv(0, 1).endVertex();
        buffer.vertex(x1, y1, 0).color(r, g, b, a).uv(1, 1).endVertex();
        buffer.vertex(x1, y0, 0).color(r, g, b, a).uv(1, 0).endVertex();
        buffer.vertex(x0, y0, 0).color(r, g, b, a).uv(0, 0).endVertex();
    }

    static void quad(BufferBuilder buffer, float x, float y, float w, float h, int rgb, float alpha) {
        quad(buffer, x, y, w, h, (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, alpha);
    }

    /** Emits an oriented quad along segment (x1, y1) -> (x2, y2) with half-width in normalized UV units. */
    static void segment(BufferBuilder buffer, float x1, float y1, float x2, float y2, float halfWidth,
                        int r, int g, int b, float alpha) {
        int a = Math.round(clamp01(alpha) * 255F);
        if (a <= 0) return;
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1e-5F) return;
        float nx = (-dy / len) * halfWidth;
        float ny = (dx / len) * halfWidth;

        buffer.vertex(worldX(x1 - nx), worldY(y1 - ny), 0).color(r, g, b, a).uv(0, 0).endVertex();
        buffer.vertex(worldX(x2 - nx), worldY(y2 - ny), 0).color(r, g, b, a).uv(1, 0).endVertex();
        buffer.vertex(worldX(x2 + nx), worldY(y2 + ny), 0).color(r, g, b, a).uv(1, 1).endVertex();
        buffer.vertex(worldX(x1 + nx), worldY(y1 + ny), 0).color(r, g, b, a).uv(0, 1).endVertex();
    }

    /** Emits a depth-ordered 3D-projected arbitrary quad with UV mapping. */
    static void poly4(BufferBuilder buffer,
                      float x0, float y0, float x1, float y1,
                      float x2, float y2, float x3, float y3,
                      float shadeR, float shadeG, float shadeB, float alpha) {
        int r = Math.round(clamp01(shadeR) * 255F);
        int g = Math.round(clamp01(shadeG) * 255F);
        int b = Math.round(clamp01(shadeB) * 255F);
        int a = Math.round(clamp01(alpha) * 255F);
        if (a <= 0) return;
        buffer.vertex(worldX(x0), worldY(y0), 0).color(r, g, b, a).uv(0, 0).endVertex();
        buffer.vertex(worldX(x1), worldY(y1), 0).color(r, g, b, a).uv(1, 0).endVertex();
        buffer.vertex(worldX(x2), worldY(y2), 0).color(r, g, b, a).uv(1, 1).endVertex();
        buffer.vertex(worldX(x3), worldY(y3), 0).color(r, g, b, a).uv(0, 1).endVertex();
    }

    static float clamp01(float v) {
        return Float.isFinite(v) ? Math.max(0F, Math.min(1F, v)) : 0F;
    }
}
