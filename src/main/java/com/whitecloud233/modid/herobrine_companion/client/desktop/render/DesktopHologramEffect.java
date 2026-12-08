package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPropLayout;
import net.minecraft.resources.ResourceLocation;

/**
 * Projects a tilted Klein-Blue / Void-Violet holographic telemetry panel beside Herobrine
 * during AI reasoning or external document/screen observations, plus dismiss dispersion streaks.
 */
final class DesktopHologramEffect {
    static final ResourceLocation HOLOGRAM_TEXTURE =
            new ResourceLocation(HerobrineCompanion.MODID, "textures/entity/hologram_screen.png");

    private DesktopHologramEffect() { }

    static void emitPanel(BufferBuilder buffer, DesktopPose pose, float alpha, float dismissProgress) {
        if (alpha <= 0.01F || dismissProgress >= 0.99F) return;

        float time = (float) pose.seconds();
        float sideSign = DesktopPropLayout.side(pose.facing());
        float cx = DesktopPropLayout.hologramX(pose.facing());
        float cy = DesktopPropLayout.hologramY(time);

        float halfW = 0.145F * (0.94F + 0.06F * Math.min(1F, alpha));
        float halfH = 0.095F;
        float skewX = sideSign * 0.022F;
        float perspY = 0.014F;

        // Perspective-tilted 3D corner coordinates in normalized [0..1] canvas space
        float x0 = cx - halfW - skewX, y0 = cy - halfH + (sideSign > 0 ? -perspY : perspY);
        float x1 = cx + halfW - skewX, y1 = cy - halfH + (sideSign > 0 ? perspY : -perspY);
        float x2 = cx + halfW + skewX, y2 = cy + halfH + (sideSign > 0 ? -perspY : perspY);
        float x3 = cx - halfW + skewX, y3 = cy + halfH + (sideSign > 0 ? perspY : -perspY);

        DesktopVfxQuad.poly4(buffer, x0, y0, x1, y1, x2, y2, x3, y3,
                1.0F, 1.0F, 1.0F, alpha * (1F - dismissProgress * 0.25F));
    }

    static void emitDismissStreaks(BufferBuilder buffer, DesktopPose pose, float dismissProgress, int seed) {
        if (dismissProgress <= 0.01F || dismissProgress >= 0.99F) return;

        float sideSign = DesktopPropLayout.side(pose.facing());
        float cx = DesktopPropLayout.hologramX(pose.facing());
        float cy = DesktopPropLayout.hologramY(pose.seconds());
        float fade = (float) Math.sin(dismissProgress * Math.PI);

        for (int i = 0; i < 18; i++) {
            int s = seed * 59 + i * 23;
            float rx = (hash01(s + 1) - 0.5F) * 0.24F;
            float ry = (hash01(s + 2) - 0.5F) * 0.16F;
            float travel = dismissProgress * (0.10F + hash01(s + 3) * 0.12F) * sideSign;
            float px = cx + rx + travel;
            float py = cy + ry - dismissProgress * 0.025F;
            if (px < 0.04F || px > 0.96F || py < 0.04F || py > 0.96F) continue;

            float w = 0.018F + hash01(s + 4) * 0.020F;
            float h = 0.005F + hash01(s + 5) * 0.004F;
            int color = (i % 2 == 0) ? 0x45B4FF : 0x9F47FF;
            DesktopVfxQuad.quad(buffer, px - w * 0.5F, py - h * 0.5F, w, h, color, fade * 0.88F);
        }
    }

    private static float hash01(int seed) {
        int x = seed ^ (seed << 13);
        x ^= (x >>> 17);
        x ^= (x << 5);
        return (x & 0xFFFF) / 65535.0F;
    }
}
