package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPropLayout;

import java.util.Arrays;
import java.util.Comparator;

/**
 * Renders a floating miniature 3D obsidian/End-gateway cube rotating above Herobrine's palm,
 * compressing when fingers curl to crush it and shattering into dispersing voxel particles.
 */
final class DesktopPocketCube {
    private static final float[][] UNIT_VERTS = {
            {-1, -1, -1}, {1, -1, -1}, {1, 1, -1}, {-1, 1, -1},
            {-1, -1, 1},  {1, -1, 1},  {1, 1, 1},  {-1, 1, 1}
    };
    private static final int[][] FACES = {
            {0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7},
            {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}
    };
    private static final float[][] FACE_NORMALS = {
            {0, 0, -1}, {0, 0, 1}, {-1, 0, 0},
            {1, 0, 0},  {0, 1, 0}, {0, -1, 0}
    };

    private DesktopPocketCube() { }

    static float crushAmount(float actionSeconds) {
        return smooth(actionSeconds, DesktopPropLayout.CUBE_CRUSH, 3.35F);
    }

    static boolean burstActive(float actionSeconds) {
        return actionSeconds >= DesktopPropLayout.CUBE_BURST;
    }

    static void emitCube(BufferBuilder buffer, float timeSeconds, float actionSeconds, float fade, int seed, float facing) {
        if (actionSeconds >= 3.36F || fade <= 0.01F) return;

        float appear = smooth(actionSeconds, 0.12F, 0.55F);
        float crush = smooth(actionSeconds, DesktopPropLayout.CUBE_CRUSH, 3.36F);
        float scaleFactor = appear * (1.0F - crush * 0.42F);
        if (scaleFactor <= 0.02F) return;

        float shake = crush > 0.1F ? (float) Math.sin(timeSeconds * 65.0) * 0.004F * crush : 0F;
        float cx = DesktopPropLayout.cubeX(facing) + shake;
        float cy = DesktopPropLayout.cubeY(timeSeconds) - 0.018F * (1F - appear) + 0.022F * crush;
        float halfSize = 0.036F * scaleFactor;

        float yaw = timeSeconds * 1.35F + seed * 0.7F + crush * 1.4F;
        float pitch = 0.52F + (float) Math.sin(timeSeconds * 1.8) * 0.18F;
        float roll = (float) Math.cos(timeSeconds * 1.1) * 0.22F;

        float cyaw = (float) Math.cos(yaw), syaw = (float) Math.sin(yaw);
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float cr = (float) Math.cos(roll), sr = (float) Math.sin(roll);

        float[][] projected = new float[8][3];
        for (int i = 0; i < 8; i++) {
            float x = UNIT_VERTS[i][0], y = UNIT_VERTS[i][1], z = UNIT_VERTS[i][2];
            // Y rotation
            float rx = x * cyaw + z * syaw;
            float rz = -x * syaw + z * cyaw;
            float ry = y;
            // X rotation
            float py = ry * cp - rz * sp;
            float pz = ry * sp + rz * cp;
            float px = rx;
            // Z roll
            float fvx = px * cr - py * sr;
            float fvy = px * sr + py * cr;
            float persp = 1.0F / (1.0F - pz * 0.22F);
            projected[i][0] = cx + fvx * halfSize * persp;
            projected[i][1] = cy + fvy * halfSize * persp;
            projected[i][2] = pz;
        }

        // Depth-sort faces back-to-front
        record FaceDepth(int index, float avgZ, float light) { }
        FaceDepth[] sorted = new FaceDepth[6];
        for (int f = 0; f < 6; f++) {
            int[] idx = FACES[f];
            float avgZ = (projected[idx[0]][2] + projected[idx[1]][2]
                    + projected[idx[2]][2] + projected[idx[3]][2]) * 0.25F;
            // Transform normal roughly for face shading contrast
            float nx = FACE_NORMALS[f][0], ny = FACE_NORMALS[f][1], nz = FACE_NORMALS[f][2];
            float rnx = nx * cyaw + nz * syaw;
            float rnz = -nx * syaw + nz * cyaw;
            float rny = ny * cp - rnz * sp;
            float light = Math.max(0.50F, 0.78F + rnx * -0.22F + rny * -0.28F + rnz * 0.25F);
            sorted[f] = new FaceDepth(f, avgZ, light);
        }
        Arrays.sort(sorted, Comparator.comparingDouble(FaceDepth::avgZ));

        float cubeAlpha = fade * appear * (1F - smooth(actionSeconds, DesktopPropLayout.CUBE_BURST, 3.36F));
        for (FaceDepth face : sorted) {
            int[] idx = FACES[face.index()];
            float b = face.light();
            DesktopVfxQuad.poly4(buffer,
                    projected[idx[0]][0], projected[idx[0]][1],
                    projected[idx[1]][0], projected[idx[1]][1],
                    projected[idx[2]][0], projected[idx[2]][1],
                    projected[idx[3]][0], projected[idx[3]][1],
                    b, b * 0.92F, Math.min(1F, b * 1.10F), cubeAlpha);
        }
    }

    static void emitBurstParticles(BufferBuilder buffer, float actionSeconds, float fade, int seed, float facing) {
        if (actionSeconds < DesktopPropLayout.CUBE_BURST || fade <= 0.01F) return;
        float elapsed = actionSeconds - DesktopPropLayout.CUBE_BURST;
        float norm = Math.max(0F, Math.min(1F, elapsed / 1.15F));
        if (norm >= 1F) return;

        float originX = DesktopPropLayout.cubeX(facing), originY = .394F;
        int count = 24;
        for (int i = 0; i < count; i++) {
            int s = seed * 97 + i * 31;
            float angle = (i / (float) count) * (float) (Math.PI * 2.0) + (hash01(s + 1) - 0.5F) * 0.45F;
            float speed = 0.08F + hash01(s + 2) * 0.16F;
            float radius = speed * (1F - (1F - norm) * (1F - norm));
            float px = originX + (float) Math.cos(angle) * radius;
            float py = originY + (float) Math.sin(angle) * radius * 0.85F + norm * norm * 0.055F;
            if (px < 0.04F || px > 0.96F || py < 0.04F || py > 0.96F) continue;

            float particleSize = (0.011F + hash01(s + 3) * 0.010F) * (1F - norm * 0.65F);
            int tint = (i % 3 == 0) ? 0xE6BBFF : (i % 3 == 1 ? 0x9F47FF : 0x62E2FF);
            float alpha = fade * (1F - norm * norm) * 0.95F;
            DesktopVfxQuad.quad(buffer, px - particleSize * 0.5F, py - particleSize * 0.5F,
                    particleSize, particleSize, tint, alpha);
        }
    }

    private static float hash01(int seed) {
        int x = seed ^ (seed << 13);
        x ^= (x >>> 17);
        x ^= (x << 5);
        return (x & 0xFFFF) / 65535.0F;
    }

    private static float smooth(float t, float a, float b) {
        if (b <= a) return t >= a ? 1F : 0F;
        float x = Math.max(0F, Math.min(1F, (t - a) / (b - a)));
        return x * x * (3F - 2F * x);
    }
}
