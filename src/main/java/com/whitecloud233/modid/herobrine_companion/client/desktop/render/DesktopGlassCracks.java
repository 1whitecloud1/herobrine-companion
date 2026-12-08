package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.vertex.BufferBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates localized spiderweb glass micro-cracks adapted from FakeCrashScreen's branching
 * tree algorithm, encoded for sequential bloom and circuit-like healing in desktop_vfx.fsh.
 */
public final class DesktopGlassCracks {
    public record Segment(float x1, float y1, float x2, float y2, float order, float thickness, float seed) { }

    private static int cachedSeed = Integer.MIN_VALUE;
    private static List<Segment> cachedSegments = List.of();

    private DesktopGlassCracks() { }

    /** Deterministic micro-spiderweb centered around fingertip tap point in normalized [0..1] canvas UV. */
    public static List<Segment> generate(int seed, float impactX, float impactY, float maxRadius) {
        record CrackNode(float x, float y, float angle, float thickness, float lengthLeft, int depth) { }

        Random rand = new Random(seed * 747796405L + 2891336453L);
        List<Segment> out = new ArrayList<>();
        List<CrackNode> queue = new ArrayList<>();

        int mainCount = 7;
        for (int i = 0; i < mainCount; i++) {
            float angle = (float) (i * 2.0 * Math.PI / mainCount + (rand.nextFloat() - 0.5F) * 0.65F);
            queue.add(new CrackNode(impactX, impactY, angle, 1.0F, maxRadius * (0.72F + rand.nextFloat() * 0.38F), 0));
        }

        // Cross-webbing rings near the impact nucleus
        for (int i = 0; i < mainCount * 2; i++) {
            float r = (0.12F + rand.nextFloat() * 0.36F) * maxRadius;
            float ang = rand.nextFloat() * (float) (Math.PI * 2.0);
            float fx = impactX + (float) Math.cos(ang) * r;
            float fy = impactY + (float) Math.sin(ang) * r;
            float flen = maxRadius * (0.10F + rand.nextFloat() * 0.18F);
            float fang = ang + (float) (Math.PI * 0.5) + (rand.nextFloat() - 0.5F) * 0.5F;
            float x2 = clampCanvas(fx + (float) Math.cos(fang) * flen);
            float y2 = clampCanvas(fy + (float) Math.sin(fang) * flen);
            out.add(new Segment(clampCanvas(fx), clampCanvas(fy), x2, y2,
                    0.15F + (r / maxRadius) * 0.35F, 0.38F, rand.nextFloat()));
        }

        int maxDepth = 6;
        while (!queue.isEmpty() && out.size() < 96) {
            CrackNode node = queue.remove(0);
            if (node.lengthLeft <= 0.004F || node.thickness < 0.16F || node.depth > maxDepth) continue;

            float segLen = Math.min(node.lengthLeft, maxRadius * (0.14F + rand.nextFloat() * 0.22F));
            float nextX = clampCanvas(node.x + (float) Math.cos(node.angle) * segLen);
            float nextY = clampCanvas(node.y + (float) Math.sin(node.angle) * segLen);

            float order = Math.min(0.99F, (node.depth + 0.3F) / (maxDepth + 1.0F));
            out.add(new Segment(node.x, node.y, nextX, nextY, order, node.thickness, rand.nextFloat()));

            float newAngle = node.angle + (rand.nextFloat() - 0.5F) * 0.45F;
            if (rand.nextFloat() < 0.18F) {
                newAngle += (rand.nextBoolean() ? 1F : -1F) * (0.55F + rand.nextFloat() * 0.45F);
            }
            if (rand.nextFloat() < 0.38F) {
                float branchAngle = node.angle + (rand.nextBoolean() ? 1F : -1F) * (0.42F + rand.nextFloat() * 0.55F);
                queue.add(new CrackNode(nextX, nextY, branchAngle, node.thickness * 0.62F,
                        node.lengthLeft - segLen, node.depth + 1));
            }
            queue.add(new CrackNode(nextX, nextY, newAngle, node.thickness * 0.85F,
                    node.lengthLeft - segLen, node.depth + 1));
        }
        return List.copyOf(out);
    }

    static List<Segment> cached(int seed, float impactX, float impactY) {
        if (cachedSeed != seed || cachedSegments.isEmpty()) {
            cachedSeed = seed;
            cachedSegments = generate(seed, impactX, impactY, 0.155F);
        }
        return cachedSegments;
    }

    static void emit(BufferBuilder buffer, List<Segment> segments, float opacity) {
        for (Segment seg : segments) {
            float halfW = 0.0028F + seg.thickness * 0.0034F;
            int r = Math.round(DesktopVfxQuad.clamp01(seg.order) * 255F);
            int g = Math.round(DesktopVfxQuad.clamp01(seg.thickness) * 255F);
            int b = Math.round(DesktopVfxQuad.clamp01(seg.seed) * 255F);
            DesktopVfxQuad.segment(buffer, seg.x1, seg.y1, seg.x2, seg.y2, halfW, r, g, b, opacity);
        }
    }

    private static float clampCanvas(float coord) {
        return Math.max(0.03F, Math.min(0.97F, coord));
    }
}
