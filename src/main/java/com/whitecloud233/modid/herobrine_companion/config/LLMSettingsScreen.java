package com.whitecloud233.modid.herobrine_companion.config;

import com.whitecloud233.modid.herobrine_companion.client.gui.HeroTheme;
import com.whitecloud233.modid.herobrine_companion.client.gui.AIDebugScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroScreen;
import com.whitecloud233.modid.herobrine_companion.client.service.LLMConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroPanelScreen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class LLMSettingsScreen extends HeroPanelScreen {
    private static final int MAX_PANEL_WIDTH = 500;
    private static final int MAX_PANEL_HEIGHT = 340;
    private static final int BUTTON_HEIGHT = 20;
    private static final int CONTROL_GAP = 8;
    private static final int COL_BG = HeroTheme.BG_MAIN;
    private static final int COL_BORDER = HeroTheme.BORDER;
    private static final int COL_TITLE = HeroTheme.LABEL;
    private static final int COL_TEXT = HeroTheme.TEXT;
    private static final int COL_INFO = HeroTheme.INFO;
    private static final int COL_WARN = HeroTheme.WARN;

    private final Screen lastScreen;
    private MultilineTextEditor systemPromptBox;
    private EditBox temperatureBox;
    private EditBox topPBox;
    private EditBox maxOutputTokensBox;
    private HeroScreen.ThemedButton saveButton;
    private Component validationMessage;
    private boolean settingsLoaded;
    private String systemPromptDraft;
    private String temperatureDraft;
    private String topPDraft;
    private String maxOutputTokensDraft;

    public LLMSettingsScreen(Screen lastScreen) {
        super(Component.translatable("gui.herobrine_companion.llm_settings.title"));
        this.lastScreen = lastScreen;
        this.validationMessage = Component.empty();
    }

    @Override
    protected void init() {
        this.captureDrafts();
        super.init();
        LLMConfig.ensureLoaded();
        if (!this.settingsLoaded) {
            // 打开界面时从磁盘重读一次配置：玩家直接编辑 herobrine_companion_ai.json 后无需重启即可生效
            LLMConfig.reloadFromDisk();
            this.systemPromptDraft = LLMConfig.getSystemPrompt();
            this.temperatureDraft = Double.toString(LLMConfig.getConfiguredTemperature());
            this.topPDraft = Double.toString(LLMConfig.getConfiguredTopP());
            this.maxOutputTokensDraft = Integer.toString(LLMConfig.getConfiguredMaxOutputTokens());
            this.settingsLoaded = true;
        }

        Layout layout = this.createLayout();

        this.systemPromptBox = this.addRenderableWidget(new MultilineTextEditor(this.font,
                layout.editorX(), layout.editorY(), layout.editorWidth(), layout.editorHeight(),
                Component.translatable("gui.herobrine_companion.llm_settings.system_prompt")));
        this.systemPromptBox.setMaxLength(12000);
        this.systemPromptBox.setValue(this.systemPromptDraft);
        this.systemPromptBox.setResponder(value -> {
            this.systemPromptDraft = value;
            this.updateSaveState();
        });

        this.temperatureBox = this.createNumberBox(layout.temperatureBoxX(), layout.numberBoxY(), layout.numberBoxWidth(),
                "gui.herobrine_companion.llm_settings.temperature", this.temperatureDraft);
        this.topPBox = this.createNumberBox(layout.topPBoxX(), layout.numberBoxY(), layout.numberBoxWidth(),
                "gui.herobrine_companion.llm_settings.top_p", this.topPDraft);
        this.maxOutputTokensBox = this.createNumberBox(layout.maxOutputTokensBoxX(), layout.numberBoxY(), layout.numberBoxWidth(),
                "gui.herobrine_companion.llm_settings.max_output_tokens", this.maxOutputTokensDraft);

        this.saveButton = this.addRenderableWidget(new HeroScreen.ThemedButton(
                layout.saveButtonX(), layout.primaryActionY(), layout.actionButtonWidth(), BUTTON_HEIGHT,
                Component.translatable("gui.herobrine_companion.api_setup.confirm_save"),
                button -> this.saveAndClose(),
                null
        ));

        this.addRenderableWidget(new HeroScreen.ThemedButton(
                layout.ttsButtonX(), layout.primaryActionY(), layout.actionButtonWidth(), BUTTON_HEIGHT,
                Component.translatable("gui.herobrine_companion.llm_settings.tts_button"),
                button -> Minecraft.getInstance().setScreen(new TtsSettingsScreen(this)),
                Tooltip.create(Component.translatable("gui.herobrine_companion.llm_settings.tts_tooltip"))
        ));

        this.addRenderableWidget(new HeroScreen.ThemedButton(
                layout.backButtonX(), layout.primaryActionY(), layout.actionButtonWidth(), BUTTON_HEIGHT,
                Component.translatable("gui.herobrine_companion.back"),
                button -> Minecraft.getInstance().setScreen(this.lastScreen),
                null
        ));

        this.addRenderableWidget(new HeroScreen.ThemedButton(
                layout.toolTogglesButtonX(), layout.secondaryActionY(), layout.actionButtonWidth(), BUTTON_HEIGHT,
                Component.translatable("gui.herobrine_companion.llm_settings.tool_toggles_button"),
                button -> Minecraft.getInstance().setScreen(new LLMToolTogglesScreen(this)),
                null
        ));

        this.addRenderableWidget(new HeroScreen.ThemedButton(
                layout.localModelButtonX(), layout.secondaryActionY(), layout.actionButtonWidth(), BUTTON_HEIGHT,
                Component.translatable("gui.herobrine_companion.llm_settings.local_model_button"),
                button -> Minecraft.getInstance().setScreen(new LocalModelScreen(this)),
                Tooltip.create(Component.translatable("gui.herobrine_companion.llm_settings.local_model_tooltip"))
        ));

        this.addRenderableWidget(new HeroScreen.ThemedButton(
                layout.agentStatusButtonX(), layout.secondaryActionY(), layout.actionButtonWidth(), BUTTON_HEIGHT,
                Component.translatable("gui.herobrine_companion.llm_settings.agent_status"),
                button -> com.whitecloud233.modid.herobrine_companion.client.gui.AgentStatusScreen.open(),
                Tooltip.create(Component.translatable("gui.herobrine_companion.llm_settings.agent_status_tooltip"))
        ));

        this.addRenderableWidget(new HeroScreen.ThemedButton(
                layout.debugButtonX(), layout.secondaryActionY(), layout.actionButtonWidth(), BUTTON_HEIGHT,
                Component.translatable("gui.herobrine_companion.llm_settings.ai_debug"),
                button -> Minecraft.getInstance().setScreen(new AIDebugScreen(this)),
                Tooltip.create(Component.translatable("gui.herobrine_companion.llm_settings.ai_debug_tooltip"))
        ));

        this.setInitialFocus(this.systemPromptBox);
        this.updateSaveState();
    }

    private void captureDrafts() {
        if (this.systemPromptBox != null) {
            this.systemPromptDraft = this.systemPromptBox.getValue();
        }
        if (this.temperatureBox != null) {
            this.temperatureDraft = this.temperatureBox.getValue();
        }
        if (this.topPBox != null) {
            this.topPDraft = this.topPBox.getValue();
        }
        if (this.maxOutputTokensBox != null) {
            this.maxOutputTokensDraft = this.maxOutputTokensBox.getValue();
        }
    }

    private EditBox createNumberBox(int x, int y, int width, String translationKey, String initialValue) {
        EditBox box = this.addRenderableWidget(new ThemedEditBox(this.font, x, y, width, 20, Component.translatable(translationKey)));
        box.setMaxLength(16);
        box.setValue(initialValue);
        box.setResponder(value -> {
            if (box == this.temperatureBox) {
                this.temperatureDraft = value;
            } else if (box == this.topPBox) {
                this.topPDraft = value;
            } else if (box == this.maxOutputTokensBox) {
                this.maxOutputTokensDraft = value;
            }
            this.updateSaveState();
        });
        return box;
    }

    /**
     * 自适应布局：提示词编辑框占顶部弹性空间，提示文字/数值框/校验/底部按钮为底部固定块。
     * 面板过矮时收紧固定块间距，把更多空间留给编辑框，避免文字与按钮挤在一起。
     */
    private Layout createLayout() {
        int screenMargin = (this.width < 340 || this.height < 280) ? 6 : 10;
        int panelWidth = Math.max(1, Math.min(MAX_PANEL_WIDTH, this.width - screenMargin * 2));
        int panelHeight = Math.max(1, Math.min(MAX_PANEL_HEIGHT, this.height - screenMargin * 2));
        int startX = Math.max(screenMargin, (this.width - panelWidth) / 2);
        int startY = Math.max(screenMargin, (this.height - panelHeight) / 2);
        int contentMargin = panelWidth < 330 ? 10 : 16;
        int contentWidth = Math.max(1, panelWidth - contentMargin * 2);
        int editorX = startX + contentMargin;
        int editorY = startY + 50;

        boolean compact = panelHeight < 300;
        int hintToLabel = compact ? 10 : 14;     // 编辑框提示 -> 数值标签
        int labelToBox = compact ? 10 : 12;      // 数值标签 -> 数值框
        int boxToHint = compact ? 24 : 30;       // 数值框 -> 数值范围提示
        int hintToValidation = compact ? 10 : 12; // 数值范围提示 -> 校验信息
        int validationToAction = compact ? 10 : 14;
        int bottomMargin = compact ? 6 : (panelHeight < 300 ? 8 : 12);
        int actionRowGap = 6;

        // 底部按钮分两行：主操作（保存/语音/返回）在上，工具入口（更多开关/本地模型/Agent/调试）在下。
        // 新增「语音(TTS)」入口后若仍挤在一行，按钮会被压到看不清，因此按行拆开。
        int secondaryActionY = startY + panelHeight - bottomMargin - BUTTON_HEIGHT;
        int primaryActionY = secondaryActionY - BUTTON_HEIGHT - actionRowGap;
        int validationY = primaryActionY - validationToAction;
        int numericHintY = validationY - hintToValidation;
        int numberBoxY = numericHintY - boxToHint;
        int numberLabelY = numberBoxY - labelToBox;
        int editorHintY = numberLabelY - hintToLabel;
        int editorHeight = Math.max(42, editorHintY - editorY - 8);
        int numberBoxWidth = Math.max(1, (contentWidth - CONTROL_GAP * 2) / 3);
        int topPBoxX = editorX + numberBoxWidth + CONTROL_GAP;
        int maxOutputTokensBoxX = topPBoxX + numberBoxWidth + CONTROL_GAP;
        // 两行共用同一按钮宽度（按 4 列基准算），保证上下两行视觉对齐。
        int actionButtonWidth = Math.min(120, Math.max(1, (contentWidth - CONTROL_GAP * 3) / 4));
        int primaryGroupWidth = actionButtonWidth * 3 + CONTROL_GAP * 2;
        int primaryStartX = startX + (panelWidth - primaryGroupWidth) / 2;
        int secondaryGroupWidth = actionButtonWidth * 4 + CONTROL_GAP * 3;
        int secondaryStartX = startX + (panelWidth - secondaryGroupWidth) / 2;
        int saveButtonX = primaryStartX;
        int ttsButtonX = primaryStartX + actionButtonWidth + CONTROL_GAP;
        int backButtonX = primaryStartX + (actionButtonWidth + CONTROL_GAP) * 2;
        int toolTogglesButtonX = secondaryStartX;
        int localModelButtonX = secondaryStartX + actionButtonWidth + CONTROL_GAP;
        int agentStatusButtonX = secondaryStartX + (actionButtonWidth + CONTROL_GAP) * 2;
        int debugButtonX = secondaryStartX + (actionButtonWidth + CONTROL_GAP) * 3;
        return new Layout(startX, startY, panelWidth, panelHeight, editorX, editorY, contentWidth, editorHeight,
                editorHintY, numberLabelY, numberBoxY, numberBoxWidth, topPBoxX, maxOutputTokensBoxX,
                numericHintY, validationY, saveButtonX, ttsButtonX, backButtonX, toolTogglesButtonX,
                localModelButtonX, agentStatusButtonX, debugButtonX, primaryActionY, secondaryActionY,
                actionButtonWidth);
    }

    private void updateSaveState() {
        Component message = Component.empty();
        boolean valid = true;

        if (!this.isDoubleInRange(this.temperatureBox, 0.0D, 2.0D)) {
            valid = false;
            message = Component.translatable("gui.herobrine_companion.llm_settings.validation.temperature");
        } else if (!this.isDoubleInRange(this.topPBox, 0.1D, 1.0D)) {
            valid = false;
            message = Component.translatable("gui.herobrine_companion.llm_settings.validation.top_p");
        } else if (!this.isIntInRange(this.maxOutputTokensBox, 64, 4096)) {
            valid = false;
            message = Component.translatable("gui.herobrine_companion.llm_settings.validation.max_output_tokens");
        }

        this.validationMessage = message;
        if (this.saveButton != null) {
            this.saveButton.active = valid;
        }
    }

    private boolean isDoubleInRange(EditBox box, double min, double max) {
        if (box == null) {
            return false;
        }

        try {
            double value = Double.parseDouble(box.getValue().trim());
            return !Double.isNaN(value) && !Double.isInfinite(value) && value >= min && value <= max;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private boolean isIntInRange(EditBox box, int min, int max) {
        if (box == null) {
            return false;
        }

        try {
            int value = Integer.parseInt(box.getValue().trim());
            return value >= min && value <= max;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private void saveAndClose() {
        LLMConfig.aiSystemPrompt = this.systemPromptBox.getValue();
        LLMConfig.aiTemperature = Double.parseDouble(this.temperatureBox.getValue().trim());
        LLMConfig.aiTopP = Double.parseDouble(this.topPBox.getValue().trim());
        LLMConfig.aiMaxOutputTokens = Integer.parseInt(this.maxOutputTokensBox.getValue().trim());
        LLMConfig.save();
        Minecraft.getInstance().setScreen(this.lastScreen);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.systemPromptBox != null) {
            this.systemPromptBox.tick();
        }
        if (this.temperatureBox != null) {
            this.temperatureBox.tick();
        }
        if (this.topPBox != null) {
            this.topPBox.tick();
        }
        if (this.maxOutputTokensBox != null) {
            this.maxOutputTokensBox.tick();
        }
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        Layout layout = this.createLayout();
        int centerX = layout.startX() + layout.panelWidth() / 2;

        HeroTheme.plainPanel(guiGraphics, layout.startX(), layout.startY(), layout.panelWidth(), layout.panelHeight());
        guiGraphics.drawCenteredString(this.font, this.title, centerX, layout.startY() + 10, COL_TITLE);

        guiGraphics.drawString(this.font,
                Component.translatable("gui.herobrine_companion.llm_settings.system_prompt"),
                layout.editorX(), layout.editorY() - 12, HeroTheme.LABEL, false);
        guiGraphics.drawString(this.font,
                Component.translatable("gui.herobrine_companion.llm_settings.temperature"),
                layout.editorX(), layout.numberLabelY(), HeroTheme.LABEL, false);
        guiGraphics.drawString(this.font,
                Component.translatable("gui.herobrine_companion.llm_settings.top_p"),
                layout.topPBoxX(), layout.numberLabelY(), HeroTheme.LABEL, false);
        guiGraphics.drawString(this.font,
                Component.translatable("gui.herobrine_companion.llm_settings.max_output_tokens"),
                layout.maxOutputTokensBoxX(), layout.numberLabelY(), HeroTheme.LABEL, false);

        guiGraphics.drawWordWrap(this.font,
                Component.translatable("gui.herobrine_companion.llm_settings.system_prompt_hint"),
                layout.editorX(), layout.editorY() + 32, Math.max(1, layout.editorWidth() - 12), COL_TEXT);
        guiGraphics.drawCenteredString(this.font,
                Component.translatable("gui.herobrine_companion.llm_settings.editor_hint"),
                centerX, layout.editorHintY(), COL_INFO);
        guiGraphics.drawCenteredString(this.font,
                Component.translatable("gui.herobrine_companion.llm_settings.numeric_hint"),
                centerX, layout.numericHintY(), COL_INFO);

        if (!this.validationMessage.getString().isEmpty()) {
            guiGraphics.drawCenteredString(this.font, this.validationMessage, centerX, layout.validationY(), COL_WARN);
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private record Layout(
            int startX,
            int startY,
            int panelWidth,
            int panelHeight,
            int editorX,
            int editorY,
            int editorWidth,
            int editorHeight,
            int editorHintY,
            int numberLabelY,
            int numberBoxY,
            int numberBoxWidth,
            int topPBoxX,
            int maxOutputTokensBoxX,
            int numericHintY,
            int validationY,
            int saveButtonX,
            int ttsButtonX,
            int backButtonX,
            int toolTogglesButtonX,
            int localModelButtonX,
            int agentStatusButtonX,
            int debugButtonX,
            int primaryActionY,
            int secondaryActionY,
            int actionButtonWidth
    ) {
        int temperatureBoxX() {
            return this.editorX;
        }
    }
}
