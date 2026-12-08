package com.whitecloud233.modid.herobrine_companion.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import javax.annotation.Nullable;

/**
 * Herobrine 界面统一视觉规范（Neo-Constructivist 新构成主义，以 {@link HeroScreen} 配色体系为准）。
 *
 * <p>主界面的 3D 透视歪斜仅保留给首页入口；其余功能性页面严格采用冷静、清晰、高可读性的 2D 几何排版，
 * 通过深海黑曜石底色、克莱因蓝结构立柱、混凝土白分割线与冰青标签统一视觉，同时提供无状态绘制原语
 * 与脱钩自 {@link HeroScreen} 的 {@link HeroButton} 工厂。</p>
 */
public final class HeroTheme {

    // ---- Neo-Constructivist 核心色板 ----
    /** 主内容区底色（深渊黑曜石蓝）。 */
    public static final int BG_MAIN = 0xFF060B18;
    /** 主内容区底色（半透明，用于看得见世界背景的浮层面板）。 */
    public static final int BG_MAIN_TRANSLUCENT = 0xEA060B18;
    /** 侧栏 / 顶栏 / 底栏 / 控件常态底色（深石板藏青）。 */
    public static final int BG_SIDE = 0xFF0C152B;
    /** 面板与控件默认钢蓝描边。 */
    public static final int BORDER = 0xFF233F78;
    /** 悬停 / 激活态亮克莱因蓝描边。 */
    public static final int BORDER_BRIGHT = 0xFF3E72FF;
    /** 正文文字（冷混凝土灰白）。 */
    public static final int TEXT = 0xFFDCE6F7;
    /** 高亮标题 / 悬停文字（纯混凝土白）。 */
    public static final int TEXT_BRIGHT = 0xFFF2F6FF;
    /** 字段名 / 小节标题（冰青）。 */
    public static final int LABEL = 0xFF70D8FF;
    /** 次级字段名 / 辅助数据（浅克莱因紫蓝）。 */
    public static final int VALUE = 0xFF8AAEFF;
    /** 字段值 / 状态提示（赛博翡翠绿）。 */
    public static final int INFO = 0xFF4AE29A;
    /** 构成主义结构主强调色（国际克莱因蓝）。 */
    public static final int ACCENT = 0xFF1448FF;
    /** 高亮克莱因蓝（分割条 / 激活边）。 */
    public static final int ACCENT_BRIGHT = 0xFF3E72FF;
    /** 内嵌深色块（编辑区 / 列表底 / 槽位底）。 */
    public static final int SUNKEN = 0xFF030712;
    /** 悬停高亮底色。 */
    public static final int HOVER = 0xFF13244A;
    /** 选中行 / 当前开关激活底色。 */
    public static final int SELECTED = 0xFF1A3778;
    /** 警告 / 危险操作（构成主义猩红）。 */
    public static final int WARN = 0xFFFF4658;
    /** 成功 / 在线绿（赛博翡翠绿）。 */
    public static final int GOOD = 0xFF4AE29A;
    /** 警戒 / 关键令牌金。 */
    public static final int CAUTION = 0xFFFFD84A;
    /** 不可用 / 占位冷灰蓝。 */
    public static final int DISABLED = 0xFF566B96;
    /** 输入框聚焦边框（冰青锐边）。 */
    public static final int FOCUS = 0xFF70D8FF;
    /** 二次确认与模态弹窗的世界压暗遮罩。 */
    public static final int DIM = 0xC003060E;

    /** 顶部标题栏高度（HeroScreen 的 topBarHeight）。 */
    public static final int TITLE_BAR_HEIGHT = 25;
    /** 底部操作栏高度（HeroScreen 的 bottomBarHeight）。 */
    public static final int FOOTER_HEIGHT = 20;
    /** 标题栏左侧强调块宽度。 */
    private static final int TITLE_ACCENT_WIDTH = 140;

    private HeroTheme() {
    }

    /** 面板几何：外层框 + 标题栏 + 底部栏。 */
    public record Frame(int left, int top, int width, int height) {
        /** 内容区左边界（留 5px 内边距）。 */
        public int contentLeft() {
            return this.left + 5;
        }

        /** 内容区上边界（标题栏下 5px）。 */
        public int contentTop() {
            return this.top + TITLE_BAR_HEIGHT + 5;
        }

        /** 内容区宽度（左右各 5px 内边距）。 */
        public int contentWidth() {
            return Math.max(1, this.width - 10);
        }

        /** 内容区下边界（底部栏上 5px）。 */
        public int contentBottom() {
            return this.top + this.height - FOOTER_HEIGHT - 5;
        }

        /** 内容区高度。 */
        public int contentHeight() {
            return Math.max(1, this.contentBottom() - this.contentTop());
        }

        /** 底部栏按钮的 Y（按钮高 16，垂直居中于底栏）。 */
        public int footerButtonY() {
            return this.top + this.height - FOOTER_HEIGHT + 2;
        }

        /** 水平中心。 */
        public int centerX() {
            return this.left + this.width / 2;
        }
    }

    /**
     * 按窗口钳制出居中的面板几何。
     *
     * @param baseWidth   设计宽度
     * @param baseHeight  设计高度
     * @param minWidth    允许压缩到的最小宽度
     * @param minHeight   允许压缩到的最小高度
     * @param screenWidth  当前窗口宽
     * @param screenHeight 当前窗口高
     */
    public static Frame frame(int screenWidth, int screenHeight, int baseWidth, int baseHeight,
                              int minWidth, int minHeight, int margin) {
        int availableWidth = Math.max(1, screenWidth - margin * 2);
        int availableHeight = Math.max(1, screenHeight - margin * 2);
        int width = clampPanel(baseWidth, minWidth, availableWidth);
        int height = clampPanel(baseHeight, minHeight, availableHeight);
        int left = Math.max(margin, (screenWidth - width) / 2);
        int top = Math.max(margin, (screenHeight - height) / 2);
        return new Frame(left, top, width, height);
    }

    /** 优先取设计尺寸，窗口不够时退到最小尺寸，再不够就让位给可用空间。 */
    private static int clampPanel(int base, int min, int available) {
        int preferred = Math.min(base, available);
        return Math.max(Math.min(min, available), preferred);
    }

    /**
     * 「最小值 / 最大值 / 可用空间」三选一的钳制原语。
     *
     * <p>{@link #frame} 用它算面板宽高；页面内算内容区宽度（没有设计尺寸概念）时也直接用它，
     * 不必再各写一份 {@code Math.max(Math.min(...))}。</p>
     */
    public static int clampToAvailable(int min, int max, int available) {
        int clamped = Math.min(max, available);
        return Math.max(Math.min(min, available), clamped);
    }

    /**
     * 绘制面板：底色、外框、顶部标题栏、标题文字与蓝色强调条、底部操作栏。
     *
     * <p>与 HeroScreen 的层叠顺序一致：先铺满底色，再压上侧栏色块，
     * 最后描边，保证边框永远压在最上层不被内容盖住。</p>
     */
    public static void panel(GuiGraphics graphics, Font font, Frame frame, Component title) {
        // 主内容区
        graphics.fill(frame.left(), frame.top(), frame.left() + frame.width(), frame.top() + frame.height(), BG_MAIN);
        // 顶部标题栏 + 底部操作栏
        graphics.fill(frame.left(), frame.top(), frame.left() + frame.width(), frame.top() + TITLE_BAR_HEIGHT, BG_SIDE);
        graphics.fill(frame.left(), frame.top() + frame.height() - FOOTER_HEIGHT,
                frame.left() + frame.width(), frame.top() + frame.height(), BG_SIDE);
        // 外框 + 标题栏/内容区/底栏之间的分隔线
        graphics.renderOutline(frame.left(), frame.top(), frame.width(), frame.height(), BORDER);
        int dividerRight = frame.left() + frame.width() - 1;
        graphics.fill(frame.left() + 1, frame.top() + TITLE_BAR_HEIGHT, dividerRight, frame.top() + TITLE_BAR_HEIGHT + 1, BORDER);
        graphics.fill(frame.left() + 1, frame.top() + frame.height() - FOOTER_HEIGHT - 1,
                dividerRight, frame.top() + frame.height() - FOOTER_HEIGHT, BORDER);
        // 构成主义结构：左侧克莱因竖柱 + 顶部白蓝分段强调条 + 右端冰青基准点
        graphics.fill(frame.left() + 1, frame.top() + 1, frame.left() + 4, frame.top() + TITLE_BAR_HEIGHT, ACCENT);
        int accentWidth = Math.min(TITLE_ACCENT_WIDTH, Math.max(60, frame.width() - 20));
        int whiteWidth = Math.min(28, accentWidth / 4);
        graphics.fill(frame.left() + 1, frame.top() + 1, frame.left() + 1 + whiteWidth, frame.top() + 3, TEXT_BRIGHT);
        graphics.fill(frame.left() + 1 + whiteWidth, frame.top() + 1, frame.left() + 1 + accentWidth, frame.top() + 3, ACCENT_BRIGHT);
        if (frame.width() > 24) {
            graphics.fill(frame.left() + frame.width() - 6, frame.top() + 11, frame.left() + frame.width() - 3, frame.top() + 14, LABEL);
        }
        // 标题
        if (title != null) {
            graphics.drawString(font, title, frame.left() + 9, frame.top() + 8, TEXT_BRIGHT, false);
        }
    }

    /**
     * 绘制「扁平面板」：深渊黑曜石底色 + 钢蓝描边 + 轻量化构成主义角标。
     *
     * @param background 底色（需要半透明时传 {@link #BG_MAIN_TRANSLUCENT}）
     */
    public static void plainPanel(GuiGraphics graphics, int left, int top, int width, int height, int background) {
        graphics.fill(left, top, left + width, top + height, background);
        graphics.renderOutline(left, top, width, height, BORDER);
        if (width > 12 && height > 8) {
            int pylonHeight = Math.min(height - 2, 22);
            graphics.fill(left + 1, top + 1, left + 3, top + 1 + pylonHeight, ACCENT);
            int topRule = Math.min(width - 2, Math.max(24, width / 3));
            int whiteSeg = Math.min(12, topRule / 3);
            graphics.fill(left + 1, top + 1, left + 1 + whiteSeg, top + 2, TEXT_BRIGHT);
            graphics.fill(left + 1 + whiteSeg, top + 1, left + 1 + topRule, top + 2, ACCENT_BRIGHT);
        }
    }

    /**
     * 警示类确认弹窗面板（猩红描边 + 猩红左侧结构竖柱）。
     */
    public static void alertPanel(GuiGraphics graphics, int left, int top, int width, int height, int background) {
        graphics.fill(left, top, left + width, top + height, background);
        graphics.renderOutline(left, top, width, height, WARN);
        if (width > 12 && height > 8) {
            int pylonHeight = Math.min(height - 2, 26);
            graphics.fill(left + 1, top + 1, left + 4, top + 1 + pylonHeight, WARN);
            int topRule = Math.min(width - 2, Math.max(28, width / 3));
            int whiteSeg = Math.min(14, topRule / 3);
            graphics.fill(left + 1, top + 1, left + 1 + whiteSeg, top + 2, TEXT_BRIGHT);
            graphics.fill(left + 1 + whiteSeg, top + 1, left + 1 + topRule, top + 2, WARN);
        }
    }

    /** 扁平面板，使用标准不透明底色。 */
    public static void plainPanel(GuiGraphics graphics, int left, int top, int width, int height) {
        plainPanel(graphics, left, top, width, height, BG_MAIN);
    }

    /** 扁平面板 + 顶部居中标题。 */
    public static void plainPanel(GuiGraphics graphics, Font font,
                                  int left, int top, int width, int height, Component title) {
        plainPanel(graphics, font, left, top, width, height, BG_MAIN, title);
    }

    /** 扁平面板（指定底色）+ 顶部居中标题。 */
    public static void plainPanel(GuiGraphics graphics, Font font,
                                  int left, int top, int width, int height, int background, @Nullable Component title) {
        plainPanel(graphics, left, top, width, height, background);
        if (title != null) {
            graphics.drawCenteredString(font, title, left + width / 2, top + 12, LABEL);
        }
    }

    /** 表单字段名（冰青标签）。 */
    public static void fieldLabel(GuiGraphics graphics, Font font, int x, int y, Component label) {
        graphics.drawString(font, label, x, y, LABEL, false);
    }

    /** 小节标题 + 细底分割线（适合功能面板分段）。 */
    public static void sectionHeader(GuiGraphics graphics, Font font, int x, int y, int width, Component title) {
        graphics.drawString(font, title, x, y, LABEL, false);
        divider(graphics, x, x + width, y + 11);
    }

    /** 深色内嵌区块（编辑区 / 列表容器 / 预览舞台）。 */
    public static void sunken(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, SUNKEN);
    }

    /** 细分割线。 */
    public static void divider(GuiGraphics graphics, int x1, int x2, int y) {
        graphics.fill(x1, y, x2, y + 1, BORDER);
    }

    /** 控件物品/皮肤预览槽位（深底 + 选中/悬停构筑框 + 右上角像素刻度）。 */
    public static void drawSlot(GuiGraphics graphics, int x, int y, int size, boolean selected, boolean hovered) {
        int bg = selected ? SELECTED : (hovered ? HOVER : SUNKEN);
        int border = selected ? LABEL : (hovered ? BORDER_BRIGHT : BORDER);
        graphics.fill(x, y, x + size, y + size, bg);
        graphics.renderOutline(x, y, size, size, border);
        if (selected) {
            graphics.fill(x + 1, y + 1, x + 3, y + size - 1, ACCENT_BRIGHT);
        }
    }

    /**
     * 输入框的主题描边。
     *
     * <p>保留 EditBox 原版 {@code bordered=true} 的垂直居中排版，并在外部覆写主题钢蓝/冰青边框。</p>
     */
    public static void outlineInput(GuiGraphics graphics, int x, int y, int width, int height,
                                    boolean focused, boolean editable) {
        int border = focused && editable ? FOCUS : BORDER;
        graphics.renderOutline(x - 1, y - 1, width + 2, height + 2, border);
        graphics.renderOutline(x - 2, y - 2, width + 4, height + 4, BG_MAIN);
        if (focused && editable && height > 2) {
            graphics.fill(x - 1, y - 1, x + 1, y + height + 1, ACCENT_BRIGHT);
        }
    }

    /**
     * 把已排队的批次立刻提交。
     */
    public static void flush(GuiGraphics graphics) {
        graphics.flush();
        RenderSystem.enableBlend();
    }

    /**
     * 统一的"下拉/浮层"外框：先 flush 旧批次，再铺不透明深底 + 克莱因描边。
     */
    public static void overlay(GuiGraphics graphics, int x, int y, int width, int height) {
        flush(graphics);
        graphics.fill(x, y, x + width, y + height, SUNKEN);
        graphics.renderOutline(x, y, width, height, BORDER_BRIGHT);
    }

    /** 浮层里一行的高亮底色与左侧构成主义竖条。 */
    public static void overlayRow(GuiGraphics graphics, int x, int y, int width, int height,
                                  boolean selected, boolean hovered) {
        if (selected) {
            graphics.fill(x, y, x + width, y + height, SELECTED);
            graphics.fill(x, y, x + 2, y + height, LABEL);
        } else if (hovered) {
            graphics.fill(x, y, x + width, y + height, HOVER);
            graphics.fill(x, y, x + 2, y + height, ACCENT_BRIGHT);
        }
    }

    /**
     * 竖滚动条（Neo-Constructivist 统一样式）。
     */
    public static void scrollbar(GuiGraphics graphics, int trackX, int trackY, int trackHeight,
                                 int thumbY, int thumbHeight, boolean active) {
        graphics.fill(trackX, trackY, trackX + HeroScrollbar.DEFAULT_WIDTH, trackY + trackHeight, SUNKEN);
        if (thumbY >= 0) {
            graphics.fill(trackX, thumbY, trackX + HeroScrollbar.DEFAULT_WIDTH, thumbY + thumbHeight,
                    active ? LABEL : VALUE);
        }
    }

    // ---- 按钮与滑块无状态绘制原语（低耦合：各屏幕无需引用 HeroScreen） ----

    /** 绘制标准 2D 新构成主义按钮。 */
    public static void drawButton(GuiGraphics graphics, Font font, int x, int y, int width, int height,
                                  Component message, boolean hovered, boolean active, boolean selected) {
        drawButton(graphics, font, x, y, width, height, message, hovered, active, selected, false);
    }

    /** 绘制标准 / 危险操作按钮（危险按钮使用猩红结构竖柱）。 */
    public static void drawButton(GuiGraphics graphics, Font font, int x, int y, int width, int height,
                                  Component message, boolean hovered, boolean active, boolean selected, boolean danger) {
        int bg = !active ? SUNKEN : (selected ? SELECTED : (hovered ? HOVER : BG_SIDE));
        int border = !active ? BORDER : (danger && hovered ? WARN : ((hovered || selected) ? BORDER_BRIGHT : BORDER));
        graphics.fill(x, y, x + width, y + height, bg);
        graphics.renderOutline(x, y, width, height, border);
        if (width > 6 && height > 4) {
            int pylonWidth = selected ? 3 : 2;
            int pylonColor = !active ? BORDER : (danger ? WARN : ((selected || hovered) ? LABEL : ACCENT));
            graphics.fill(x + 1, y + 1, x + 1 + pylonWidth, y + height - 1, pylonColor);
        }
        if (active && (hovered || selected) && width > 14 && height > 4) {
            graphics.fill(x + width - 7, y + 1, x + width - 1, y + 2, danger ? WARN : TEXT_BRIGHT);
        }
        int textColor = !active ? DISABLED : ((hovered || selected) ? TEXT_BRIGHT : TEXT);
        graphics.drawCenteredString(font, message, x + width / 2, y + (height - 8) / 2, textColor);
    }

    /** 绘制自定义横滑块（替代原版灰色滑块材质）。 */
    public static void drawSlider(GuiGraphics graphics, Font font, int x, int y, int width, int height,
                                  Component message, double ratio, boolean hovered, boolean active) {
        double clamped = Math.max(0.0, Math.min(1.0, ratio));
        int bg = active ? BG_SIDE : SUNKEN;
        int border = active && hovered ? BORDER_BRIGHT : BORDER;
        graphics.fill(x, y, x + width, y + height, bg);
        graphics.renderOutline(x, y, width, height, border);
        int innerWidth = Math.max(0, width - 2);
        int fillWidth = (int) Math.round(innerWidth * clamped);
        if (fillWidth > 0 && height > 2) {
            graphics.fill(x + 1, y + 1, x + 1 + fillWidth, y + height - 1, hovered ? SELECTED : ACCENT);
        }
        if (width > 6 && height > 4) {
            int thumbCenter = x + 2 + (int) Math.round(Math.max(0, width - 5) * clamped);
            int thumbColor = !active ? DISABLED : (hovered ? TEXT_BRIGHT : LABEL);
            graphics.fill(thumbCenter - 1, y + 1, thumbCenter + 2, y + height - 1, thumbColor);
        }
        int textColor = !active ? DISABLED : (hovered ? TEXT_BRIGHT : TEXT);
        graphics.drawCenteredString(font, message, x + width / 2, y + (height - 8) / 2, textColor);
    }

    /** 创建与 HeroScreen 解耦的主题按钮。 */
    public static HeroButton button(int x, int y, int width, int height, Component message, Button.OnPress onPress) {
        return new HeroButton(x, y, width, height, message, onPress, null);
    }

    /** 创建带悬浮提示的主题按钮。 */
    public static HeroButton button(int x, int y, int width, int height, Component message, Button.OnPress onPress,
                                    @Nullable Tooltip tooltip) {
        return new HeroButton(x, y, width, height, message, onPress, tooltip);
    }

    /** 创建危险操作主题按钮（如重置 / 断开 / 删除）。 */
    public static HeroButton dangerButton(int x, int y, int width, int height, Component message, Button.OnPress onPress) {
        HeroButton btn = new HeroButton(x, y, width, height, message, onPress, null);
        btn.setDanger(true);
        return btn;
    }

    /** 2D 新构成主义标准按钮控件，与 {@link HeroScreen} 解耦。 */
    public static class HeroButton extends Button {
        private boolean selected;
        private boolean danger;

        public HeroButton(int x, int y, int width, int height, Component message, OnPress onPress,
                          @Nullable Tooltip tooltip) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION);
            if (tooltip != null) {
                this.setTooltip(tooltip);
            }
        }

        public HeroButton setSelected(boolean selected) {
            this.selected = selected;
            return this;
        }

        public boolean isSelected() {
            return this.selected;
        }

        public HeroButton setDanger(boolean danger) {
            this.danger = danger;
            return this;
        }

        @Override
        public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            drawButton(guiGraphics, Minecraft.getInstance().font,
                    this.getX(), this.getY(), this.width, this.height,
                    this.getMessage(), this.isHoveredOrFocused(), this.active, this.selected, this.danger);
        }
    }

    /** 按像素宽度截断，超出补省略号。 */
    public static String clip(Font font, String text, int maxWidth) {
        if (text == null || text.isEmpty() || maxWidth <= 0) {
            return "";
        }
        if (font.width(text) <= maxWidth) {
            return text;
        }
        int ellipsisWidth = font.width("…");
        return font.plainSubstrByWidth(text, Math.max(1, maxWidth - ellipsisWidth)) + "…";
    }

    /**
     * 按字符数截断，超出补省略号（用于固定宽度等宽/日志类文本，字符数与像素宽度近似线性）。
     *
     * <p>与 {@link #clip} 的区别：这里不查字体，调用方已知一字符≈固定像素的场景
     * （调试日志、单行摘要）用它更省，且不会因西文/中文混排宽度差而抖动。</p>
     */
    public static String clipChars(String text, int maxChars) {
        if (text == null || text.isEmpty() || maxChars <= 0) {
            return "";
        }
        return text.length() <= maxChars ? text : text.substring(0, maxChars) + "…";
    }

    /**
     * 二次确认弹窗的背景：整屏压暗。
     *
     * <p>确认弹窗浮在世界之上，既不能保留原版模糊（读不清），也不该全空（和世界糊在一起），
     * 因此统一走半透明黑。</p>
     */
    public static void dimOverlay(GuiGraphics graphics, int width, int height) {
        graphics.fill(0, 0, width, height, DIM);
    }
}
