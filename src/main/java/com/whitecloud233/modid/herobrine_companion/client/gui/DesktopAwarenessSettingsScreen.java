package com.whitecloud233.modid.herobrine_companion.client.gui;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopAwarenessSettings;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy;
import com.whitecloud233.modid.herobrine_companion.client.service.DesktopModelDestination;
import com.whitecloud233.modid.herobrine_companion.config.ThemedEditBox;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public final class DesktopAwarenessSettingsScreen extends HeroPanelScreen {
    private static final String PREFIX = "gui.herobrine_companion.desktop.awareness.";
    private final Screen parent;
    private HeroTheme.Frame frame;
    private ThemedEditBox exclusions;
    private final CompanionScrollCard notes = new CompanionScrollCard();
    private int exclusionLabelY;

    public DesktopAwarenessSettingsScreen(Screen parent) {
        super(Component.translatable(PREFIX + "settings"));
        this.parent = parent;
    }

    @Override protected void init() {
        frame = panelFrame(440, 320, 340, 224);
        int x = frame.contentLeft(), y = frame.contentTop(), w = frame.contentWidth();
        var options = DesktopAwarenessSettings.policy().snapshot().options();
        var enabled = HeroTheme.button(x, y, w, 20, Component.translatable(PREFIX + (options.enabled() ? "enabled" : "disabled")), button -> {
            if (DesktopAwarenessSettings.policy().snapshot().enabled()) {
                DesktopAwarenessSettings.save(DesktopAwarenessSettings.policy().snapshot().options().withEnabled(false));
                rebuildWidgets();
            } else minecraft.setScreen(new DesktopAwarenessConsentScreen(this, this::rebuildWidgets));
        });
        enabled.setSelected(options.enabled());
        addRenderableWidget(enabled);
        y += 24;
        var titles = HeroTheme.button(x, y, w, 18, Component.translatable(PREFIX + "titles_disabled"), button -> { });
        titles.active = false;
        addRenderableWidget(titles);
        y += 22;
        addRenderableWidget(HeroTheme.button(x, y, w, 20,
                Component.translatable(PREFIX + "mode." + options.companionship().name().toLowerCase(java.util.Locale.ROOT)), button -> {
                    var current = DesktopAwarenessSettings.policy().snapshot().options();
                    DesktopAwarenessSettings.save(current.withCompanionship(current.companionship().next()));
                    rebuildWidgets();
                }));
        y += 26;
        exclusionLabelY = y;
        y += 12;
        String prior = exclusions == null ? String.join(", ", options.excludedApps().stream().sorted().toList()) : exclusions.getValue();
        exclusions = addRenderableWidget(new ThemedEditBox(font, x, y, w - 74, 20, Component.translatable(PREFIX + "exclude")));
        exclusions.setMaxLength(4096);
        exclusions.setValue(prior);
        addRenderableWidget(HeroTheme.button(x + w - 68, y, 68, 20, Component.translatable(PREFIX + "save"), button -> {
            Set<String> excluded = Arrays.stream(exclusions.getValue().split("[,，;；\\n]"))
                    .map(String::strip).filter(value -> !value.isEmpty()).collect(Collectors.toSet());
            DesktopAwarenessSettings.save(DesktopAwarenessSettings.policy().snapshot().options().withExclusions(excluded));
        }));
        y += 26;
        notes.setBounds(x, y, w, Math.max(24, frame.contentBottom() - y));
        addRenderableWidget(HeroTheme.button(frame.left() + frame.width() - 98, frame.footerButtonY(), 92, 16,
                Component.translatable("gui.back"), button -> onClose()));
    }

    @Override public void renderBackground(GuiGraphics graphics) { HeroTheme.dimOverlay(graphics, width, height); }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        HeroTheme.panel(graphics, font, frame, title);
        graphics.drawString(font, Component.translatable(PREFIX + "exclude"), frame.contentLeft(), exclusionLabelY, HeroTheme.LABEL, false);
        notes.renderText(graphics, font, mouseX, mouseY, HeroTheme.GOOD, java.util.List.of(
                new CompanionScrollCard.Segment(Component.translatable(PREFIX + "destination", DesktopModelDestination.describe()), HeroTheme.INFO, false),
                new CompanionScrollCard.Segment(Component.translatable(PREFIX + "settings_note"), HeroTheme.VALUE, true)));
        super.render(graphics, mouseX, mouseY, partial);
    }

    @Override public boolean mouseScrolled(double x, double y, double delta) { return notes.mouseScrolled(x, y, delta) || super.mouseScrolled(x, y, delta); }
    @Override public boolean mouseClicked(double x, double y, int button) { return notes.mouseClicked(x, y, button) || super.mouseClicked(x, y, button); }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return notes.mouseDragged(y, button) || super.mouseDragged(x, y, button, dx, dy); }
    @Override public boolean mouseReleased(double x, double y, int button) { notes.mouseReleased(button); return super.mouseReleased(x, y, button); }
    @Override public void onClose() { returnToPrevious(parent); }
}
