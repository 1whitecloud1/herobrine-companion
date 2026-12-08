package com.whitecloud233.modid.herobrine_companion.client.gui;

import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionContext;
import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionPreferences;
import com.whitecloud233.modid.herobrine_companion.client.companion.PlaytimeTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class CompanionSettingsScreen extends HeroPanelScreen {
    private static final String PREFIX = "gui.herobrine_companion.companion.";
    private final Screen parent;
    private HeroTheme.Frame frame;
    private final CompanionScrollCard statsCard = new CompanionScrollCard();
    private int runtimeHeaderY;
    private int metricsHeaderY;

    public CompanionSettingsScreen(Screen parent) {
        super(Component.translatable(PREFIX + "title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        frame = panelFrame(410, 310, 320, 224);
        boolean compact = frame.contentHeight() < 185;
        int left = frame.contentLeft();
        int contentWidth = frame.contentWidth();
        int colGap = 6;
        int colWidth = (contentWidth - colGap) / 2;
        int rightX = left + colWidth + colGap;
        int rowHeight = compact ? 18 : 20;
        int rowStep = rowHeight + (compact ? 2 : 4);

        var current = CompanionPreferences.get();
        int y = frame.contentTop();
        runtimeHeaderY = y;
        y += compact ? 13 : 14;

        addToggle("track", left, y, colWidth, rowHeight, current.trackTime(), () -> update(0));
        addToggle("greeting", rightX, y, colWidth, rowHeight, current.greeting(), () -> update(1));
        y += rowStep;

        addToggle("interval", left, y, colWidth, rowHeight, current.noticeMinutes() > 0, () -> update(2));
        addToggle("ai_notices", rightX, y, colWidth, rowHeight, current.aiNotices(), () -> {
            if (CompanionPreferences.get().aiNotices()) {
                update(3);
            } else {
                minecraft.setScreen(HeroConfirmScreen.simple(
                        title, Component.translatable(PREFIX + "ai_warning"), this,
                        yes -> {
                            if (yes) update(3);
                        }));
            }
        });
        y += rowStep;

        addToggle("clock", left, y, colWidth, rowHeight, current.realClock(), () -> update(4));
        addToggle("mods", rightX, y, colWidth, rowHeight, current.installedMods(), () -> update(5));
        y += rowHeight + (compact ? 4 : 6);

        addRenderableWidget(HeroTheme.button(left, y, colWidth, rowHeight,
                Component.translatable(PREFIX + "access_title"),
                button -> minecraft.setScreen(new CompanionAccessScreen(this))));
        var dialogueOptions = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopAwarenessSettings.policy().snapshot().options();
        addRenderableWidget(HeroTheme.button(rightX, y, colWidth, rowHeight,
                Component.translatable("gui.herobrine_companion.desktop.awareness.mode." + dialogueOptions.companionship().name().toLowerCase(java.util.Locale.ROOT)),
                button -> {
                    var policy = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopAwarenessSettings.policy();
                    var value = policy.snapshot().options();
                    com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopAwarenessSettings.save(value.withCompanionship(value.companionship().next()));
                    rebuildWidgets();
                }, Tooltip.create(Component.translatable("gui.herobrine_companion.desktop.dialogue.settings_hint"))));
        y += rowStep;
        addRenderableWidget(HeroTheme.button(left, y, colWidth, rowHeight,
                Component.translatable("gui.herobrine_companion.desktop.awareness.settings"),
                button -> minecraft.setScreen(new DesktopAwarenessSettingsScreen(this))));
        addRenderableWidget(HeroTheme.button(rightX, y, colWidth, rowHeight,
                Component.translatable("gui.herobrine_companion.desktop.dialogue.settings"),
                button -> minecraft.setScreen(new DesktopDialogueSettingsScreen(this))));
        y += rowHeight + (compact ? 5 : 7);

        metricsHeaderY = y;
        y += compact ? 13 : 14;
        statsCard.setBounds(left, y, contentWidth, Math.max(24, frame.contentBottom() - y));

        int backWidth = 92;
        addRenderableWidget(HeroTheme.button(frame.left() + frame.width() - backWidth - 6, frame.footerButtonY(),
                backWidth, 16, Component.translatable("gui.back"), button -> onClose()));
    }

    private void addToggle(String key, int x, int y, int width, int height, boolean activeState, Runnable action) {
        HeroTheme.HeroButton button = HeroTheme.button(x, y, width, height, label(key), pressed -> {
            action.run();
            pressed.setMessage(label(key));
        }, Tooltip.create(Component.translatable(PREFIX + (key.equals("ai_notices") ? "ai_warning" : "time_warning"))));
        button.setSelected(activeState);
        addRenderableWidget(button);
    }

    private Component label(String key) {
        var value = CompanionPreferences.get();
        Object state = switch (key) {
            case "track" -> toggleState(value.trackTime());
            case "greeting" -> toggleState(value.greeting());
            case "interval" -> value.noticeMinutes();
            case "ai_notices" -> toggleState(value.aiNotices());
            case "clock" -> toggleState(value.realClock());
            default -> toggleState(value.installedMods());
        };
        return Component.translatable(PREFIX + key, state);
    }

    private static Component toggleState(boolean enabled) {
        return Component.translatable(PREFIX + (enabled ? "state_on" : "state_off"));
    }

    private void update(int field) {
        var v = CompanionPreferences.get();
        int interval = v.noticeMinutes() == 0 ? 15 : v.noticeMinutes() < 30 ? 30 : v.noticeMinutes() < 60 ? 60 : 0;
        CompanionPreferences.save(new CompanionPreferences.Options(
                field == 0 ? !v.trackTime() : v.trackTime(),
                field == 1 ? !v.greeting() : v.greeting(),
                field == 2 ? interval : v.noticeMinutes(),
                field == 3 ? !v.aiNotices() : v.aiNotices(),
                field == 4 ? !v.realClock() : v.realClock(),
                field == 5 ? !v.installedMods() : v.installedMods()));
        rebuildWidgets();
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        HeroTheme.dimOverlay(graphics, width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        HeroTheme.panel(graphics, font, frame, title);

        int left = frame.contentLeft();
        int contentWidth = frame.contentWidth();
        HeroTheme.sectionHeader(graphics, font, left, runtimeHeaderY, contentWidth,
                Component.translatable(PREFIX + "section.runtime"));
        HeroTheme.sectionHeader(graphics, font, left, metricsHeaderY, contentWidth,
                Component.translatable(PREFIX + "section.metrics"));

        var time = PlaytimeTracker.get().snapshot();
        Component stats = Component.translatable(PREFIX + "stats",
                CompanionContext.duration(time.totalMillis()),
                CompanionContext.duration(time.sessionMillis()),
                time.offlineKnown() ? CompanionContext.duration(time.previousOfflineMillis()) : "—");
        statsCard.renderText(graphics, font, mouseX, mouseY, HeroTheme.GOOD, List.of(
                new CompanionScrollCard.Segment(stats, HeroTheme.INFO, false),
                new CompanionScrollCard.Segment(Component.translatable(PREFIX + "time_warning"), HeroTheme.VALUE, true)));

        super.render(graphics, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return statsCard.mouseScrolled(mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return statsCard.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return statsCard.mouseDragged(mouseY, button) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        statsCard.mouseReleased(button);
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        returnToPrevious(parent);
    }
}
