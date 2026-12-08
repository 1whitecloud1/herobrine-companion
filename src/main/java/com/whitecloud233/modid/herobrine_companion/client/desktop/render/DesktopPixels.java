package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import java.nio.ByteBuffer;

public final class DesktopPixels {
    private DesktopPixels() { }

    public static void fromRgba(ByteBuffer source, int width, int height, int[] destination,
                                boolean sourcePremultiplied) {
        int count = Math.multiplyExact(width, height);
        if (width <= 0 || height <= 0 || source.remaining() < Math.multiplyExact(count, 4)
                || destination.length != count) throw new IllegalArgumentException("Invalid desktop pixel buffer");
        int base = source.position();
        for (int y = 0; y < height; y++) {
            int row = base + (height - 1 - y) * width * 4;
            for (int x = 0; x < width; x++) {
                int offset = row + x * 4;
                int r = source.get(offset) & 255;
                int g = source.get(offset + 1) & 255;
                int b = source.get(offset + 2) & 255;
                int a = source.get(offset + 3) & 255;
                if (!sourcePremultiplied) {
                    r = (r * a + 127) / 255;
                    g = (g * a + 127) / 255;
                    b = (b * a + 127) / 255;
                }
                destination[y * width + x] = a == 0 ? 0
                        : a << 24 | Math.min(r, a) << 16 | Math.min(g, a) << 8 | Math.min(b, a);
            }
        }
    }
}
