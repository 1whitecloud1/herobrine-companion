package com.whitecloud233.herobrine_companion.client.gui;

import com.whitecloud233.herobrine_companion.client.desktop.DesktopAwarenessSettings;
import com.whitecloud233.herobrine_companion.client.service.DesktopModelDestination;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class DesktopAwarenessConsentScreen extends HeroConfirmScreen {
    private static final String PREFIX = "gui.herobrine_companion.desktop.awareness.";
    private final String destination;
    private final CompanionScrollCard description = new CompanionScrollCard();
    private int mouseX;
    private int mouseY;

    public DesktopAwarenessConsentScreen(Screen parent, Runnable continuation) {
        super(Component.translatable(PREFIX + "consent_title"), parent, approved -> {
            DesktopAwarenessSettings.save(DesktopAwarenessSettings.policy().snapshot().options().withEnabled(approved));
            continuation.run();
        });
        destination = DesktopModelDestination.describe();
    }

    @Override protected int[] panelSize() { return new int[]{440, 300, 238, 190}; }
    @Override protected Component approveLabel() { return Component.translatable(PREFIX + "consent_enable"); }
    @Override protected Component cancelLabel() { return Component.translatable(PREFIX + "consent_skip"); }
    @Override protected int contentBottomMargin() { return 42; }

    @Override protected void renderContent(GuiGraphics graphics, int left, int top, int width) {
        description.setBounds(left, top, width, Math.max(28, panel().top() + panel().height() - contentBottomMargin() - top));
        description.renderText(graphics, font, mouseX, mouseY, HeroTheme.INFO, java.util.List.of(
                new CompanionScrollCard.Segment(Component.translatable(PREFIX + "consent_body", destination), HeroTheme.TEXT, false)));
    }

    @Override public void renderBackground(GuiGraphics graphics, int x, int y, float partial) { }

    @Override public void render(GuiGraphics graphics, int x, int y, float partial) {
        mouseX = x; mouseY = y;
        HeroTheme.dimOverlay(graphics, width, height);
        super.render(graphics, x, y, partial);
    }
    @Override public boolean mouseScrolled(double x, double y, double horizontal, double delta) { return description.mouseScrolled(x, y, delta) || super.mouseScrolled(x, y, horizontal, delta); }
    @Override public boolean mouseClicked(double x, double y, int button) { return description.mouseClicked(x, y, button) || super.mouseClicked(x, y, button); }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return description.mouseDragged(y, button) || super.mouseDragged(x, y, button, dx, dy); }
    @Override public boolean mouseReleased(double x, double y, int button) { description.mouseReleased(button); return super.mouseReleased(x, y, button); }
}
