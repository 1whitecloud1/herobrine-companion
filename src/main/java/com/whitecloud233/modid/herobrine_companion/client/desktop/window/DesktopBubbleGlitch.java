package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

/**
 * Pure deterministic micro-glitch text shimmer for desktop Herobrine anomaly and alert callouts.
 * Temporarily flickers 1-2 characters for the first ~550ms before locking into crisp readable text.
 */
public final class DesktopBubbleGlitch {
    public static final long DURATION_NANOS = 550_000_000L;
    public static final long STEP_NANOS = 90_000_000L;
    private static final char[] GLYPHS = {'#', '%', '&', '/', '_', '§', '?', '┼', '▒'};

    private DesktopBubbleGlitch() {
    }

    public static boolean isActive(long elapsedNanos) {
        return elapsedNanos >= 0L && elapsedNanos < DURATION_NANOS;
    }

    public static String apply(String source, long elapsedNanos) {
        if (source == null || source.isEmpty() || !isActive(elapsedNanos)) {
            return source == null ? "" : source;
        }
        int len = source.length();
        int[] validIndices = new int[len];
        int validCount = 0;
        for (int i = 0; i < len; i++) {
            char c = source.charAt(i);
            if (!Character.isWhitespace(c) && !Character.isSurrogate(c)) {
                validIndices[validCount++] = i;
            }
        }
        if (validCount == 0) {
            return source;
        }
        int step = (int) (elapsedNanos / STEP_NANOS);
        int glitches = validCount >= 6 ? 2 : 1;
        int slotA = validIndices[Math.floorMod(mix(step, 0x1F123BB5L), validCount)];
        int slotB = glitches > 1 ? validIndices[Math.floorMod(mix(step, 0x7A93D211L), validCount)] : -1;

        StringBuilder out = new StringBuilder(len);
        for (int i = 0; i < len; i++) {
            char c = source.charAt(i);
            if (i == slotA || i == slotB) {
                int glyphIdx = Math.floorMod(mix(step * 31 + i, 0x4C957F2DL), GLYPHS.length);
                out.append(GLYPHS[glyphIdx]);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static int mix(int a, long salt) {
        long h = salt + a * 0x9E3779B97F4A7C15L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        return (int) (h ^ (h >>> 16));
    }
}
