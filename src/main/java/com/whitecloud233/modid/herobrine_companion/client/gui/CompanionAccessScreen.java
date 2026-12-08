package com.whitecloud233.modid.herobrine_companion.client.gui;

import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionIo;
import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionNoticeService;
import com.whitecloud233.modid.herobrine_companion.client.companion.access.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class CompanionAccessScreen extends HeroPanelScreen {
    private static final String PREFIX = "gui.herobrine_companion.companion.";
    private final Screen parent;
    private final CompanionScrollCard statusCard = new CompanionScrollCard();
    private HeroTheme.Frame frame;
    private HeroTheme.HeroButton toggleDiaryButton;
    private int dirHeaderY;
    private int outputHeaderY;
    private int statusHeaderY;
    private String status = "";
    private boolean busy;

    public CompanionAccessScreen(Screen parent) {
        super(Component.translatable(PREFIX + "access_title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        frame = panelFrame(420, 324, 340, 224);
        boolean compact = frame.contentHeight() < 195;
        int left = frame.contentLeft();
        int contentWidth = frame.contentWidth();
        int colGap = 6;
        int colWidth = (contentWidth - colGap) / 2;
        int rightX = left + colWidth + colGap;
        int rowHeight = compact ? 18 : 20;
        int rowStep = rowHeight + (compact ? 2 : 4);
        int headerStep = compact ? 12 : 14;

        int y = frame.contentTop();
        dirHeaderY = y;
        y += headerStep;
        addAction("add_read", left, y, colWidth, rowHeight, () -> selectDirectory(false));
        addAction("clear_reads", rightX, y, colWidth, rowHeight, () -> {
            ExternalAccessSettings.policy().revokeReads();
            ExternalAccessSettings.save();
        });
        y += rowStep;
        addAction("read_preview", left, y, colWidth, rowHeight, this::readDocument);
        addAction("capture_title", rightX, y, colWidth, rowHeight,
                () -> minecraft.setScreen(new CompanionCaptureScreen(this)));
        y += rowHeight + (compact ? 4 : 6);

        outputHeaderY = y;
        y += headerStep;
        addAction("choose_output", left, y, colWidth, rowHeight, () -> selectDirectory(true));
        addAction("clear_output", rightX, y, colWidth, rowHeight, () -> {
            ExternalAccessSettings.policy().revokeOutput();
            ExternalAccessSettings.save();
        });
        y += rowStep;
        addAction("write_message", left, y, colWidth, rowHeight, this::writeMessage);
        toggleDiaryButton = addAction("toggle_diary", rightX, y, colWidth, rowHeight, () -> {
            var policy = ExternalAccessSettings.policy();
            boolean enabled = policy.snapshot().diary();
            if (enabled) {
                policy.diary(false);
                ExternalAccessSettings.save();
                refreshState();
            } else {
                confirm(Component.translatable(PREFIX + "diary_warning"), () -> {
                    policy.diary(true);
                    ExternalAccessSettings.save();
                    refreshState();
                });
            }
        });
        y += rowHeight + (compact ? 4 : 6);

        statusHeaderY = y;
        y += headerStep;
        statusCard.setBounds(left, y, contentWidth, Math.max(26, frame.contentBottom() - y));

        int footerY = frame.footerButtonY();
        int revokeWidth = Math.min(168, Math.max(120, contentWidth / 2));
        int backWidth = 88;
        addRenderableWidget(HeroTheme.dangerButton(frame.left() + 6, footerY, revokeWidth, 16,
                Component.translatable(PREFIX + "revoke_all"), button -> {
                    ExternalAccessSettings.policy().revokeAll();
                    ExternalAccessSettings.save();
                    var awareness = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopAwarenessSettings.policy().snapshot();
                    com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopAwarenessSettings.save(awareness.options().withEnabled(false));
                    status = "";
                    refreshState();
                }));
        addRenderableWidget(HeroTheme.button(frame.left() + frame.width() - backWidth - 6, footerY, backWidth, 16,
                Component.translatable("gui.back"), button -> onClose()));

        refreshState();
    }

    private HeroTheme.HeroButton addAction(String key, int x, int y, int width, int height, Runnable action) {
        return addRenderableWidget(HeroTheme.button(x, y, width, height, Component.translatable(PREFIX + key),
                button -> {
                    if (!busy) action.run();
                }));
    }

    private void refreshState() {
        if (toggleDiaryButton != null) {
            toggleDiaryButton.setSelected(ExternalAccessSettings.policy().snapshot().diary());
        }
    }

    @Override
    public void tick() {
        refreshState();
    }

    private void selectDirectory(boolean output) {
        busy = true;
        CompanionPathChooser.choose(Component.translatable(PREFIX + (output ? "choose_output" : "add_read")).getString(), true)
                .whenComplete((path, error) -> minecraft.execute(() -> {
                    busy = false;
                    if (minecraft.screen != this || path == null || error != null) return;
                    long revision = ExternalAccessSettings.policy().snapshot().revision();
                    confirm(Component.translatable(PREFIX + (output ? "output_warning" : "read_warning"), path.toString()), () ->
                            CompanionIo.submit(() -> {
                                var policy = ExternalAccessSettings.policy();
                                policy.withPermission(revision, current -> {
                                    if (output) policy.allowOutput(path);
                                    else policy.allowRead(path);
                                    return null;
                                });
                                ExternalAccessSettings.save();
                                return null;
                            }).whenComplete((ignored, failure) -> minecraft.execute(() ->
                                    status = failure == null ? "" : message(failure))));
                }));
    }

    private void readDocument() {
        busy = true;
        CompanionPathChooser.choose(Component.translatable(PREFIX + "read_preview").getString(), false)
                .whenComplete((path, error) -> minecraft.execute(() -> {
                    if (minecraft.screen != this || path == null || error != null) {
                        busy = false;
                        return;
                    }
                    CompanionIo.submit(() -> new AuthorizedDocumentReader(ExternalAccessSettings.policy()).read(path))
                            .whenComplete((preview, failure) -> minecraft.execute(() -> {
                                busy = false;
                                if (minecraft.screen != this) return;
                                if (failure != null) {
                                    status = message(failure);
                                    return;
                                }
                                minecraft.setScreen(new CompanionPreviewScreen(this, preview.label(), preview.text(),
                                        preview.truncated(), preview.permissionRevision(), null));
                            }));
                }));
    }

    private void writeMessage() {
        String line = CompanionNoticeService.get().lastLine();
        if (line.isBlank()) {
            line = Component.translatable("message.herobrine_companion.companion.note_default").getString();
        }
        String text = line;
        var policy = ExternalAccessSettings.policy();
        long revision = policy.snapshot().revision();
        confirm(Component.translatable(PREFIX + "write_confirm", text), () -> CompanionIo.submit(() ->
                policy.withPermission(revision, snapshot -> new CompanionJournalWriter(policy).write("message", text, Instant.now(), false)))
                .whenComplete((path, error) -> minecraft.execute(() -> {
                    if (error == null) {
                        status = path.getFileName().toString();
                        com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().notifyJournalWritten("message");
                    } else {
                        status = message(error);
                    }
                })));
    }

    private void confirm(Component explanation, Runnable approved) {
        minecraft.setScreen(HeroConfirmScreen.simple(title, explanation, this, yes -> {
            if (yes) approved.run();
        }));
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
        HeroTheme.sectionHeader(graphics, font, left, dirHeaderY, contentWidth,
                Component.translatable(PREFIX + "section.directory_access"));
        HeroTheme.sectionHeader(graphics, font, left, outputHeaderY, contentWidth,
                Component.translatable(PREFIX + "section.journal_output"));
        HeroTheme.sectionHeader(graphics, font, left, statusHeaderY, contentWidth,
                Component.translatable(PREFIX + "section.access_status"));

        var policy = ExternalAccessSettings.policy().snapshot();
        String diaryState = Component.translatable(PREFIX + (policy.diary() ? "state_on" : "state_off")).getString();
        String outputName = policy.outputDirectory() == null ? "—" : policy.outputDirectory().getFileName().toString();
        List<CompanionScrollCard.Segment> segments = new ArrayList<>();
        segments.add(new CompanionScrollCard.Segment(
                Component.translatable(PREFIX + "access_summary", policy.readRoots().size(), outputName, diaryState),
                policy.diary() ? HeroTheme.INFO : HeroTheme.LABEL, false));
        if (!policy.readRoots().isEmpty()) {
            StringBuilder roots = new StringBuilder();
            for (Path path : policy.readRoots()) {
                if (roots.length() > 0) roots.append('\n');
                roots.append("▪ ").append(path);
            }
            segments.add(new CompanionScrollCard.Segment(Component.literal(roots.toString()), HeroTheme.TEXT, true));
        }
        if (!status.isBlank()) {
            segments.add(new CompanionScrollCard.Segment(Component.literal(status), HeroTheme.CAUTION, true));
        }
        statusCard.renderText(graphics, font, mouseX, mouseY,
                status.isBlank() ? HeroTheme.ACCENT : HeroTheme.CAUTION, segments);

        super.render(graphics, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return statusCard.mouseScrolled(mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return statusCard.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return statusCard.mouseDragged(mouseY, button) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        statusCard.mouseReleased(button);
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private static String message(Throwable error) {
        Throwable cause = error.getCause() == null ? error : error.getCause();
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    @Override
    public void onClose() {
        returnToPrevious(parent);
    }
}
