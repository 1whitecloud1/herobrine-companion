package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;

/**
 * Generates jagged pale cyan-white lightning arcs crackling from Herobrine's shoulders and fingertips.
 */
final class DesktopLightningArcs {
    private DesktopLightningArcs() { }

    static void emit(BufferBuilder buffer, DesktopPose pose, float intensity, int vfxSeed) {
        if (intensity <= 0.01F) return;
        float t = (float) pose.seconds();
        float facingRad = (float) Math.toRadians(pose.facing());
        float cosF = (float) Math.cos(facingRad);
        float sinF = (float) Math.sin(facingRad);

        // Shoulder & fingertip anchors in normalized [0..1] canvas coordinates
        float rightShoulderX = 0.50F - 0.105F * cosF;
        float leftShoulderX = 0.50F + 0.105F * cosF;
        float shoulderY = 0.385F + 0.015F * (float) Math.sin(t * 2.0);

        boolean guarded = pose.action().action() == DesktopAction.PAT_GUARDED && pose.action().active();
        float rightHandX, rightHandY, leftHandX, leftHandY;
        if (pose.dragging()) {
            rightHandX = 0.27F;
            rightHandY = 0.25F;
            leftHandX = 0.73F;
            leftHandY = 0.25F;
        } else if (guarded) {
            rightHandX = 0.36F - 0.04F * sinF;
            rightHandY = 0.43F;
            leftHandX = 0.62F;
            leftHandY = 0.55F;
        } else {
            rightHandX = 0.50F - 0.135F * cosF;
            rightHandY = 0.55F;
            leftHandX = 0.50F + 0.135F * cosF;
            leftHandY = 0.55F;
        }

        // Reseed rapidly at ~18 Hz for crisp electric snapping motion
        int tickSeed = vfxSeed * 31 + (int) Math.floor(t * 18.0);

        // Arc 1: right shoulder to right fingertip + offshoot
        emitBolt(buffer, rightShoulderX, shoulderY, rightHandX, rightHandY,
                0.028F, 3, tickSeed + 11, 1.0F, intensity);
        // Arc 2: left shoulder to left fingertip
        emitBolt(buffer, leftShoulderX, shoulderY, leftHandX, leftHandY,
                0.026F, 3, tickSeed + 23, 0.92F, intensity * 0.9F);
        // Arc 3: shoulder-to-shoulder crackle or chest filament when surge is strong
        if (intensity > 0.45F) {
            emitBolt(buffer, rightShoulderX, shoulderY - 0.02F, leftShoulderX, shoulderY - 0.02F,
                    0.032F, 3, tickSeed + 41, 0.85F, (intensity - 0.35F) * 1.1F);
        }
        // Arc 4 & 5: crisp fingertip discharges radiating slightly into ambient space
        float outAngleR = hashSigned(tickSeed + 53) * 1.1F + 2.5F;
        float rTipX = rightHandX + (float) Math.cos(outAngleR) * (0.045F + 0.035F * intensity);
        float rTipY = rightHandY + (float) Math.sin(outAngleR) * (0.045F + 0.035F * intensity);
        emitBolt(buffer, rightHandX, rightHandY, clampCanvas(rTipX), clampCanvas(rTipY),
                0.018F, 2, tickSeed + 61, 0.65F, intensity);

        if (intensity > 0.55F || pose.dragging()) {
            float outAngleL = hashSigned(tickSeed + 79) * 1.1F + 0.5F;
            float lTipX = leftHandX + (float) Math.cos(outAngleL) * (0.040F + 0.030F * intensity);
            float lTipY = leftHandY + (float) Math.sin(outAngleL) * (0.040F + 0.030F * intensity);
            emitBolt(buffer, leftHandX, leftHandY, clampCanvas(lTipX), clampCanvas(lTipY),
                    0.016F, 2, tickSeed + 89, 0.60F, intensity * 0.85F);
        }
    }

    private static void emitBolt(BufferBuilder buffer, float x1, float y1, float x2, float y2,
                                 float jitter, int depth, int seed, float weight, float intensity) {
        if (depth <= 0) {
            float halfW = (0.0042F + 0.0040F * weight) * (0.7F + 0.45F * intensity);
            int r = Math.round(DesktopVfxQuad.clamp01(weight) * 255F);
            int g = Math.round(hash01(seed * 7 + 3) * 255F);
            int b = Math.round(hash01(seed * 13 + 5) * 255F);
            DesktopVfxQuad.segment(buffer, clampCanvas(x1), clampCanvas(y1), clampCanvas(x2), clampCanvas(y2),
                    halfW, r, g, b, Math.min(1F, intensity * (0.75F + 0.25F * weight)));
            return;
        }
        float dx = x2 - x1, dy = y2 - y1;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1e-4F) return;
        float nx = -dy / len, ny = dx / len;
        float disp = hashSigned(seed) * jitter;
        float mx = (x1 + x2) * 0.5F + nx * disp;
        float my = (y1 + y2) * 0.5F + ny * disp;

        emitBolt(buffer, x1, y1, mx, my, jitter * 0.55F, depth - 1, seed * 3 + 1, weight, intensity);
        emitBolt(buffer, mx, my, x2, y2, jitter * 0.55F, depth - 1, seed * 3 + 2, weight, intensity);

        // Occasional fine secondary fork
        if (depth == 2 && hash01(seed + 19) > 0.56F) {
            float forkDx = dx * 0.45F + nx * hashSigned(seed + 29) * jitter * 1.6F;
            float forkDy = dy * 0.45F + ny * hashSigned(seed + 31) * jitter * 1.6F;
            emitBolt(buffer, mx, my, clampCanvas(mx + forkDx), clampCanvas(my + forkDy),
                    jitter * 0.35F, 1, seed * 5 + 7, weight * 0.55F, intensity * 0.78F);
        }
    }

    private static float hash01(int seed) {
        int x = seed ^ (seed << 13);
        x ^= (x >>> 17);
        x ^= (x << 5);
        return (x & 0xFFFF) / 65535.0F;
    }

    private static float hashSigned(int seed) {
        return hash01(seed) * 2.0F - 1.0F;
    }

    private static float clampCanvas(float v) {
        return Math.max(0.03F, Math.min(0.97F, v));
    }
}
