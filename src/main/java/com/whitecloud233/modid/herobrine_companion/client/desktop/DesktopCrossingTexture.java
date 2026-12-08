package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.mojang.blaze3d.platform.NativeImage;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

public final class DesktopCrossingTexture implements AutoCloseable {
    private final DynamicTexture texture;
    private final ResourceLocation location;
    private final int size;

    public DesktopCrossingTexture(int size) {
        this.size = size;
        NativeImage image = new NativeImage(size, size, true);
        texture = new DynamicTexture(image);
        location = Minecraft.getInstance().getTextureManager().register("hero_crossing", texture);
    }

    public void update(LatestFrameMailbox frames) {
        var frame = frames.takeLatest();
        if (frame == null) return;
        try {
            NativeImage image = texture.getPixels();
            if (image == null) return;
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                int argb = frame.pixels()[y * size + x];
                int alpha = argb >>> 24;
                int r = alpha == 0 ? 0 : Math.min(255, ((argb >>> 16 & 255) * 255 + alpha / 2) / alpha);
                int g = alpha == 0 ? 0 : Math.min(255, ((argb >>> 8 & 255) * 255 + alpha / 2) / alpha);
                int b = alpha == 0 ? 0 : Math.min(255, ((argb & 255) * 255 + alpha / 2) / alpha);
                image.setPixelRGBA(x, y, alpha << 24 | b << 16 | g << 8 | r);
            }
            texture.upload();
        } finally { frames.release(frame); }
    }

    public ResourceLocation location() { return location; }
    public int size() { return size; }
    @Override public void close() { Minecraft.getInstance().getTextureManager().release(location); }
}
