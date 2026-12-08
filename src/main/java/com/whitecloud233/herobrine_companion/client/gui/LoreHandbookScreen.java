package com.whitecloud233.herobrine_companion.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * 传说残页档案馆（2D 新构成主义终端档案阅读器）。
 */
public class LoreHandbookScreen extends HeroPanelScreen {
    private final ItemStack handbook;
    private final List<String> unlockedFragments = new ArrayList<>();

    // 状态控制
    private String currentFragmentId = null;
    private int currentPage = 0;
    private List<FormattedCharSequence> cachedPageLines = new ArrayList<>();
    private int totalPages = 0;

    // 布局常量
    private static final int WIDTH = 228;
    private static final int HEIGHT = 204;
    private static final int TEXT_WIDTH = WIDTH - 36;
    private static final int LINES_PER_PAGE = 14;

    public LoreHandbookScreen(ItemStack handbook) {
        super(GameNarrator.NO_TITLE);
        this.handbook = handbook;
        loadUnlockedFragments();
    }

    private void loadUnlockedFragments() {
        CompoundTag tag = handbook.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
        if (tag != null && tag.contains("collected_fragments", 9)) {
            ListTag list = tag.getList("collected_fragments", 8);
            for (int i = 0; i < list.size(); i++) {
                unlockedFragments.add(list.getString(i));
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();
        int leftPos = (this.width - WIDTH) / 2;
        int topPos = (this.height - HEIGHT) / 2;

        if (currentFragmentId == null) {
            initIndex(leftPos, topPos);
        } else {
            initReading(leftPos, topPos);
        }
    }

    private void initIndex(int leftPos, int topPos) {
        int startY = topPos + 32;
        int buttonHeight = 20;
        int rowPitch = 23;
        int itemsPerPage = 6;
        int indexStart = currentPage * itemsPerPage;
        int indexEnd = Math.min(indexStart + itemsPerPage, 11);

        for (int i = indexStart; i < indexEnd; i++) {
            int fragmentNum = i + 1;
            String id = "fragment_" + fragmentNum;
            boolean unlocked = unlockedFragments.contains(id);

            String titleKey = "lore.herobrine_companion." + id + ".title";
            Component rawText = unlocked
                    ? Component.translatable(titleKey)
                    : Component.translatable("gui.herobrine_companion.lore_handbook.locked");
            String clipped = HeroTheme.clip(this.font, rawText.getString(), WIDTH - 48);

            HeroTheme.HeroButton btn = HeroTheme.button(
                    leftPos + 14, startY + (i - indexStart) * rowPitch,
                    WIDTH - 28, buttonHeight,
                    Component.literal(clipped),
                    button -> openFragment(id));
            btn.active = unlocked;
            this.addRenderableWidget(btn);
        }

        int footerY = topPos + HEIGHT - 26;
        if (currentPage > 0) {
            this.addRenderableWidget(HeroTheme.button(
                    leftPos + 14, footerY, 26, 18,
                    Component.literal("<"),
                    button -> {
                        this.currentPage--;
                        this.init();
                    }));
        }

        if (indexEnd < 11) {
            this.addRenderableWidget(HeroTheme.button(
                    leftPos + WIDTH - 40, footerY, 26, 18,
                    Component.literal(">"),
                    button -> {
                        this.currentPage++;
                        this.init();
                    }));
        }
    }

    private void initReading(int leftPos, int topPos) {
        int footerY = topPos + HEIGHT - 26;
        this.addRenderableWidget(HeroTheme.button(
                leftPos + 14, footerY, 64, 18,
                Component.translatable("gui.herobrine_companion.back"),
                button -> {
                    this.currentFragmentId = null;
                    this.currentPage = 0;
                    this.cachedPageLines.clear();
                    this.init();
                }));

        if (this.totalPages > 1) {
            if (this.currentPage > 0) {
                this.addRenderableWidget(HeroTheme.button(
                        leftPos + WIDTH - 70, footerY, 26, 18,
                        Component.literal("<"),
                        button -> {
                            this.currentPage--;
                            this.init();
                        }));
            }

            if (this.currentPage < this.totalPages - 1) {
                this.addRenderableWidget(HeroTheme.button(
                        leftPos + WIDTH - 40, footerY, 26, 18,
                        Component.literal(">"),
                        button -> {
                            this.currentPage++;
                            this.init();
                        }));
            }
        }
    }

    private void openFragment(String id) {
        this.currentFragmentId = id;
        this.currentPage = 0;

        String bodyKey = "lore.herobrine_companion." + id + ".body";
        String titleKey = "lore.herobrine_companion." + id + ".title";

        Component title = Component.translatable(titleKey)
                .withStyle(style -> style.withBold(true).withColor(HeroTheme.LABEL));
        Component body = Component.translatable(bodyKey)
                .withStyle(style -> style.withColor(HeroTheme.TEXT));

        this.cachedPageLines = new ArrayList<>();
        this.cachedPageLines.addAll(this.font.split(title, TEXT_WIDTH));
        this.cachedPageLines.add(FormattedCharSequence.EMPTY);
        this.cachedPageLines.addAll(this.font.split(body, TEXT_WIDTH));

        this.totalPages = Math.max(1, Mth.ceil((float) this.cachedPageLines.size() / LINES_PER_PAGE));
        this.init();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableDepthTest();

        int leftPos = (this.width - WIDTH) / 2;
        int topPos = (this.height - HEIGHT) / 2;

        HeroTheme.plainPanel(guiGraphics, leftPos, topPos, WIDTH, HEIGHT);

        if (currentFragmentId != null) {
            renderReading(guiGraphics, leftPos, topPos);
        } else {
            guiGraphics.drawCenteredString(this.font,
                    Component.translatable("gui.herobrine_companion.lore_handbook_title"),
                    leftPos + WIDTH / 2, topPos + 10, HeroTheme.LABEL);
            HeroTheme.divider(guiGraphics, leftPos + 14, leftPos + WIDTH - 14, topPos + 24);
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private void renderReading(GuiGraphics guiGraphics, int leftPos, int topPos) {
        if (currentFragmentId == null || cachedPageLines.isEmpty()) return;

        String pageStr = (this.currentPage + 1) + " / " + this.totalPages;
        guiGraphics.drawCenteredString(this.font, pageStr, leftPos + WIDTH / 2, topPos + 10, HeroTheme.LABEL);
        HeroTheme.divider(guiGraphics, leftPos + 14, leftPos + WIDTH - 14, topPos + 24);

        int boxLeft = leftPos + 12;
        int boxTop = topPos + 28;
        int boxWidth = WIDTH - 24;
        int boxHeight = HEIGHT - 60;
        HeroTheme.sunken(guiGraphics, boxLeft, boxTop, boxWidth, boxHeight);
        guiGraphics.renderOutline(boxLeft, boxTop, boxWidth, boxHeight, HeroTheme.BORDER);

        this.currentPage = Mth.clamp(this.currentPage, 0, Math.max(0, this.totalPages - 1));

        int startLine = this.currentPage * LINES_PER_PAGE;
        int endLine = Math.min(startLine + LINES_PER_PAGE, cachedPageLines.size());

        int yOffset = boxTop + 6;
        for (int i = startLine; i < endLine; i++) {
            guiGraphics.drawString(this.font, cachedPageLines.get(i), boxLeft + 6, yOffset, HeroTheme.TEXT, false);
            yOffset += 10;
        }
    }
}
