package com.whitecloud233.modid.herobrine_companion.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.whitecloud233.modid.herobrine_companion.client.companion.access.DesktopRegionCapture;
import com.whitecloud233.modid.herobrine_companion.client.companion.access.ExternalAccessSettings;
import com.whitecloud233.modid.herobrine_companion.client.event.ClientHooks;
import com.whitecloud233.modid.herobrine_companion.client.llm.LlmImage;
import com.whitecloud233.modid.herobrine_companion.client.llm.LlmTask;
import com.whitecloud233.modid.herobrine_companion.client.service.*;
import com.whitecloud233.modid.herobrine_companion.config.ThemedEditBox;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.concurrent.CompletableFuture;

final class CompanionPreviewScreen extends HeroPanelScreen {
    private static final String PREFIX = "gui.herobrine_companion.companion.";
    private final Screen parent;
    private final String body;
    private final boolean truncated;
    private final long permissionRevision;
    private final DesktopRegionCapture.Preview capture;
    private final CompanionScrollCard previewCard = new CompanionScrollCard();
    private HeroTheme.Frame frame;
    private ResourceLocation texture;
    private ThemedEditBox question;
    private String answer = "";
    private String destination = "";
    private boolean local;
    private volatile boolean disposed;
    private com.whitecloud233.modid.herobrine_companion.client.llm.LlmSettings approvedRoute;
    private boolean initialized;
    private CompletableFuture<String> pending;
    private ConversationTarget target;
    private int metaY;
    private int previewTop;
    private int previewBottom;
    private int questionLabelY;

    CompanionPreviewScreen(Screen parent, String title, String body, boolean truncated,
                           long revision, DesktopRegionCapture.Preview capture) {
        super(Component.literal(title));
        this.parent = parent;
        this.body = body;
        this.truncated = truncated;
        this.permissionRevision = revision;
        this.capture = capture;
    }

    @Override
    protected void init() {
        frame = panelFrame(440, 328, 340, 224);
        if (!initialized) {
            local = !ClientHooks.isApiEnabled();
            approvedRoute = local ? LLMConfig.getLocalLlmSettings() : LLMConfig.resolveTaskSettings(LlmTask.MAIN_CHAT).primary();
            destination = approvedRoute == null ? "not configured" : approvedRoute.model() + " @ " + safeHost(approvedRoute.endpoint());
            target = minecraft.player == null ? null : ConversationStore.getInstance().captureTarget(minecraft.player.getUUID());
            initialized = true;
        }
        if (capture != null && texture == null) {
            NativeImage image = new NativeImage(capture.width(), capture.height(), false);
            for (int y = 0; y < capture.height(); y++) {
                for (int x = 0; x < capture.width(); x++) {
                    int argb = capture.argb()[y * capture.width() + x];
                    image.setPixelRGBA(x, y, (argb & 0xFF00FF00) | (argb >>> 16 & 255) | (argb & 255) << 16);
                }
            }
            texture = minecraft.getTextureManager().register("companion_preview", new DynamicTexture(image));
        }

        int left = frame.contentLeft();
        int contentWidth = frame.contentWidth();
        metaY = frame.contentTop();
        previewTop = metaY + 21;
        int questionBoxY = frame.contentBottom() - 19;
        questionLabelY = questionBoxY - 11;
        previewBottom = Math.max(previewTop + 28, questionLabelY - 4);
        previewCard.setBounds(left, previewTop, contentWidth, previewBottom - previewTop);

        String previousQuestion = question != null
                ? question.getValue()
                : Component.translatable(PREFIX + "default_question").getString();
        question = addRenderableWidget(new ThemedEditBox(font, left, questionBoxY, contentWidth, 18,
                Component.translatable(PREFIX + "question")));
        question.setMaxLength(512);
        question.setValue(previousQuestion);

        int footerY = frame.footerButtonY();
        int sendWidth = Math.min(200, Math.max(130, contentWidth - 100));
        int backWidth = 88;
        HeroTheme.HeroButton sendButton = HeroTheme.button(frame.left() + 6, footerY, sendWidth, 16,
                Component.translatable(PREFIX + "share_confirm"), button -> {
                    if (pending != null || disposed || !valid()) return;
                    var current = local ? LLMConfig.getLocalLlmSettings() : LLMConfig.resolveTaskSettings(LlmTask.MAIN_CHAT).primary();
                    if (!java.util.Objects.equals(approvedRoute, current)) {
                        answer = "Model destination changed. Reopen this preview.";
                        previewCard.resetScroll();
                        return;
                    }
                    button.active = false;
                    try {
                        ExternalChatInput input = new ExternalChatInput(body,
                                capture == null ? List.of() : List.of(LlmImage.png(capture.png())), this::valid);
                        pending = AIService.inspectExternal(question.getValue(), minecraft.player.getUUID(), local, input);
                        pending.whenComplete((reply, error) -> minecraft.execute(() -> {
                            if (error == null) {
                                com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController
                                        .get().notifyExternalObservationCompleted();
                            }
                            if (disposed) return;
                            answer = error == null ? reply : Component.translatable("message.herobrine_companion.companion.inspect_failed").getString();
                            previewCard.resetScroll();
                        }));
                    } catch (RuntimeException error) {
                        answer = error.getMessage();
                        previewCard.resetScroll();
                    }
                }, Tooltip.create(Component.translatable(PREFIX + "preview_only")));
        sendButton.setSelected(true);
        addRenderableWidget(sendButton);

        addRenderableWidget(HeroTheme.button(frame.left() + frame.width() - backWidth - 6, footerY, backWidth, 16,
                Component.translatable("gui.back"), button -> onClose()));
    }

    private boolean valid() {
        return !disposed && target != null && ExternalAccessSettings.policy().current(permissionRevision)
                && ConversationStore.getInstance().isCurrent(target);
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

        // Top metadata bar: recipient route + local-only notice
        HeroTheme.sunken(graphics, left, metaY, contentWidth, 17);
        graphics.renderOutline(left, metaY, contentWidth, 17, HeroTheme.BORDER);
        graphics.fill(left + 1, metaY + 1, left + 3, metaY + 16, HeroTheme.CAUTION);
        String destText = HeroTheme.clip(font,
                Component.translatable(PREFIX + "share_destination", destination).getString(),
                Math.max(40, contentWidth - 14));
        graphics.drawString(font, destText, left + 7, metaY + 4, HeroTheme.CAUTION, false);

        if (capture != null && answer.isEmpty() && texture != null) {
            HeroTheme.sunken(graphics, left, previewTop, contentWidth, previewBottom - previewTop);
            graphics.renderOutline(left, previewTop, contentWidth, previewBottom - previewTop, HeroTheme.BORDER);
            graphics.fill(left + 1, previewTop + 1, left + 3, previewBottom - 1, HeroTheme.ACCENT);
            int pad = 4;
            int innerW = Math.max(16, contentWidth - pad * 2);
            int innerH = Math.max(16, previewBottom - previewTop - pad * 2);
            float scale = Math.min(innerW / (float) capture.width(), innerH / (float) capture.height());
            int w = Math.max(1, Math.round(capture.width() * scale));
            int h = Math.max(1, Math.round(capture.height() * scale));
            int ix = left + (contentWidth - w) / 2;
            int iy = previewTop + ((previewBottom - previewTop) - h) / 2;
            graphics.blit(texture, ix, iy, w, h, 0, 0, capture.width(), capture.height(), capture.width(), capture.height());
        } else {
            String text = answer.isEmpty() ? body + (truncated ? "\n[TRUNCATED]" : "") : answer;
            int textColor = answer.isEmpty() ? HeroTheme.TEXT : HeroTheme.INFO;
            int accent = answer.isEmpty() ? HeroTheme.LABEL : HeroTheme.GOOD;
            previewCard.renderText(graphics, font, mouseX, mouseY, accent, List.of(
                    new CompanionScrollCard.Segment(Component.translatable(PREFIX + "preview_source_heading"),
                            answer.isEmpty() ? HeroTheme.LABEL : HeroTheme.GOOD, false),
                    new CompanionScrollCard.Segment(Component.literal(text), textColor, true)));
        }

        HeroTheme.fieldLabel(graphics, font, left, questionLabelY, Component.translatable(PREFIX + "question"));
        int qLabelW = font.width(Component.translatable(PREFIX + "question"));
        int hintMaxW = contentWidth - qLabelW - 12;
        if (hintMaxW > 48) {
            String hintClip = HeroTheme.clip(font, Component.translatable(PREFIX + "preview_only").getString(), hintMaxW);
            graphics.drawString(font, hintClip, left + contentWidth - font.width(hintClip), questionLabelY, HeroTheme.VALUE, false);
        }

        super.render(graphics, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return previewCard.mouseScrolled(mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return previewCard.mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return previewCard.mouseDragged(mouseY, button) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        previewCard.mouseReleased(button);
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void onClose() {
        dispose();
        returnToPrevious(parent);
    }

    @Override
    public void removed() {
        dispose();
    }

    private void dispose() {
        if (disposed) return;
        disposed = true;
        if (pending != null) pending.cancel(false);
        if (texture != null && minecraft != null) {
            minecraft.getTextureManager().release(texture);
        }
        texture = null;
    }

    private static String safeHost(String endpoint) {
        try {
            String host = java.net.URI.create(endpoint).getHost();
            return host == null || host.isBlank() ? "configured service" : host;
        } catch (Exception ignored) {
            return "configured service";
        }
    }
}
