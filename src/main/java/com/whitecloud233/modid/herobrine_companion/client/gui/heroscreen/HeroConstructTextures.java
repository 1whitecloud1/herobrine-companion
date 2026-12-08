package com.whitecloud233.modid.herobrine_companion.client.gui.heroscreen;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.util.HashMap;
import java.util.Map;

/**
 * Pure-Java procedural high-resolution texture synthesizer for HeroScreen.
 * Uses analytical SDF strokes and multi-octave noise into {@link NativeImage}
 * with zero external image assets and zero {@code java.awt} dependencies.
 */
public final class HeroConstructTextures {
    private static boolean initialized;

    private static ResourceLocation monolithTex;
    private static ResourceLocation typographyTex;
    private static ResourceLocation sidebarTex;
    private static ResourceLocation branchesTex;
    private static ResourceLocation halftoneTex;

    private HeroConstructTextures() {
    }

    public static void ensureLoaded() {
        if (initialized) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getTextureManager() == null) {
            return;
        }
        monolithTex = registerLinear("hero_construct_monolith", buildMonolith());
        typographyTex = registerLinear("hero_construct_typography", buildTypographyAtlas());
        sidebarTex = registerLinear("hero_construct_sidebar", buildSidebarStrip());
        branchesTex = registerLinear("hero_construct_branches", buildFractureBranches());
        halftoneTex = registerLinear("hero_construct_halftone", buildHalftonePlate());
        initialized = true;
    }

    public static ResourceLocation monolith() {
        ensureLoaded();
        return monolithTex;
    }

    public static ResourceLocation typography() {
        ensureLoaded();
        return typographyTex;
    }

    public static ResourceLocation sidebar() {
        ensureLoaded();
        return sidebarTex;
    }

    public static ResourceLocation branches() {
        ensureLoaded();
        return branchesTex;
    }

    public static ResourceLocation halftone() {
        ensureLoaded();
        return halftoneTex;
    }

    private static ResourceLocation registerLinear(String name, NativeImage image) {
        DynamicTexture dyn = new DynamicTexture(image);
        dyn.bind();
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        return Minecraft.getInstance().getTextureManager().register(name, dyn);
    }

    // -------------------------------------------------------------------------
    // 1. Hard-Edged Brutalist End Ring Monolith & Interlocking Trusses (512x512)
    // -------------------------------------------------------------------------
    private static NativeImage buildMonolith() {
        int size = 512;
        NativeImage img = new NativeImage(size, size, true);
        float cx = size * 0.50f;
        float cy = size * 0.50f;

        for (int y = 0; y < size; y++) {
            float ny = (y - cy) / (size * 0.5f);
            for (int x = 0; x < size; x++) {
                float nx = (x - cx) / (size * 0.5f);
                float r = (float) Math.hypot(nx, ny);
                float angle = (float) Math.atan2(ny, nx);

                // Architectural split plane across -44 deg.
                float splitProj = nx * 0.72f - ny * 0.69f;
                float ringMask = smoothBand(r, 0.44f, 0.88f, 0.008f);
                // Clean diagonal architectural break slot.
                float cutGap = smoothStep(-0.06f, -0.045f, splitProj)
                             * (1.0f - smoothStep(0.055f, 0.07f, splitProj));
                // Heavy void-ink left buttress truss & upper-right Klein-blue gusset wedge.
                float darkTruss = smoothTriangle(nx, ny, -0.86f, -0.32f, -0.05f, 0.02f, -0.36f, 0.80f, 0.008f);
                float blueGusset = smoothTriangle(nx, ny, 0.14f, -0.10f, 0.82f, -0.44f, 0.46f, -0.82f, 0.008f);

                float baseMask = Math.max(ringMask * (1.0f - cutGap * 0.92f), Math.max(darkTruss * 0.96f, blueGusset * 0.94f));
                if (baseMask <= 0.005f) {
                    continue;
                }

                // Subtle brushed architectural stone grain (high contrast, zero muddy smudge).
                float streak = fbm(x * 0.06f + y * 0.014f, y * 0.014f - x * 0.005f);
                float fineGrain = fbm(x * 0.22f, y * 0.22f);
                float whiteHalf = smoothStep(-0.015f, 0.015f, splitProj);

                // Stark light/dark split: luminous chalk-concrete vs deep void ink.
                float chalkLum = 0.80f + streak * 0.15f + (fineGrain - 0.5f) * 0.09f;
                float darkLum = 0.045f + streak * 0.06f + (fineGrain - 0.5f) * 0.04f;
                float lum = Mth.lerp(whiteHalf, darkLum, chalkLum);

                // Architectural circumference tick marks notched into the concrete arc.
                float outerTick = smoothStep(0.79f, 0.83f, r) * (1.0f - smoothStep(0.87f, 0.89f, r))
                                * smoothStep(0.88f, 0.95f, (float) Math.cos(angle * 36.0));

                float innerRim = 1.0f - smoothStep(0.0f, 0.014f, Math.abs(r - 0.445f));
                float outerRim = 1.0f - smoothStep(0.0f, 0.014f, Math.abs(r - 0.875f));
                float bevel = Math.max(innerRim, outerRim);

                float rCol = Mth.clamp(lum * 0.94f + bevel * 0.28f - outerTick * 0.45f * whiteHalf, 0f, 1f);
                float gCol = Mth.clamp(lum * 0.97f + bevel * 0.32f - outerTick * 0.40f * whiteHalf, 0f, 1f);
                float bCol = Mth.clamp(lum * 1.03f + bevel * 0.38f + outerTick * 0.25f * (1f - whiteHalf), 0f, 1f);

                // Pitch void-ink override on intersecting brutalist truss with sharp chalk bevel edge.
                if (darkTruss > 0.01f) {
                    float edgeHi = darkTruss * (1.0f - darkTruss) * 3.8f;
                    rCol = Mth.lerp(darkTruss, rCol, 0.03f + edgeHi * 0.45f);
                    gCol = Mth.lerp(darkTruss, gCol, 0.05f + edgeHi * 0.65f);
                    bCol = Mth.lerp(darkTruss, bCol, 0.12f + edgeHi * 0.95f);
                }

                // Saturated Klein-blue structural wedge gusset & inner portal ring.
                float innerCobalt = smoothBand(r, 0.37f, 0.435f, 0.007f) * (1.0f - cutGap * 0.85f);
                float blueAccent = Math.max(innerCobalt, blueGusset * 0.92f);
                if (blueAccent > 0.01f) {
                    rCol = Mth.lerp(blueAccent, rCol, 0.06f);
                    gCol = Mth.lerp(blueAccent, gCol, 0.27f);
                    bCol = Mth.lerp(blueAccent, bCol, 1.00f);
                    baseMask = Math.max(baseMask, blueAccent);
                }

                img.setPixelRGBA(x, y, packAbgr(
                        Math.round(rCol * 255f),
                        Math.round(gCol * 255f),
                        Math.round(bCol * 255f),
                        Math.round(Mth.clamp(baseMask, 0f, 1f) * 255f)
                ));
            }
        }
        return img;
    }

    // -------------------------------------------------------------------------
    // 2. Ultra-Crisp High-Contrast Brutalist Typography Atlas (2048x1024, 5 UV bands)
    // -------------------------------------------------------------------------
    private static NativeImage buildTypographyAtlas() {
        int w = 2048;
        int h = 1024;
        NativeImage img = new NativeImage(w, h, true);

        // Band 0 (y: 8..208): Ultra-heavy cropped architectural display title + Klein datum bar
        drawTextSdf(img, "END RING // WATCHER", 36f, 24f, 164f, 24.4f, 13.0f, 240, 246, 255, 255);
        fillRect(img, 36, 196, 1976, 8, 20, 74, 255, 245);
        // Band 1 (y: 224..400): Heavy architectural floor wall text
        drawTextSdf(img, "THE LAST LIGHT AT THE EDGE", 36f, 240f, 124f, 16.4f, 9.6f, 224, 236, 255, 250);
        // Band 2 (y: 420..596): Inverted stark chalk-white beam + Void black grotesque type
        fillRect(img, 0, 428, 2048, 164, 232, 240, 255, 242);
        fillRect(img, 0, 428, 36, 164, 20, 72, 255, 255);
        drawTextSdf(img, "WAKE OR DREAM :: BOUNDARY", 72f, 452f, 112f, 16.4f, 9.2f, 6, 10, 24, 255);
        // Band 3 (y: 620..796): Dark ink structural placard with blazing Klein-blue text & white trim
        fillRect(img, 0, 628, 2048, 164, 6, 10, 24, 242);
        fillRect(img, 0, 628, 2048, 8, 236, 244, 255, 245);
        drawTextSdf(img, "HEROBRINE // 0X4E_4F_54", 48f, 652f, 112f, 15.6f, 10.4f, 44, 114, 255, 255);
        // Band 4 (y: 820..1004): Technical micro strip + hairline divider + high-contrast barcode
        drawTextSdf(img, "OVERWORLD <> END_RING", 48f, 848f, 72f, 10.0f, 8.0f, 226, 236, 255, 245);
        fillRect(img, 48, 960, 1960, 10, 20, 72, 255, 250);
        drawBarcode(img, 1440, 836, 520, 96, 0x4E4F54, 236, 244, 255, 238);

        return img;
    }

    // -------------------------------------------------------------------------
    // 3. Electric Klein-Blue Vertical Sidebar Telemetry Strip (128x1024)
    // -------------------------------------------------------------------------
    private static NativeImage buildSidebarStrip() {
        int w = 128;
        int h = 1024;
        NativeImage img = new NativeImage(w, h, true);

        // Rich Klein-blue vertical gradient + crisp right ruler seam.
        for (int y = 0; y < h; y++) {
            float t = (float) y / h;
            int r = Math.round(Mth.lerp(t, 16f, 6f));
            int g = Math.round(Mth.lerp(t, 64f, 36f));
            int b = Math.round(Mth.lerp(t, 255f, 218f));
            for (int x = 0; x < w; x++) {
                float edge = x > w - 5 ? 1.0f : 0.0f;
                int pr = edge > 0 ? 190 : r;
                int pg = edge > 0 ? 220 : g;
                int pb = edge > 0 ? 255 : b;
                img.setPixelRGBA(x, y, packAbgr(pr, pg, pb, 242));
            }
        }

        // Millimeter ruler ticks along right seam.
        for (int y = 16; y < h - 16; y += 10) {
            int tickLen = (y % 50 == 16) ? 20 : 9;
            int thickness = (y % 100 == 16) ? 2 : 1;
            fillRect(img, w - 5 - tickLen, y, tickLen, thickness, 220, 236, 255, 210);
        }

        // Top geometric End Ring emblem & crosshair.
        drawRingSdf(img, 58f, 64f, 26f, 3.2f, 240, 246, 255, 255);
        drawRingSdf(img, 58f, 64f, 12f, 2.0f, 175, 210, 255, 230);
        drawLineSdf(img, 20f, 64f, 96f, 64f, 1.4f, 220, 236, 255, 210);
        drawLineSdf(img, 58f, 26f, 58f, 102f, 1.4f, 220, 236, 255, 210);

        // Vertical rotated display lettering along the strip (rendered horizontally then rotated 90 deg CCW).
        NativeImage stripText = new NativeImage(720, 64, true);
        drawTextSdf(stripText, "END RING // WATCHER // BOUNDARY", 8f, 14f, 32f, 3.4f, 3.2f, 238, 244, 255, 248);
        for (int sy = 0; sy < stripText.getHeight(); sy++) {
            for (int sx = 0; sx < stripText.getWidth(); sx++) {
                int abgr = stripText.getPixelRGBA(sx, sy);
                int a = (abgr >>> 24) & 0xFF;
                if (a > 4) {
                    int dx = 28 + sy;
                    int dy = 832 - sx;
                    if (dx >= 0 && dx < w && dy >= 0 && dy < h) {
                        blendPixel(img, dx, dy, abgr & 0xFF, (abgr >>> 8) & 0xFF, (abgr >>> 16) & 0xFF, a / 255f);
                    }
                }
            }
        }
        stripText.close();

        // Crisp vertical-style barcode block near lower third.
        drawBarcode(img, 18, 860, 82, 92, 0x2025E, 236, 244, 255, 240);
        return img;
    }

    // -------------------------------------------------------------------------
    // 4. Recursive Code-Fracture Branches & Poppy Spores (512x512)
    // -------------------------------------------------------------------------
    private static NativeImage buildFractureBranches() {
        int size = 512;
        NativeImage img = new NativeImage(size, size, true);
        drawBranchRecursive(img, 110f, 490f, -1.08f, 138f, 5.2f, 0, 1337);
        drawBranchRecursive(img, 185f, 498f, -1.24f, 105f, 3.8f, 1, 4242);
        return img;
    }

    private static void drawBranchRecursive(NativeImage img, float x0, float y0, float angle,
                                            float len, float width, int depth, int seed) {
        if (depth > 5 || len < 9f) {
            return;
        }
        int segments = 4;
        float cx = x0;
        float cy = y0;
        float curAngle = angle;
        for (int i = 0; i < segments; i++) {
            float jitter = (hash(seed + depth * 31 + i * 17) - 0.5f) * 0.28f;
            curAngle += jitter;
            float step = len / segments;
            float nx = cx + (float) Math.cos(curAngle) * step;
            float ny = cy + (float) Math.sin(curAngle) * step;

            // Blue outer energy aura + crisp white core.
            drawLineSdf(img, cx, cy, nx, ny, width + 1.8f, 24, 88, 255, Math.round(115 * (1.0f - depth * 0.12f)));
            drawLineSdf(img, cx, cy, nx, ny, Math.max(0.9f, width), 240, 246, 255, 235);

            if (i == segments - 1 || (depth >= 1 && i == 1 && hash(seed + i * 97) > 0.45f)) {
                if (depth >= 2 && hash(seed + depth * 53 + i * 19) > 0.35f) {
                    drawSporeStarburst(img, nx, ny, 7f + (5 - depth) * 2.5f);
                }
            }
            cx = nx;
            cy = ny;
        }
        drawBranchRecursive(img, cx, cy, curAngle - 0.36f - hash(seed + 3) * 0.18f, len * 0.72f, width * 0.68f, depth + 1, seed * 3 + 7);
        if (hash(seed + depth * 13) > 0.25f) {
            drawBranchRecursive(img, cx, cy, curAngle + 0.30f + hash(seed + 9) * 0.22f, len * 0.68f, width * 0.64f, depth + 1, seed * 5 + 11);
        }
    }

    private static void drawSporeStarburst(NativeImage img, float cx, float cy, float radius) {
        int spokes = 12;
        for (int i = 0; i < spokes; i++) {
            float a = (float) (i * Math.PI * 2.0 / spokes);
            float tx = cx + (float) Math.cos(a) * radius;
            float ty = cy + (float) Math.sin(a) * radius;
            drawLineSdf(img, cx, cy, tx, ty, 0.9f, 230, 242, 255, 210);
        }
        drawRingSdf(img, cx, cy, radius * 0.22f, 1.5f, 38, 108, 255, 245);
    }

    // -------------------------------------------------------------------------
    // 5. Radial Halftone Plate + Crosshairs (256x256)
    // -------------------------------------------------------------------------
    private static NativeImage buildHalftonePlate() {
        int size = 256;
        NativeImage img = new NativeImage(size, size, true);
        int step = 12;
        for (int gy = step / 2; gy < size; gy += step) {
            for (int gx = step / 2; gx < size; gx += step) {
                float dx = (gx - size * 0.5f) / (size * 0.5f);
                float dy = (gy - size * 0.5f) / (size * 0.5f);
                float dist = (float) Math.hypot(dx, dy);
                float falloff = Math.max(0f, 1.0f - dist);
                if (falloff <= 0.05f) {
                    continue;
                }
                float r = 1.0f + falloff * 3.4f;
                drawDiscSdf(img, gx, gy, r, 165, 200, 255, Math.round(falloff * 185f));
            }
        }
        return img;
    }

    // =========================================================================
    // SDF Rasterization Primitives & Geometric Constructivist Vector Font
    // =========================================================================
    private static void fillRect(NativeImage img, int x0, int y0, int w, int h, int r, int g, int b, int a) {
        int x1 = Math.min(img.getWidth(), x0 + w);
        int y1 = Math.min(img.getHeight(), y0 + h);
        for (int y = Math.max(0, y0); y < y1; y++) {
            for (int x = Math.max(0, x0); x < x1; x++) {
                blendPixel(img, x, y, r, g, b, a / 255f);
            }
        }
    }

    private static void drawBarcode(NativeImage img, int x0, int y0, int w, int h, int seed, int r, int g, int b, int a) {
        int x = x0;
        int idx = 0;
        while (x < x0 + w - 2) {
            int barW = 1 + Math.round(hash(seed + idx * 13) * 4f);
            int gap = 1 + Math.round(hash(seed + idx * 29 + 5) * 3f);
            fillRect(img, x, y0, Math.min(barW, x0 + w - x), h, r, g, b, a);
            x += barW + gap;
            idx++;
        }
    }

    private static void drawLineSdf(NativeImage img, float x0, float y0, float x1, float y1,
                                    float thickness, int r, int g, int b, int a) {
        float half = thickness * 0.5f;
        float pad = half + 1.5f;
        int minX = Math.max(0, (int) Math.floor(Math.min(x0, x1) - pad));
        int maxX = Math.min(img.getWidth() - 1, (int) Math.ceil(Math.max(x0, x1) + pad));
        int minY = Math.max(0, (int) Math.floor(Math.min(y0, y1) - pad));
        int maxY = Math.min(img.getHeight() - 1, (int) Math.ceil(Math.max(y0, y1) + pad));

        float vx = x1 - x0;
        float vy = y1 - y0;
        float lenSq = Math.max(1e-5f, vx * vx + vy * vy);
        float alphaBase = a / 255f;

        for (int y = minY; y <= maxY; y++) {
            float py = y + 0.5f;
            for (int x = minX; x <= maxX; x++) {
                float px = x + 0.5f;
                float wx = px - x0;
                float wy = py - y0;
                float t = Mth.clamp((wx * vx + wy * vy) / lenSq, 0f, 1f);
                float dx = wx - vx * t;
                float dy = wy - vy * t;
                float d = (float) Math.hypot(dx, dy) - half;
                float cov = 1.0f - smoothStep(-0.75f, 0.75f, d);
                if (cov > 0.01f) {
                    blendPixel(img, x, y, r, g, b, cov * alphaBase);
                }
            }
        }
    }

    private static void drawRingSdf(NativeImage img, float cx, float cy, float radius, float thickness,
                                    int r, int g, int b, int a) {
        float half = thickness * 0.5f;
        float pad = radius + half + 2f;
        int minX = Math.max(0, (int) Math.floor(cx - pad));
        int maxX = Math.min(img.getWidth() - 1, (int) Math.ceil(cx + pad));
        int minY = Math.max(0, (int) Math.floor(cy - pad));
        int maxY = Math.min(img.getHeight() - 1, (int) Math.ceil(cy + pad));
        float alphaBase = a / 255f;

        for (int y = minY; y <= maxY; y++) {
            float dy = y + 0.5f - cy;
            for (int x = minX; x <= maxX; x++) {
                float dx = x + 0.5f - cx;
                float d = Math.abs((float) Math.hypot(dx, dy) - radius) - half;
                float cov = 1.0f - smoothStep(-0.75f, 0.75f, d);
                if (cov > 0.01f) {
                    blendPixel(img, x, y, r, g, b, cov * alphaBase);
                }
            }
        }
    }

    private static void drawDiscSdf(NativeImage img, float cx, float cy, float radius, int r, int g, int b, int a) {
        float pad = radius + 2f;
        int minX = Math.max(0, (int) Math.floor(cx - pad));
        int maxX = Math.min(img.getWidth() - 1, (int) Math.ceil(cx + pad));
        int minY = Math.max(0, (int) Math.floor(cy - pad));
        int maxY = Math.min(img.getHeight() - 1, (int) Math.ceil(cy + pad));
        float alphaBase = a / 255f;

        for (int y = minY; y <= maxY; y++) {
            float dy = y + 0.5f - cy;
            for (int x = minX; x <= maxX; x++) {
                float dx = x + 0.5f - cx;
                float d = (float) Math.hypot(dx, dy) - radius;
                float cov = 1.0f - smoothStep(-0.75f, 0.75f, d);
                if (cov > 0.01f) {
                    blendPixel(img, x, y, r, g, b, cov * alphaBase);
                }
            }
        }
    }

    private static void drawTextSdf(NativeImage img, String text, float startX, float startY,
                                    float charH, float stroke, float tracking,
                                    int r, int g, int b, int a) {
        float charW = charH * 0.62f;
        float x = startX;
        float pad = stroke + 2f;
        float alphaBase = a / 255f;

        for (int i = 0; i < text.length(); i++) {
            char ch = Character.toUpperCase(text.charAt(i));
            if (ch == ' ') {
                x += charW * 0.55f + tracking;
                continue;
            }
            float[][] segs = GLYPHS.get(ch);
            if (segs != null && segs.length > 0) {
                float w = (ch == 'I' || ch == ':' || ch == '.') ? charW * 0.42f : charW;
                int minX = Math.max(0, (int) Math.floor(x - pad));
                int maxX = Math.min(img.getWidth() - 1, (int) Math.ceil(x + w + pad));
                int minY = Math.max(0, (int) Math.floor(startY - pad));
                int maxY = Math.min(img.getHeight() - 1, (int) Math.ceil(startY + charH + pad));
                float half = stroke * 0.5f;

                for (int py = minY; py <= maxY; py++) {
                    float fy = py + 0.5f;
                    for (int px = minX; px <= maxX; px++) {
                        float fx = px + 0.5f;
                        float minDist = 1e9f;
                        for (float[] seg : segs) {
                            float sx0 = x + seg[0] * w;
                            float sy0 = startY + seg[1] * charH;
                            float sx1 = x + seg[2] * w;
                            float sy1 = startY + seg[3] * charH;
                            float d = distToSegment(fx, fy, sx0, sy0, sx1, sy1);
                            if (d < minDist) {
                                minDist = d;
                            }
                        }
                        float cov = 1.0f - smoothStep(-0.75f, 0.75f, minDist - half);
                        if (cov > 0.01f) {
                            blendPixel(img, px, py, r, g, b, cov * alphaBase);
                        }
                    }
                }
                x += w + tracking;
            } else {
                x += charW * 0.6f + tracking;
            }
        }
    }

    private static float distToSegment(float px, float py, float x0, float y0, float x1, float y1) {
        float vx = x1 - x0;
        float vy = y1 - y0;
        float wx = px - x0;
        float wy = py - y0;
        float lenSq = Math.max(1e-5f, vx * vx + vy * vy);
        float t = Mth.clamp((wx * vx + wy * vy) / lenSq, 0f, 1f);
        float dx = wx - vx * t;
        float dy = wy - vy * t;
        return (float) Math.hypot(dx, dy);
    }

    private static void blendPixel(NativeImage img, int x, int y, int r, int g, int b, float srcA) {
        if (srcA <= 0f) return;
        int dst = img.getPixelRGBA(x, y);
        int dstA = (dst >>> 24) & 0xFF;
        if (dstA == 0) {
            img.setPixelRGBA(x, y, packAbgr(r, g, b, Math.round(Mth.clamp(srcA, 0f, 1f) * 255f)));
            return;
        }
        float da = dstA / 255f;
        float dr = (dst & 0xFF) / 255f;
        float dg = ((dst >>> 8) & 0xFF) / 255f;
        float db = ((dst >>> 16) & 0xFF) / 255f;

        float outA = srcA + da * (1f - srcA);
        if (outA <= 0.001f) return;
        float outR = (r / 255f * srcA + dr * da * (1f - srcA)) / outA;
        float outG = (g / 255f * srcA + dg * da * (1f - srcA)) / outA;
        float outB = (b / 255f * srcA + db * da * (1f - srcA)) / outA;

        img.setPixelRGBA(x, y, packAbgr(
                Math.round(Mth.clamp(outR, 0f, 1f) * 255f),
                Math.round(Mth.clamp(outG, 0f, 1f) * 255f),
                Math.round(Mth.clamp(outB, 0f, 1f) * 255f),
                Math.round(Mth.clamp(outA, 0f, 1f) * 255f)
        ));
    }

    private static int packAbgr(int r, int g, int b, int a) {
        return ((a & 0xFF) << 24) | ((b & 0xFF) << 16) | ((g & 0xFF) << 8) | (r & 0xFF);
    }

    private static float smoothTriangle(float px, float py,
                                        float ax, float ay, float bx, float by, float cx, float cy,
                                        float edge) {
        float e0x = bx - ax, e0y = by - ay;
        float e1x = cx - bx, e1y = cy - by;
        float e2x = ax - cx, e2y = ay - cy;

        float v0x = px - ax, v0y = py - ay;
        float v1x = px - bx, v1y = py - by;
        float v2x = px - cx, v2y = py - cy;

        float pq0t = Mth.clamp((v0x * e0x + v0y * e0y) / Math.max(1e-6f, e0x * e0x + e0y * e0y), 0f, 1f);
        float pq1t = Mth.clamp((v1x * e1x + v1y * e1y) / Math.max(1e-6f, e1x * e1x + e1y * e1y), 0f, 1f);
        float pq2t = Mth.clamp((v2x * e2x + v2y * e2y) / Math.max(1e-6f, e2x * e2x + e2y * e2y), 0f, 1f);

        float pq0x = v0x - e0x * pq0t, pq0y = v0y - e0y * pq0t;
        float pq1x = v1x - e1x * pq1t, pq1y = v1y - e1y * pq1t;
        float pq2x = v2x - e2x * pq2t, pq2y = v2y - e2y * pq2t;

        float s = Math.signum(e0x * e2y - e0y * e2x);
        float d0sq = pq0x * pq0x + pq0y * pq0y;
        float d1sq = pq1x * pq1x + pq1y * pq1y;
        float d2sq = pq2x * pq2x + pq2y * pq2y;

        float c0 = s * (v0x * e0y - v0y * e0x);
        float c1 = s * (v1x * e1y - v1y * e1x);
        float c2 = s * (v2x * e2y - v2y * e2x);

        float minSq = Math.min(d0sq, Math.min(d1sq, d2sq));
        float minCross = Math.min(c0, Math.min(c1, c2));
        float signedDist = (minCross > 0f ? 1f : -1f) * (float) Math.sqrt(minSq);
        return smoothStep(-edge, edge, signedDist);
    }

    private static float smoothStep(float edge0, float edge1, float x) {
        float t = Mth.clamp((x - edge0) / (edge1 - edge0), 0f, 1f);
        return t * t * (3f - 2f * t);
    }

    private static float smoothBand(float val, float low, float high, float edge) {
        return smoothStep(low - edge, low + edge, val) * (1.0f - smoothStep(high - edge, high + edge, val));
    }

    private static float hash(int n) {
        int x = (n << 13) ^ n;
        return 1.0f - ((x * (x * x * 15731 + 789221) + 1376312589) & 0x7fffffff) / 1073741824.0f;
    }

    private static float hash2(int ix, int iy) {
        int n = ix * 374761393 + iy * 668265263;
        n = (n ^ (n >>> 13)) * 1274126177;
        return ((n ^ (n >>> 16)) & 0x7FFFFFFF) / 2147483647.0f;
    }

    private static float valueNoise(float x, float y) {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        float fx = x - ix;
        float fy = y - iy;
        fx = fx * fx * (3f - 2f * fx);
        fy = fy * fy * (3f - 2f * fy);
        float a = hash2(ix, iy);
        float b = hash2(ix + 1, iy);
        float c = hash2(ix, iy + 1);
        float d = hash2(ix + 1, iy + 1);
        return Mth.lerp(fy, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d));
    }

    private static float fbm(float x, float y) {
        float v = 0f;
        float amp = 0.5f;
        for (int i = 0; i < 4; i++) {
            v += amp * valueNoise(x, y);
            x *= 2.02f;
            y *= 2.03f;
            amp *= 0.5f;
        }
        return v;
    }

    // Chamfered architectural grotesque glyph strokes in normalized [0..1]x[0..1] space.
    private static final Map<Character, float[][]> GLYPHS = new HashMap<>();

    static {
        GLYPHS.put('A', new float[][]{{0f, 1f, 0.28f, 0f}, {0.28f, 0f, 0.72f, 0f}, {0.72f, 0f, 1f, 1f}, {0.16f, 0.62f, 0.84f, 0.62f}});
        GLYPHS.put('B', new float[][]{{0.08f, 0f, 0.08f, 1f}, {0.08f, 0f, 0.76f, 0f}, {0.76f, 0f, 0.94f, 0.16f}, {0.94f, 0.16f, 0.94f, 0.36f}, {0.94f, 0.36f, 0.74f, 0.48f}, {0.08f, 0.48f, 0.78f, 0.48f}, {0.78f, 0.48f, 0.98f, 0.64f}, {0.98f, 0.64f, 0.98f, 0.84f}, {0.98f, 0.84f, 0.78f, 1f}, {0.08f, 1f, 0.78f, 1f}});
        GLYPHS.put('C', new float[][]{{0.94f, 0.18f, 0.76f, 0f}, {0.76f, 0f, 0.24f, 0f}, {0.24f, 0f, 0.06f, 0.18f}, {0.06f, 0.18f, 0.06f, 0.82f}, {0.06f, 0.82f, 0.24f, 1f}, {0.24f, 1f, 0.76f, 1f}, {0.76f, 1f, 0.94f, 0.82f}});
        GLYPHS.put('D', new float[][]{{0.08f, 0f, 0.08f, 1f}, {0.08f, 0f, 0.72f, 0f}, {0.72f, 0f, 0.96f, 0.24f}, {0.96f, 0.24f, 0.96f, 0.76f}, {0.96f, 0.76f, 0.72f, 1f}, {0.08f, 1f, 0.72f, 1f}});
        GLYPHS.put('E', new float[][]{{0.08f, 0f, 0.08f, 1f}, {0.08f, 0f, 0.95f, 0f}, {0.08f, 0.48f, 0.78f, 0.48f}, {0.08f, 1f, 0.95f, 1f}});
        GLYPHS.put('F', new float[][]{{0.08f, 0f, 0.08f, 1f}, {0.08f, 0f, 0.95f, 0f}, {0.08f, 0.48f, 0.78f, 0.48f}});
        GLYPHS.put('G', new float[][]{{0.94f, 0.18f, 0.76f, 0f}, {0.76f, 0f, 0.24f, 0f}, {0.24f, 0f, 0.06f, 0.18f}, {0.06f, 0.18f, 0.06f, 0.82f}, {0.06f, 0.82f, 0.24f, 1f}, {0.24f, 1f, 0.78f, 1f}, {0.78f, 1f, 0.94f, 0.82f}, {0.94f, 0.82f, 0.94f, 0.52f}, {0.54f, 0.52f, 0.94f, 0.52f}});
        GLYPHS.put('H', new float[][]{{0.08f, 0f, 0.08f, 1f}, {0.92f, 0f, 0.92f, 1f}, {0.08f, 0.48f, 0.92f, 0.48f}});
        GLYPHS.put('I', new float[][]{{0.50f, 0f, 0.50f, 1f}, {0.16f, 0f, 0.84f, 0f}, {0.16f, 1f, 0.84f, 1f}});
        GLYPHS.put('K', new float[][]{{0.08f, 0f, 0.08f, 1f}, {0.92f, 0f, 0.14f, 0.52f}, {0.22f, 0.46f, 0.96f, 1f}});
        GLYPHS.put('L', new float[][]{{0.08f, 0f, 0.08f, 1f}, {0.08f, 1f, 0.94f, 1f}});
        GLYPHS.put('M', new float[][]{{0.06f, 1f, 0.06f, 0f}, {0.06f, 0f, 0.50f, 0.62f}, {0.50f, 0.62f, 0.94f, 0f}, {0.94f, 0f, 0.94f, 1f}});
        GLYPHS.put('N', new float[][]{{0.08f, 1f, 0.08f, 0f}, {0.08f, 0f, 0.92f, 1f}, {0.92f, 1f, 0.92f, 0f}});
        GLYPHS.put('O', new float[][]{{0.24f, 0f, 0.76f, 0f}, {0.76f, 0f, 0.94f, 0.20f}, {0.94f, 0.20f, 0.94f, 0.80f}, {0.94f, 0.80f, 0.76f, 1f}, {0.76f, 1f, 0.24f, 1f}, {0.24f, 1f, 0.06f, 0.80f}, {0.06f, 0.80f, 0.06f, 0.20f}, {0.06f, 0.20f, 0.24f, 0f}});
        GLYPHS.put('R', new float[][]{{0.08f, 0f, 0.08f, 1f}, {0.08f, 0f, 0.78f, 0f}, {0.78f, 0f, 0.94f, 0.16f}, {0.94f, 0.16f, 0.94f, 0.38f}, {0.94f, 0.38f, 0.76f, 0.52f}, {0.08f, 0.52f, 0.76f, 0.52f}, {0.52f, 0.52f, 0.96f, 1f}});
        GLYPHS.put('S', new float[][]{{0.92f, 0.14f, 0.76f, 0f}, {0.76f, 0f, 0.24f, 0f}, {0.24f, 0f, 0.08f, 0.16f}, {0.08f, 0.16f, 0.08f, 0.36f}, {0.08f, 0.36f, 0.26f, 0.48f}, {0.26f, 0.48f, 0.76f, 0.52f}, {0.76f, 0.52f, 0.94f, 0.64f}, {0.94f, 0.64f, 0.94f, 0.84f}, {0.94f, 0.84f, 0.76f, 1f}, {0.76f, 1f, 0.22f, 1f}, {0.22f, 1f, 0.06f, 0.84f}});
        GLYPHS.put('T', new float[][]{{0.02f, 0f, 0.98f, 0f}, {0.50f, 0f, 0.50f, 1f}});
        GLYPHS.put('U', new float[][]{{0.08f, 0f, 0.08f, 0.80f}, {0.08f, 0.80f, 0.26f, 1f}, {0.26f, 1f, 0.74f, 1f}, {0.74f, 1f, 0.92f, 0.80f}, {0.92f, 0.80f, 0.92f, 0f}});
        GLYPHS.put('V', new float[][]{{0.04f, 0f, 0.50f, 1f}, {0.50f, 1f, 0.96f, 0f}});
        GLYPHS.put('W', new float[][]{{0.02f, 0f, 0.26f, 1f}, {0.26f, 1f, 0.50f, 0.38f}, {0.50f, 0.38f, 0.74f, 1f}, {0.74f, 1f, 0.98f, 0f}});
        GLYPHS.put('X', new float[][]{{0.06f, 0f, 0.94f, 1f}, {0.94f, 0f, 0.06f, 1f}});
        GLYPHS.put('Y', new float[][]{{0.06f, 0f, 0.50f, 0.52f}, {0.94f, 0f, 0.50f, 0.52f}, {0.50f, 0.52f, 0.50f, 1f}});
        GLYPHS.put('0', new float[][]{{0.24f, 0f, 0.76f, 0f}, {0.76f, 0f, 0.94f, 0.20f}, {0.94f, 0.20f, 0.94f, 0.80f}, {0.94f, 0.80f, 0.76f, 1f}, {0.76f, 1f, 0.24f, 1f}, {0.24f, 1f, 0.06f, 0.80f}, {0.06f, 0.80f, 0.06f, 0.20f}, {0.06f, 0.20f, 0.24f, 0f}, {0.16f, 0.84f, 0.84f, 0.16f}});
        GLYPHS.put('1', new float[][]{{0.26f, 0.22f, 0.54f, 0f}, {0.54f, 0f, 0.54f, 1f}, {0.18f, 1f, 0.88f, 1f}});
        GLYPHS.put('2', new float[][]{{0.10f, 0.20f, 0.28f, 0f}, {0.28f, 0f, 0.76f, 0f}, {0.76f, 0f, 0.94f, 0.18f}, {0.94f, 0.18f, 0.94f, 0.38f}, {0.94f, 0.38f, 0.08f, 1f}, {0.08f, 1f, 0.96f, 1f}});
        GLYPHS.put('3', new float[][]{{0.10f, 0f, 0.78f, 0f}, {0.78f, 0f, 0.94f, 0.18f}, {0.94f, 0.18f, 0.76f, 0.46f}, {0.36f, 0.46f, 0.76f, 0.46f}, {0.76f, 0.46f, 0.94f, 0.64f}, {0.94f, 0.64f, 0.94f, 0.84f}, {0.94f, 0.84f, 0.76f, 1f}, {0.10f, 1f, 0.76f, 1f}});
        GLYPHS.put('4', new float[][]{{0.74f, 0f, 0.06f, 0.68f}, {0.06f, 0.68f, 0.96f, 0.68f}, {0.74f, 0f, 0.74f, 1f}});
        GLYPHS.put('5', new float[][]{{0.92f, 0f, 0.12f, 0f}, {0.12f, 0f, 0.12f, 0.44f}, {0.12f, 0.44f, 0.76f, 0.44f}, {0.76f, 0.44f, 0.94f, 0.60f}, {0.94f, 0.60f, 0.94f, 0.84f}, {0.94f, 0.84f, 0.76f, 1f}, {0.76f, 1f, 0.10f, 1f}});
        GLYPHS.put('/', new float[][]{{0.86f, 0f, 0.14f, 1f}});
        GLYPHS.put(':', new float[][]{{0.44f, 0.24f, 0.56f, 0.24f}, {0.44f, 0.76f, 0.56f, 0.76f}});
        GLYPHS.put('.', new float[][]{{0.44f, 0.86f, 0.56f, 0.86f}});
        GLYPHS.put('-', new float[][]{{0.14f, 0.50f, 0.86f, 0.50f}});
        GLYPHS.put('_', new float[][]{{0.04f, 0.96f, 0.96f, 0.96f}});
        GLYPHS.put('<', new float[][]{{0.84f, 0.14f, 0.16f, 0.50f}, {0.16f, 0.50f, 0.84f, 0.86f}});
        GLYPHS.put('>', new float[][]{{0.16f, 0.14f, 0.84f, 0.50f}, {0.84f, 0.50f, 0.16f, 0.86f}});
    }
}
