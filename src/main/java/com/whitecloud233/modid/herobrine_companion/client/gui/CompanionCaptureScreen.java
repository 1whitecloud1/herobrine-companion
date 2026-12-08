package com.whitecloud233.modid.herobrine_companion.client.gui;

import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionIo;
import com.whitecloud233.modid.herobrine_companion.client.companion.access.DesktopRegionCapture;
import com.whitecloud233.modid.herobrine_companion.client.companion.access.ExternalAccessPolicy;
import com.whitecloud233.modid.herobrine_companion.client.companion.access.ExternalAccessSettings;
import com.whitecloud233.modid.herobrine_companion.config.ThemedEditBox;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class CompanionCaptureScreen extends HeroPanelScreen {
    private static final String PREFIX = "gui.herobrine_companion.companion.";
    private static final String[] FIELD_KEYS = {"coord.x", "coord.y", "coord.width", "coord.height"};
    private static final String[] DEFAULT_VALUES = {"0", "0", "800", "600"};

    private final Screen parent;
    private final EditBox[] fields = new EditBox[4];
    private final CompanionScrollCard infoCard = new CompanionScrollCard();
    private HeroTheme.Frame frame;
    private int coordHeaderY;
    private int infoHeaderY;
    private int fieldWidth;
    private int fieldY;
    private String status = "";
    private long generation;

    public CompanionCaptureScreen(Screen parent) {
        super(Component.translatable(PREFIX + "capture_title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        frame = panelFrame(400, 268, 320, 224);
        boolean compact = frame.contentHeight() < 185;
        int left = frame.contentLeft();
        int contentWidth = frame.contentWidth();
        int gap = 6;
        fieldWidth = (contentWidth - gap * 3) / 4;

        int y = frame.contentTop();
        coordHeaderY = y;
        y += compact ? 13 : 14;
        fieldY = y + 11;

        for (int i = 0; i < 4; i++) {
            String previous = fields[i] != null ? fields[i].getValue() : DEFAULT_VALUES[i];
            int fx = left + i * (fieldWidth + gap);
            fields[i] = addRenderableWidget(new ThemedEditBox(font, fx, fieldY, fieldWidth, 18,
                    Component.translatable(PREFIX + FIELD_KEYS[i])));
            fields[i].setMaxLength(6);
            fields[i].setValue(previous);
        }

        y = fieldY + 23;
        addRenderableWidget(HeroTheme.button(left, y, contentWidth, 20,
                Component.translatable(PREFIX + "capture_once"), button -> {
                    try {
                        var region = new ExternalAccessPolicy.Region(
                                Integer.parseInt(fields[0].getValue()),
                                Integer.parseInt(fields[1].getValue()),
                                Integer.parseInt(fields[2].getValue()),
                                Integer.parseInt(fields[3].getValue()));
                        var policy = ExternalAccessSettings.policy();
                        policy.capture(region);
                        long token = ++generation;
                        button.active = false;
                        status = "";
                        CompanionIo.submit(() -> DesktopRegionCapture.capture(policy))
                                .whenComplete((preview, error) -> minecraft.execute(() -> {
                                    if (minecraft.screen != this || token != generation) return;
                                    button.active = true;
                                    if (error != null) {
                                        status = error.getCause() == null ? error.getMessage() : error.getCause().getMessage();
                                        return;
                                    }
                                    minecraft.setScreen(new CompanionPreviewScreen(parent, title.getString(),
                                            "A single player-approved screen region. Only pixels in this snapshot were shared.",
                                            false, preview.permissionRevision(), preview));
                                }));
                    } catch (RuntimeException error) {
                        status = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
                    }
                }));

        y += 26;
        infoHeaderY = y;
        y += compact ? 13 : 14;
        infoCard.setBounds(left, y, contentWidth, Math.max(26, frame.contentBottom() - y));

        int backWidth = 92;
        addRenderableWidget(HeroTheme.button(frame.left() + frame.width() - backWidth - 6, frame.footerButtonY(),
                backWidth, 16, Component.translatable("gui.back"), button -> onClose()));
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
        HeroTheme.sectionHeader(graphics, font, left, coordHeaderY, contentWidth,
                Component.translatable(PREFIX + "capture_title"));

        for (int i = 0; i < 4; i++) {
            int fx = left + i * (fieldWidth + 6);
            HeroTheme.fieldLabel(graphics, font, fx, fieldY - 11, Component.translatable(PREFIX + FIELD_KEYS[i]));
        }

        HeroTheme.sectionHeader(graphics, font, left, infoHeaderY, contentWidth,
                Component.translatable(PREFIX + "section.notices"));

        List<CompanionScrollCard.Segment> segments = new ArrayList<>();
        if (!status.isBlank()) {
            segments.add(new CompanionScrollCard.Segment(Component.literal(status), HeroTheme.WARN, false));
        }
        segments.add(new CompanionScrollCard.Segment(
                Component.translatable(PREFIX + "capture_warning"), HeroTheme.CAUTION, !status.isBlank()));
        infoCard.renderText(graphics, font, mouseX, mouseY,
                status.isBlank() ? HeroTheme.CAUTION : HeroTheme.WARN, segments);

        super.render(graphics, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return infoCard.mouseScrolled(mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return infoCard.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return infoCard.mouseDragged(mouseY, button) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        infoCard.mouseReleased(button);
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        generation++;
        returnToPrevious(parent);
    }
}
