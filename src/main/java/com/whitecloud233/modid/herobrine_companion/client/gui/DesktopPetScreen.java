package com.whitecloud233.modid.herobrine_companion.client.gui;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetOptions;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

public final class DesktopPetScreen extends HeroPanelScreen {
    private static final String PREFIX = "gui.herobrine_companion.desktop.";
    private final Screen parent;
    private final int entityId;
    private HeroTheme.Frame frame;
    private int statusY;
    private int statusHeight;
    private int controlsHeaderY;
    private int displayHeaderY;
    private HeroTheme.HeroButton toggle;
    private HeroTheme.HeroButton chat;
    private HeroTheme.HeroButton recover;
    private HeroTheme.HeroButton size;
    private HeroTheme.HeroButton fps;
    private HeroTheme.HeroButton sound;
    private HeroTheme.HeroButton cursorNudge;
    private HeroTheme.HeroButton clickThrough;

    public DesktopPetScreen(Screen parent, int entityId) {
        super(Component.translatable(PREFIX + "title"));
        this.parent = parent;
        this.entityId = entityId;
    }

    @Override
    protected void init() {
        frame = panelFrame(384, 292, 280, 224);
        int left = frame.contentLeft();
        int contentWidth = frame.contentWidth();
        int colGap = 6;
        int colWidth = (contentWidth - colGap) / 2;
        int rightX = left + colWidth + colGap;
        boolean compact = frame.contentHeight() < 216;
        int rowHeight = compact ? 16 : 20;
        int rowStep = rowHeight + (compact ? 2 : 4);

        int y = frame.contentTop();
        y += 14; // Section 1: Boundary State header
        statusY = y;
        statusHeight = compact ? 28 : 48;
        y += statusHeight + (compact ? 2 : 8);

        controlsHeaderY = y;
        y += 14; // Section 2: Session controls header

        DesktopPetController controller = DesktopPetController.get();
        toggle = addRenderableWidget(HeroTheme.button(left, y, colWidth, rowHeight, Component.empty(), button -> {
            if (controller.active()) controller.requestReturn();
            else controller.start(entityId);
            refresh();
        }, Tooltip.create(Component.translatable(PREFIX + "tooltip"))));
        chat = addRenderableWidget(HeroTheme.button(rightX, y, colWidth, rowHeight, Component.translatable(PREFIX + "chat"),
                button -> controller.openChat()));
        y += rowStep;

        recover = addRenderableWidget(HeroTheme.button(left, y, contentWidth, rowHeight, Component.translatable(PREFIX + "recover"),
                button -> controller.recoverPosition(), Tooltip.create(Component.translatable(PREFIX + "movement_hint"))));
        y += rowStep + (compact ? 0 : 4);

        displayHeaderY = y;
        y += 14; // Section 3: Display Settings header
        size = addRenderableWidget(HeroTheme.button(left, y, colWidth, rowHeight, sizeLabel(), button -> {
            DesktopPetSettings.save(DesktopPetSettings.get().nextSize());
            button.setMessage(sizeLabel());
        }));
        fps = addRenderableWidget(HeroTheme.button(rightX, y, colWidth, rowHeight, fpsLabel(), button -> {
            DesktopPetOptions current = DesktopPetSettings.get();
            int nextFps = current.framesPerSecond() < 15 ? 15 : current.framesPerSecond() < 30 ? 30 : 10;
            DesktopPetSettings.save(current.withFramesPerSecond(nextFps));
            button.setMessage(fpsLabel());
        }));
        y += rowStep;
        sound = addRenderableWidget(HeroTheme.button(left, y, contentWidth, rowHeight, soundLabel(), button -> {
            boolean next = !DesktopPetSettings.get().soundEnabled();
            controller.setSoundEnabled(next);
            refresh();
        }));

        y += rowStep;
        cursorNudge = addRenderableWidget(HeroTheme.button(left, y, colWidth, rowHeight, Component.empty(),
                button -> controller.syncAllowCursorNudge(!DesktopPetSettings.get().allowCursorNudge()),
                Tooltip.create(Component.translatable(PREFIX + "cursor_nudge.tooltip"))));

        clickThrough = addRenderableWidget(HeroTheme.button(rightX, y, colWidth, rowHeight, Component.empty(),
                button -> controller.syncClickThrough(!DesktopPetSettings.get().clickThrough()),
                Tooltip.create(Component.translatable(PREFIX + "click_through.tooltip"))));

        int footerY = frame.footerButtonY();
        int doneWidth = 88;
        Component companionTitle = Component.translatable("gui.herobrine_companion.companion.title");
        int maxCompanionWidth = Math.max(96, frame.width() - doneWidth - 20);
        int companionWidth = Math.min(maxCompanionWidth, Math.max(116, font.width(companionTitle) + 18));
        Component companionLabel = Component.literal(HeroTheme.clip(font, companionTitle.getString(), companionWidth - 14));
        addRenderableWidget(HeroTheme.button(frame.left() + 6, footerY, companionWidth, 16,
                companionLabel,
                button -> minecraft.setScreen(new CompanionSettingsScreen(this))));
        addRenderableWidget(HeroTheme.button(frame.left() + frame.width() - doneWidth - 6, footerY, doneWidth, 16,
                Component.translatable("gui.done"), button -> onClose()));

        refresh();
    }

    private void refresh() {
        DesktopPetController controller = DesktopPetController.get();
        toggle.setMessage(Component.translatable(PREFIX + (controller.active() ? "stop" : "start")));
        toggle.active = controller.active() || DesktopPetController.supported();
        toggle.setSelected(controller.away());
        chat.active = controller.away();
        recover.active = controller.away();
        size.active = fps.active = !controller.active() || controller.away();
        size.setMessage(sizeLabel());
        fps.setMessage(fpsLabel());
        boolean through = DesktopPetSettings.get().clickThrough();
        clickThrough.setMessage(optionLabel("click_through_state", through));
        clickThrough.setSelected(through);
        boolean nudge = DesktopPetSettings.get().allowCursorNudge();
        cursorNudge.setMessage(optionLabel("cursor_nudge", nudge));
        cursorNudge.setSelected(nudge);
        if (sound != null) {
            sound.setMessage(soundLabel());
            sound.setSelected(DesktopPetSettings.get().soundEnabled());
        }
    }

    private Component soundLabel() {
        boolean on = DesktopPetSettings.get().soundEnabled();
        return optionLabel("sound_state", on);
    }

    private Component optionLabel(String key, boolean on) {
        return Component.translatable(PREFIX + key,
                Component.translatable(PREFIX + (on ? "sound.on" : "sound.off")));
    }

    private Component sizeLabel() {
        return Component.translatable(PREFIX + "size", DesktopPetSettings.get().size());
    }

    private Component fpsLabel() {
        return Component.translatable(PREFIX + "fps", DesktopPetSettings.get().framesPerSecond());
    }

    @Override
    public void tick() {
        refresh();
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        HeroTheme.dimOverlay(graphics, width, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        HeroTheme.panel(graphics, font, frame, title);
        renderHeaderBadge(graphics);

        int left = frame.contentLeft();
        int contentWidth = frame.contentWidth();
        HeroTheme.sectionHeader(graphics, font, left, frame.contentTop(), contentWidth,
                Component.translatable(PREFIX + "section.status"));
        renderStatusCard(graphics, left, contentWidth);

        HeroTheme.sectionHeader(graphics, font, left, controlsHeaderY, contentWidth,
                Component.translatable(PREFIX + "section.controls"));
        HeroTheme.sectionHeader(graphics, font, left, displayHeaderY, contentWidth,
                Component.translatable(PREFIX + "section.display"));

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderHeaderBadge(GuiGraphics graphics) {
        DesktopPetController controller = DesktopPetController.get();
        String badgeKey;
        int color;
        if (!DesktopPetController.supported()) {
            badgeKey = "unsupported";
            color = HeroTheme.WARN;
        } else if (controller.away()) {
            badgeKey = "live";
            color = HeroTheme.GOOD;
        } else if (controller.active()) {
            badgeKey = "crossing";
            color = HeroTheme.CAUTION;
        } else {
            badgeKey = "standby";
            color = HeroTheme.VALUE;
        }
        Component badge = Component.translatable(PREFIX + "badge." + badgeKey);
        int textX = frame.left() + frame.width() - 12 - font.width(badge);
        int dotX = textX - 7;
        int dotY = frame.top() + 11;
        graphics.fill(dotX, dotY, dotX + 4, dotY + 4, color);
        graphics.drawString(font, badge, textX, frame.top() + 9, color, false);
    }

    private void renderStatusCard(GuiGraphics graphics, int left, int contentWidth) {
        HeroTheme.sunken(graphics, left, statusY, contentWidth, statusHeight);
        graphics.renderOutline(left, statusY, contentWidth, statusHeight, HeroTheme.BORDER);

        DesktopPetController controller = DesktopPetController.get();
        String status = DesktopPetController.supported() ? controller.statusKey() : "unsupported";
        int indicatorColor = !DesktopPetController.supported() ? HeroTheme.WARN
                : (controller.away() ? HeroTheme.GOOD : (controller.active() ? HeroTheme.CAUTION : HeroTheme.ACCENT));
        graphics.fill(left + 1, statusY + 1, left + 4, statusY + statusHeight - 1, indicatorColor);

        Component statusText = Component.translatable("message.herobrine_companion.desktop." + status);
        int innerX = left + 8;
        int innerWidth = Math.max(40, contentWidth - 14);
        int textColor = controller.away() ? HeroTheme.GOOD : (!DesktopPetController.supported() ? HeroTheme.WARN : HeroTheme.TEXT);

        List<FormattedCharSequence> lines = font.split(statusText, innerWidth);
        int maxLines = Math.min(2, (statusHeight - 7) / 10);
        int lineY = statusY + 5;
        for (int i = 0; i < Math.min(maxLines, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), innerX, lineY, textColor, false);
            lineY += 10;
        }

        if (statusHeight >= 46) {
            int hintY = statusY + statusHeight - 13;
            HeroTheme.divider(graphics, left + 5, left + contentWidth - 4, hintY - 3);
            String clippedHint = HeroTheme.clip(font, Component.translatable(PREFIX + "settings_hint").getString(), innerWidth);
            graphics.drawString(font, clippedHint, innerX, hintY, HeroTheme.VALUE, false);
        }
    }

    @Override
    public void onClose() {
        returnToPrevious(parent);
    }
}
