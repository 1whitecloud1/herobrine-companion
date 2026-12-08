package com.whitecloud233.herobrine_companion.client.desktop.render;

import com.whitecloud233.herobrine_companion.client.desktop.DesktopCrossingEdge;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopCrossingPath;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPetController;
import com.whitecloud233.herobrine_companion.client.gui.HeroTheme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class DesktopCrossingScreen extends Screen {
    public DesktopCrossingScreen() {
        super(Component.translatable("gui.herobrine_companion.desktop.crossing"));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var controller = DesktopPetController.get();
        float phase = controller.crossingPhase();
        var texture = controller.crossingTexture();
        boolean entering = "entering".equals(controller.statusKey());
        DesktopCrossingEdge edge = controller.crossingEdge();

        int size = texture != null
                ? Math.max(32, (int) Math.round(texture.size() / minecraft.getWindow().getGuiScale()))
                : 96;
        float anchorX = controller.screenAnchor() != null ? width * controller.screenAnchor().centerX() - size * .5F : width * .5F;
        float endX = switch (edge) {
            case RIGHT -> width + size * .05F;
            case LEFT -> -size * 1.05F;
            case TOP, BOTTOM -> Mth.clamp(anchorX, 0F, Math.max(0F, width - size));
        };
        float endY = switch (edge) {
            case RIGHT, LEFT -> height - size;
            case TOP -> -size * 1.05F;
            case BOTTOM -> height + size * .05F;
        };

        var portalAnchor = DesktopCrossingPath.layout(edge, .72F, width, height, size,
                endX, endY, controller.screenAnchor());
        int portalCenter = edge.horizontal()
                ? Mth.clamp(Math.round(portalAnchor.position().y() + portalAnchor.size() * .5F), 48, Math.max(52, height - 48))
                : Mth.clamp(Math.round(portalAnchor.position().x() + portalAnchor.size() * .5F), 56, Math.max(60, width - 56));
        float focus = 1.0F - Mth.clamp(Math.abs(phase - .70F) / .70F, 0.0F, 1.0F);
        float intensity = Mth.clamp(.38F + .62F * focus, .25F, 1.0F);

        renderDimensionalRiftBack(graphics, edge, portalCenter, size, intensity, entering);

        if (texture != null && phase <= .76F) {
            var path = DesktopCrossingPath.layout(edge, phase, width, height, size,
                    endX, endY, controller.screenAnchor());
            int x = Math.round(path.position().x());
            int y = Math.round(path.position().y());
            int displayedSize = Math.round(path.size());
            graphics.blit(texture.location(), x, y, displayedSize, displayedSize,
                    0, 0, texture.size(), texture.size(), texture.size(), texture.size());
        }

        renderDimensionalRiftFront(graphics, edge, portalCenter, size, intensity);
        renderTopStatusBanner(graphics, entering, intensity);
    }

    private void renderDimensionalRiftBack(GuiGraphics graphics, DesktopCrossingEdge edge, int center, int size,
                                           float intensity, boolean entering) {
        float cycle = (System.currentTimeMillis() % 1400L) / 1400.0F;
        int ambientAlpha = Math.round(54 * intensity);
        int midAlpha = Math.round(115 * intensity);
        int coreGlowAlpha = Math.round(165 * intensity);

        if (edge.horizontal()) {
            boolean right = edge == DesktopCrossingEdge.RIGHT;
            int halfSpan = Mth.clamp(Math.round(size * .64F * (.65F + .35F * intensity)), 28, Math.max(36, height / 3));
            int top = Math.max(36, center - halfSpan);
            int bottom = Math.min(height - 28, center + halfSpan);
            int coreHalf = Math.max(12, halfSpan / 2);
            int coreTop = Math.max(top, center - coreHalf);
            int coreBottom = Math.min(bottom, center + coreHalf);

            fillVerticalEdge(graphics, right, 44, top + 6, bottom - 6, withAlpha(ambientAlpha, HeroTheme.ACCENT));
            fillVerticalEdge(graphics, right, 24, top, bottom, withAlpha(midAlpha, HeroTheme.ACCENT_BRIGHT));
            fillVerticalEdge(graphics, right, 10, coreTop, coreBottom, withAlpha(coreGlowAlpha, HeroTheme.LABEL));

            for (int i = 0; i < 5; i++) {
                float t = (cycle + i * .2F) % 1.0F;
                float travel = entering ? (1.0F - t) : t;
                int barW = 10 + (i % 3) * 7;
                int dist = Math.round((1.0F - travel) * 48);
                int barX = right ? width - dist - barW : dist;
                int barY = top + Math.round(((i + .5F) / 5.0F) * Math.max(12, bottom - top));
                int alpha = (int) Math.round(Math.sin(t * Math.PI) * 190 * intensity);
                if (alpha > 8) {
                    graphics.fill(Math.max(0, barX), barY, Math.min(width, barX + barW), barY + 2,
                            withAlpha(alpha, (i & 1) == 0 ? HeroTheme.LABEL : HeroTheme.TEXT_BRIGHT));
                }
            }
        } else {
            boolean bottomEdge = edge == DesktopCrossingEdge.BOTTOM;
            int halfSpan = Mth.clamp(Math.round(size * .64F * (.65F + .35F * intensity)), 32, Math.max(40, width / 4));
            int left = Math.max(24, center - halfSpan);
            int right = Math.min(width - 24, center + halfSpan);
            int coreHalf = Math.max(14, halfSpan / 2);
            int coreLeft = Math.max(left, center - coreHalf);
            int coreRight = Math.min(right, center + coreHalf);

            fillHorizontalEdge(graphics, bottomEdge, 40, left + 6, right - 6, withAlpha(ambientAlpha, HeroTheme.ACCENT));
            fillHorizontalEdge(graphics, bottomEdge, 22, left, right, withAlpha(midAlpha, HeroTheme.ACCENT_BRIGHT));
            fillHorizontalEdge(graphics, bottomEdge, 9, coreLeft, coreRight, withAlpha(coreGlowAlpha, HeroTheme.LABEL));

            for (int i = 0; i < 5; i++) {
                float t = (cycle + i * .2F) % 1.0F;
                float travel = entering ? (1.0F - t) : t;
                int barH = 8 + (i % 3) * 6;
                int dist = Math.round((1.0F - travel) * 42);
                int barY = bottomEdge ? height - dist - barH : dist;
                int barX = left + Math.round(((i + .5F) / 5.0F) * Math.max(12, right - left));
                int alpha = (int) Math.round(Math.sin(t * Math.PI) * 190 * intensity);
                if (alpha > 8) {
                    graphics.fill(barX, Math.max(0, barY), barX + 2, Math.min(height, barY + barH),
                            withAlpha(alpha, (i & 1) == 0 ? HeroTheme.LABEL : HeroTheme.TEXT_BRIGHT));
                }
            }
        }
    }

    private void renderDimensionalRiftFront(GuiGraphics graphics, DesktopCrossingEdge edge, int center, int size, float intensity) {
        int coreAlpha = Math.round(230 * intensity);
        if (edge.horizontal()) {
            boolean right = edge == DesktopCrossingEdge.RIGHT;
            int halfSpan = Mth.clamp(Math.round(size * .64F * (.65F + .35F * intensity)), 28, Math.max(36, height / 3));
            int top = Math.max(36, center - halfSpan);
            int bottom = Math.min(height - 28, center + halfSpan);

            fillVerticalEdge(graphics, right, 5, top, bottom, withAlpha(coreAlpha, HeroTheme.ACCENT));
            graphics.fill(right ? width - 3 : 1, top + 4, right ? width - 1 : 3, bottom - 4, withAlpha(255, HeroTheme.LABEL));
            if (intensity > .68F) {
                int hotHalf = Math.max(10, (bottom - top) / 4);
                fillVerticalEdge(graphics, right, 2, center - hotHalf, center + hotHalf, HeroTheme.TEXT_BRIGHT);
            }

            int bracketWidth = 20;
            int bx0 = right ? width - bracketWidth : 0;
            int bx1 = right ? width : bracketWidth;
            int innerX0 = right ? bx0 : bx1 - 2;
            int innerX1 = innerX0 + 2;
            graphics.fill(bx0, top, bx1, top + 2, HeroTheme.LABEL);
            graphics.fill(innerX0, top, innerX1, top + 8, HeroTheme.LABEL);
            graphics.fill(bx0, bottom - 2, bx1, bottom, HeroTheme.LABEL);
            graphics.fill(innerX0, bottom - 8, innerX1, bottom, HeroTheme.LABEL);
            int dotX = right ? width - 14 : 10;
            graphics.fill(dotX, center - 2, dotX + 4, center + 2, HeroTheme.GOOD);
        } else {
            boolean bottomEdge = edge == DesktopCrossingEdge.BOTTOM;
            int halfSpan = Mth.clamp(Math.round(size * .64F * (.65F + .35F * intensity)), 32, Math.max(40, width / 4));
            int left = Math.max(24, center - halfSpan);
            int right = Math.min(width - 24, center + halfSpan);

            fillHorizontalEdge(graphics, bottomEdge, 5, left, right, withAlpha(coreAlpha, HeroTheme.ACCENT));
            graphics.fill(left + 4, bottomEdge ? height - 3 : 1, right - 4, bottomEdge ? height - 1 : 3, withAlpha(255, HeroTheme.LABEL));
            if (intensity > .68F) {
                int hotHalf = Math.max(12, (right - left) / 4);
                fillHorizontalEdge(graphics, bottomEdge, 2, center - hotHalf, center + hotHalf, HeroTheme.TEXT_BRIGHT);
            }

            int bracketDepth = 20;
            int by0 = bottomEdge ? height - bracketDepth : 0;
            int by1 = bottomEdge ? height : bracketDepth;
            int innerY0 = bottomEdge ? by0 : by1 - 2;
            int innerY1 = innerY0 + 2;
            graphics.fill(left, by0, left + 2, by1, HeroTheme.LABEL);
            graphics.fill(left, innerY0, left + 8, innerY1, HeroTheme.LABEL);
            graphics.fill(right - 2, by0, right, by1, HeroTheme.LABEL);
            graphics.fill(right - 8, innerY0, right, innerY1, HeroTheme.LABEL);
            int dotY = bottomEdge ? height - 14 : 10;
            graphics.fill(center - 2, dotY, center + 2, dotY + 4, HeroTheme.GOOD);
        }
    }

    private void fillVerticalEdge(GuiGraphics graphics, boolean right, int thickness, int y0, int y1, int color) {
        if (y1 <= y0) return;
        int x0 = right ? width - thickness : 0;
        int x1 = right ? width : thickness;
        graphics.fill(x0, y0, x1, y1, color);
    }

    private void fillHorizontalEdge(GuiGraphics graphics, boolean bottom, int thickness, int x0, int x1, int color) {
        if (x1 <= x0) return;
        int y0 = bottom ? height - thickness : 0;
        int y1 = bottom ? height : thickness;
        graphics.fill(x0, y0, x1, y1, color);
    }

    private void renderTopStatusBanner(GuiGraphics graphics, boolean entering, float intensity) {
        Component statusText = Component.translatable(entering
                ? "gui.herobrine_companion.desktop.crossing.entering"
                : "gui.herobrine_companion.desktop.crossing.exiting");
        int textWidth = font.width(statusText);
        int bannerW = Math.min(Math.max(160, width - 24), Math.max(200, textWidth + 36));
        int bannerH = 22;
        int bannerX = (width - bannerW) / 2;
        int bannerY = 12;

        HeroTheme.plainPanel(graphics, bannerX, bannerY, bannerW, bannerH, HeroTheme.BG_MAIN_TRANSLUCENT);
        graphics.fill(bannerX + 1, bannerY + 1, bannerX + 4, bannerY + bannerH - 1, HeroTheme.ACCENT);
        graphics.fill(bannerX + 1, bannerY + 1, Math.min(bannerX + bannerW - 1, bannerX + 54), bannerY + 2, HeroTheme.LABEL);

        int dotColor = entering ? HeroTheme.GOOD : HeroTheme.LABEL;
        if (intensity > .75F || (System.currentTimeMillis() / 350L) % 2L == 0L) {
            graphics.fill(bannerX + 10, bannerY + 9, bannerX + 14, bannerY + 13, dotColor);
        }
        graphics.drawString(font, statusText, bannerX + 20, bannerY + (bannerH - font.lineHeight) / 2,
                HeroTheme.TEXT_BRIGHT, false);
    }

    private static int withAlpha(int alpha, int rgb) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
