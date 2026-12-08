package com.whitecloud233.modid.herobrine_companion.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Scrollable Neo-Constructivist sunken telemetry/info card shared across companion sub-screens.
 */
final class CompanionScrollCard {
    record Segment(Component text, int color, boolean dividerBefore) {
        Segment(Component text, int color) {
            this(text, color, false);
        }
    }

    private record RenderedLine(FormattedCharSequence sequence, int color, int y) { }

    private int x;
    private int y;
    private int width;
    private int height;
    private int scroll;
    private int maxScroll;
    private boolean dragging;
    private int dragGrabOffset;

    void setBounds(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = Math.max(24, width);
        this.height = Math.max(12, height);
    }

    void resetScroll() {
        this.scroll = 0;
        this.dragging = false;
    }

    int x() { return x; }
    int y() { return y; }
    int width() { return width; }
    int height() { return height; }

    void renderText(GuiGraphics graphics, Font font, int mouseX, int mouseY, int accentColor, List<Segment> segments) {
        HeroTheme.sunken(graphics, x, y, width, height);
        graphics.renderOutline(x, y, width, height, HeroTheme.BORDER);
        graphics.fill(x + 1, y + 1, x + 3, y + height - 1, accentColor);

        int padX = 7;
        int padY = 5;
        int reserveScroll = HeroScrollbar.DEFAULT_WIDTH + 4;
        int textWidth = Math.max(24, width - padX * 2 - reserveScroll);
        int viewportHeight = Math.max(8, height - padY * 2);

        List<RenderedLine> lines = new ArrayList<>();
        List<Integer> dividers = new ArrayList<>();
        int cursorY = 0;
        int lineStep = font.lineHeight + 2;
        for (Segment segment : segments) {
            if (segment.text() == null || segment.text().getString().isEmpty()) continue;
            if (segment.dividerBefore() && cursorY > 0) {
                cursorY += 3;
                dividers.add(cursorY);
                cursorY += 5;
            }
            for (FormattedCharSequence line : font.split(segment.text(), textWidth)) {
                lines.add(new RenderedLine(line, segment.color(), cursorY));
                cursorY += lineStep;
            }
        }

        int totalHeight = Math.max(0, cursorY - 2);
        maxScroll = Math.max(0, totalHeight - viewportHeight);
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        int clipLeft = x + 4;
        int clipTop = y + padY;
        int clipRight = x + width - reserveScroll - 1;
        int clipBottom = Math.max(clipTop + 1, y + height - padY);
        for (int dividerY : dividers) {
            int drawY = clipTop + dividerY - scroll;
            if (drawY >= clipTop && drawY < clipBottom) {
                HeroTheme.divider(graphics, clipLeft + 2, Math.max(clipLeft + 4, clipRight - 2), drawY);
            }
        }
        for (RenderedLine line : lines) {
            int drawY = clipTop + line.y() - scroll;
            if (drawY >= clipTop - 1 && drawY + font.lineHeight <= clipBottom + 1) {
                graphics.drawString(font, line.sequence(), x + padX, drawY, line.color(), false);
            }
        }

        HeroScrollbar bar = scrollbar();
        if (bar.isActive()) {
            bar.render(graphics, dragging, bar.isOverThumb(mouseX, mouseY));
        }
    }

    boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (maxScroll <= 0) return false;
        if (mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height) return false;
        scroll = Math.max(0, Math.min(maxScroll, scroll - (int) Math.round(delta * 18)));
        return true;
    }

    boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        HeroScrollbar bar = scrollbar();
        if (!bar.isOverTrack(mouseX, mouseY)) return false;
        dragging = true;
        if (bar.isOverThumb(mouseX, mouseY)) {
            dragGrabOffset = (int) Math.round(mouseY - bar.thumbY());
        } else {
            dragGrabOffset = bar.thumbHeight() / 2;
            scroll = bar.scrollOffsetForThumbTop(mouseY - dragGrabOffset);
        }
        return true;
    }

    boolean mouseDragged(double mouseY, int button) {
        if (!dragging || button != 0) return false;
        scroll = scrollbar().scrollOffsetForThumbTop(mouseY - dragGrabOffset);
        return true;
    }

    void mouseReleased(int button) {
        if (button == 0) dragging = false;
    }

    private HeroScrollbar scrollbar() {
        return HeroScrollbar.of(x + width - HeroScrollbar.DEFAULT_WIDTH - 3, y + 4, Math.max(8, height - 8), maxScroll, scroll);
    }
}
