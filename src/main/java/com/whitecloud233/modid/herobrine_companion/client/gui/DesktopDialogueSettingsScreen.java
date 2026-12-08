package com.whitecloud233.modid.herobrine_companion.client.gui;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopAwarenessSettings;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopDialogueSettings;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialoguePreferences;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** Edits dialogue preferences without enabling or expanding application awareness. */
public final class DesktopDialogueSettingsScreen extends HeroPanelScreen {
    private static final String PREFIX = "gui.herobrine_companion.desktop.dialogue.";
    private final Screen parent;
    private final CompanionScrollCard notes = new CompanionScrollCard();
    private HeroTheme.Frame frame;

    public DesktopDialogueSettingsScreen(Screen parent) {
        super(Component.translatable(PREFIX + "settings"));
        this.parent = parent;
    }

    @Override protected void init() {
        frame = panelFrame(420, 300, 320, 224);
        int x = frame.contentLeft(), y = frame.contentTop(), w = frame.contentWidth(), col = (w - 6) / 2;
        var options = DesktopAwarenessSettings.policy().snapshot().options();
        addRenderableWidget(HeroTheme.button(x, y, w, 20, Component.translatable(
                "gui.herobrine_companion.desktop.awareness.mode." + options.companionship().name().toLowerCase(Locale.ROOT)), button -> {
            var current = DesktopAwarenessSettings.policy().snapshot().options();
            DesktopAwarenessSettings.save(current.withCompanionship(current.companionship().next()));
            rebuildWidgets();
        }));
        y += 26;
        var preferences = DesktopDialogueSettings.get();
        var categories = DesktopDialoguePreferences.Category.values();
        for (int i = 0; i < categories.length; i++) {
            var category = categories[i];
            boolean enabled = preferences.topics().contains(category);
            var toggle = HeroTheme.button(x + i % 2 * (col + 6), y + i / 2 * 24, col, 20,
                    Component.translatable(PREFIX + "topic." + category.name().toLowerCase(Locale.ROOT), state(enabled)), button -> {
                DesktopDialogueSettings.save(DesktopDialogueSettings.get().toggle(category));
                rebuildWidgets();
            });
            toggle.setSelected(enabled);
            addRenderableWidget(toggle);
        }
        y += ((categories.length + 1) / 2) * 24;
        var speech = HeroTheme.button(x, y, w, 20, Component.translatable(PREFIX + "speech", state(preferences.speech())), button -> {
            var current = DesktopDialogueSettings.get();
            DesktopDialogueSettings.save(current.withSpeech(!current.speech()));
            rebuildWidgets();
        });
        speech.setSelected(preferences.speech());
        addRenderableWidget(speech);
        y += 26;
        notes.setBounds(x, y, w, Math.max(24, frame.contentBottom() - y));
        addRenderableWidget(HeroTheme.button(frame.left() + frame.width() - 98, frame.footerButtonY(), 92, 16,
                Component.translatable("gui.back"), button -> onClose()));
    }

    private static Component state(boolean enabled) {
        return Component.translatable("gui.herobrine_companion.companion.state_" + (enabled ? "on" : "off"));
    }
    @Override public void renderBackground(GuiGraphics graphics) { HeroTheme.dimOverlay(graphics, width, height); }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        HeroTheme.panel(graphics, font, frame, title);
        notes.renderText(graphics, font, mouseX, mouseY, HeroTheme.GOOD, List.of(new CompanionScrollCard.Segment(
                Component.translatable(PREFIX + "preferences_hint"), HeroTheme.VALUE, true)));
        super.render(graphics, mouseX, mouseY, partial);
    }
    @Override public boolean mouseScrolled(double x, double y, double delta) { return notes.mouseScrolled(x, y, delta) || super.mouseScrolled(x, y, delta); }
    @Override public boolean mouseClicked(double x, double y, int button) { return notes.mouseClicked(x, y, button) || super.mouseClicked(x, y, button); }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return notes.mouseDragged(y, button) || super.mouseDragged(x, y, button, dx, dy); }
    @Override public boolean mouseReleased(double x, double y, int button) { notes.mouseReleased(button); return super.mouseReleased(x, y, button); }
    @Override public void onClose() { returnToPrevious(parent); }
}
