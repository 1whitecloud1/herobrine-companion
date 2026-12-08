package com.whitecloud233.herobrine_companion.config;

import com.whitecloud233.herobrine_companion.client.gui.HeroTheme;
import com.whitecloud233.herobrine_companion.client.network.ClientServerConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class ConfigScreen extends Screen {
    public static final IConfigScreenFactory FACTORY = (container, screen) -> new ConfigScreen(screen);
    private static final String PREFIX = "gui.herobrine_companion.config.";
    private final Screen lastScreen;
    private final List<Runnable> serverRefreshers = new ArrayList<>();
    private long lastRevision = -1;
    private boolean querySent;
    private Button status;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int titleY;

    public ConfigScreen(Screen lastScreen) {
        super(Component.translatableEscape(PREFIX + "title"));
        this.lastScreen = lastScreen;
    }

    @Override
    protected void init() {
        super.init();
        serverRefreshers.clear();
        boolean compact = this.height < 340;
        int row = compact ? 17 : 20;
        int buttonH = compact ? 16 : 18;
        int contentHeight = (compact ? 20 : 26) + row * 11 + (compact ? 41 : 48);
        this.panelWidth = Math.min(Math.max(240, this.width - 12), 344);
        this.panelHeight = Math.min(Math.max(200, this.height - 8), contentHeight);
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.panelTop = Math.max(4, (this.height - this.panelHeight) / 2);
        this.titleY = this.panelTop + (compact ? 6 : 9);

        int colWidth = Math.min(150, (this.panelWidth - 30) / 2);
        int left = this.panelLeft + (this.panelWidth - (colWidth * 2 + 10)) / 2;
        int right = left + colWidth + 10;
        int top = this.panelTop + (compact ? 20 : 26);

        addRuleToggle(ServerRule.POEM_EXPLOSION, "poem_explosion", left, top, colWidth, buttonH, false);
        addRuleToggle(ServerRule.KING_AURA, "hero_aura", right, top, colWidth, buttonH, false);
        addRuleToggle(ServerRule.BLOCK_RESTORATION, "block_restoration", left, top + row, colWidth, buttonH, false);
        addRuleToggle(ServerRule.CLEAN_ITEMS, "clean_items", right, top + row, colWidth, buttonH, false);
        addRuleToggle(ServerRule.CLEAVE_SKILL, "cleave_skill", left, top + row * 2, colWidth, buttonH, false);
        addRuleToggle(ServerRule.SOUL_BOUND_PACT, "soul_bound_pact", right, top + row * 2, colWidth, buttonH, false);
        addRuleToggle(ServerRule.ABYSSAL_GAZE, "abyssal_gaze", left, top + row * 3, colWidth, buttonH, false);
        addRuleToggle(ServerRule.TRANSCENDENCE_PERMIT, "transcendence_permit", right, top + row * 3, colWidth, buttonH, false);
        addLocalToggle(Config.AI_VISION_ENABLED, "ai_vision", left, top + row * 4, colWidth, buttonH, true);
        addRuleCycle(ServerRule.AI_VISION_INTERVAL, "ai_vision_interval", right, top + row * 4, colWidth, buttonH,
                new int[]{10, 20, 30, 60, 120, 300});
        addLocalToggle(Config.ENABLE_UPDATE_CHECKER, "update_checker", left, top + row * 5, colWidth, buttonH, false);
        addRuleToggle(ServerRule.AWAKENED_DIALOGUE, "awakened_mob_ai_dialogue", right, top + row * 5, colWidth, buttonH, false);
        addRuleToggle(ServerRule.LEAF_VANISH, "leaf_vanish", left, top + row * 6, colWidth, buttonH, false);
        addLocalToggle(Config.AI_VISION_BUBBLE_ONLY, "ai_vision_bubble_only", right, top + row * 6, colWidth, buttonH, true);
        addLocalToggle(Config.AI_VISION_SPEECH_ENABLED, "ai_vision_speech", left, top + row * 7, colWidth, buttonH, true);
        addLocalCycle(Config.SPEECH_BUBBLE_DURATION_SECONDS, "bubble_duration", right, top + row * 7, colWidth, buttonH,
                new int[]{4, 6, 8, 12, 16, 20, 30});
        addRuleToggle(ServerRule.PRANKSTER_FAKE_CHEST, "fake_chest", left, top + row * 8, colWidth, buttonH, true);
        addRuleToggle(ServerRule.POEM_ACTIONS, "poem_actions", right, top + row * 8, colWidth, buttonH, true);
        addRuleCycle(ServerRule.BATTLE_MODE_TRUST_THRESHOLD, "battle_trust_threshold", left, top + row * 9, colWidth, buttonH,
                new int[]{0, 100, 150, 200, 250, 300, 500, 1000});
        addRuleCycle(ServerRule.BATTLE_MODE_DURATION_SECONDS, "battle_duration", right, top + row * 9, colWidth, buttonH,
                new int[]{0, 60, 120, 300, 600, 1200, 1800, 3600});
        addRuleCycle(ServerRule.BATTLE_MODE_COOLDOWN_SECONDS, "battle_cooldown", left, top + row * 10, colWidth, buttonH,
                new int[]{0, 60, 120, 300, 600, 1200, 1800, 3600});

        addLocalToggle(Config.POEM_OUTLINE_ENABLED, "poem_outline", right, top + row * 10, colWidth, buttonH, true);

        int noteY = top + row * 11 + (compact ? 2 : 5);
        int statusWidth = Math.min(300, this.panelWidth - 20);
        status = addRenderableWidget(HeroTheme.button(
                this.panelLeft + (this.panelWidth - statusWidth) / 2, noteY, statusWidth, 12,
                Component.empty(), button -> ClientServerConfig.requestCurrent()));
        int doneWidth = Math.min(200, this.panelWidth - 20);
        addRenderableWidget(HeroTheme.button(
                this.panelLeft + (this.panelWidth - doneWidth) / 2, noteY + 14, doneWidth, compact ? 18 : 20,
                Component.translatableEscape("gui.done"), button -> onClose()));
        if (!querySent) {
            ClientServerConfig.requestCurrent();
            querySent = true;
        }
        refreshServerControls();
    }

    private void addRuleToggle(ServerRule rule, String key, int x, int y, int width, int height, boolean readableState) {
        Button button = addRenderableWidget(HeroTheme.button(x, y, width, height, Component.empty(), clicked -> {
            int next = ClientServerConfig.snapshot().enabled(rule) ? 0 : 1;
            ClientServerConfig.update(rule, next);
            refreshServerControls();
        }, tooltip(key)));
        serverRefreshers.add(() -> {
            Object value = !ClientServerConfig.hasSnapshot() ? "?" : readableState
                    ? stateLabel(ClientServerConfig.snapshot().enabled(rule)) : ClientServerConfig.snapshot().enabled(rule);
            button.setMessage(Component.translatableEscape(PREFIX + key, value));
            button.active = ClientServerConfig.editable();
        });
    }

    private void addRuleCycle(ServerRule rule, String key, int x, int y, int width, int height, int[] options) {
        Button button = addRenderableWidget(HeroTheme.button(x, y, width, height, Component.empty(), clicked -> {
            ClientServerConfig.update(rule, nextValue(ClientServerConfig.snapshot().value(rule), options));
            refreshServerControls();
        }, tooltip(key)));
        serverRefreshers.add(() -> {
            button.setMessage(Component.translatableEscape(PREFIX + key,
                    ClientServerConfig.hasSnapshot() ? ClientServerConfig.snapshot().value(rule) : "?"));
            button.active = ClientServerConfig.editable();
        });
    }

    private void addLocalToggle(ModConfigSpec.BooleanValue option, String key, int x, int y, int width, int height, boolean readableState) {
        addRenderableWidget(HeroTheme.button(x, y, width, height, Component.translatableEscape(PREFIX + key,
                        readableState ? stateLabel(option.get()) : option.get()), button -> {
            boolean next = !option.get();
            LocalConfigAccess.update(option, next);
            button.setMessage(Component.translatableEscape(PREFIX + key, readableState ? stateLabel(next) : next));
        }, tooltip(key)));
    }

    private void addLocalCycle(ModConfigSpec.IntValue option, String key, int x, int y, int width, int height, int[] values) {
        addRenderableWidget(HeroTheme.button(x, y, width, height, Component.translatableEscape(PREFIX + key, option.get()), button -> {
            int next = nextValue(option.get(), values);
            LocalConfigAccess.update(option, next);
            button.setMessage(Component.translatableEscape(PREFIX + key, next));
        }, tooltip(key)));
    }

    private static int nextValue(int current, int[] values) {
        for (int value : values) if (value > current) return value;
        return values[0];
    }

    private static Tooltip tooltip(String key) {
        var text = Component.translatableEscape(PREFIX + key + ".tooltip");
        if ("hero_aura".equals(key)) text.append(Component.translatableEscape(PREFIX + "restart_required").withStyle(ChatFormatting.RED));
        return Tooltip.create(text);
    }

    private void refreshServerControls() {
        serverRefreshers.forEach(Runnable::run);
        String key = ClientServerConfig.statusKey();
        status.setMessage(Component.translatableEscape(key.isEmpty() ? PREFIX + "restart_note" : key));
        status.active = key.equals(PREFIX + "server_timeout");
        status.setTooltip(Tooltip.create(Component.translatableEscape(key.isEmpty() ? PREFIX + "restart_note" : key)));
        lastRevision = ClientServerConfig.revision();
    }

    @Override
    public void tick() {
        super.tick();
        if (lastRevision != ClientServerConfig.revision()) refreshServerControls();
    }

    @Override
    public void renderBackground(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        HeroTheme.dimOverlay(guiGraphics, this.width, this.height);
    }

    @Override
    public void render(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        HeroTheme.plainPanel(guiGraphics, this.panelLeft, this.panelTop, this.panelWidth, this.panelHeight);
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, this.titleY, HeroTheme.LABEL);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private static Component stateLabel(boolean enabled) {
        return Component.translatableEscape(PREFIX + (enabled ? "state.enabled" : "state.disabled"));
    }

    @Override
    public void onClose() { this.minecraft.setScreen(this.lastScreen); }
}
