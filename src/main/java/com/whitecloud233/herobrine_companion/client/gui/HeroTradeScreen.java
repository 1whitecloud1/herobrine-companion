package com.whitecloud233.herobrine_companion.client.gui;

import com.whitecloud233.herobrine_companion.client.gui.HeroTheme;
import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.herobrine_companion.world.inventory.HeroMerchantMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

// 【核心修改】改为继承 Screen，彻底避开 AbstractContainerScreen 的逻辑，从而让 JEI 忽略此界面
// 同时实现 MenuAccess 接口，以满足 RegisterMenuScreensEvent 的泛型要求
public class HeroTradeScreen extends Screen implements MenuAccess<HeroMerchantMenu> {
    // 配色方案
    private static final int COL_BG_MAIN    = HeroTheme.BG_MAIN;
    private static final int COL_BG_SIDE    = HeroTheme.BG_SIDE;
    private static final int COL_BORDER     = HeroTheme.BORDER;
    private static final int COL_TEXT_MAIN  = HeroTheme.TEXT;
    private static final int COL_INFO       = HeroTheme.INFO;

    // 交易条目按钮风格
    private static final int BTN_BG_NORMAL   = HeroTheme.BG_SIDE;
    private static final int BTN_BG_HOVER    = HeroTheme.HOVER;
    private static final int BTN_BG_SELECTED = HeroTheme.SELECTED;
    private static final int BTN_BORDER      = HeroTheme.BORDER;

    // 菜单引用，用于数据交互
    private final HeroMerchantMenu menu;
    // 布局参数
    protected int imageWidth = 276;
    protected int imageHeight = 166;
    protected int leftPos;
    protected int topPos;
    protected int titleLabelX = 10;
    protected int titleLabelY = 6;
    protected int inventoryLabelX = 107;
    protected int inventoryLabelY; // 动态计算

    // 我们自己的控制变量
    private int scrollOff = 0;
    private int shopItem = -1;
    private boolean isDragging;

    public HeroTradeScreen(HeroMerchantMenu menu, Inventory playerInventory, Component title) {
        super(title);
        this.menu = menu;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public HeroMerchantMenu getMenu() {
        return this.menu;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        HeroTheme.dimOverlay(guiGraphics, this.width, this.height);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        // 手动调用背景渲染
        renderBg(guiGraphics, partialTick, mouseX, mouseY);

        // 手动调用标签渲染
        renderLabels(guiGraphics, mouseX, mouseY);

        // 渲染自定义交易列表
        renderTrades(guiGraphics, mouseX, mouseY);

        // 渲染 Tooltip
        renderTradeTooltips(guiGraphics, mouseX, mouseY);

        // 渲染 Slot 物品
        for (int k = 0; k < this.menu.slots.size(); ++k) {
            net.minecraft.world.inventory.Slot slot = this.menu.slots.get(k);
            if (slot.isActive()) {
                renderSlot(guiGraphics, slot);
            }
        }

        // 【新增】渲染鼠标抓取的物品 (Carried Item)
        renderCarriedItem(guiGraphics, mouseX, mouseY);

        // 渲染 Slot 的 Tooltip
        renderSlotTooltip(guiGraphics, mouseX, mouseY);
    }

    // 渲染鼠标抓取的物品
    private void renderCarriedItem(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        ItemStack carried = this.menu.getCarried();
        if (!carried.isEmpty()) {
            guiGraphics.pose().pushPose();
            guiGraphics.pose().translate(0.0F, 0.0F, 232.0F); // 确保在最上层
            guiGraphics.renderItem(carried, mouseX - 8, mouseY - 8);
            guiGraphics.renderItemDecorations(this.font, carried, mouseX - 8, mouseY - 8);
            guiGraphics.pose().popPose();
        }
    }

    // 手动渲染 Slot
    private void renderSlot(GuiGraphics guiGraphics, net.minecraft.world.inventory.Slot slot) {
        int i = slot.x;
        int j = slot.y;
        ItemStack itemstack = slot.getItem();
        String s = null;

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 100.0F);

        // 简单的物品渲染
        int x = i + this.leftPos;
        int y = j + this.topPos;

        guiGraphics.renderItem(itemstack, x, y);
        guiGraphics.renderItemDecorations(this.font, itemstack, x, y, s);

        // 高亮鼠标悬停的 Slot
        if (isHovering(slot, this.minecraft.mouseHandler.xpos() * (double)this.minecraft.getWindow().getGuiScaledWidth() / (double)this.minecraft.getWindow().getScreenWidth(), this.minecraft.mouseHandler.ypos() * (double)this.minecraft.getWindow().getGuiScaledHeight() / (double)this.minecraft.getWindow().getScreenHeight())) {
            renderSlotHighlight(guiGraphics, x, y, 0);
        }

        guiGraphics.pose().popPose();
    }

    // 渲染 Slot 高亮
    public static void renderSlotHighlight(GuiGraphics guiGraphics, int x, int y, int blitOffset) {
        guiGraphics.fillGradient(RenderType.guiOverlay(), x, y, x + 16, y + 16, -2130706433, -2130706433, blitOffset);
    }

    private void renderSlotTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        if (this.menu.getCarried().isEmpty()) {
            net.minecraft.world.inventory.Slot hoveredSlot = findSlot(mouseX, mouseY);
            if (hoveredSlot != null && hoveredSlot.hasItem()) {
                guiGraphics.renderTooltip(this.font, hoveredSlot.getItem(), mouseX, mouseY);
            }
        }
    }

    private net.minecraft.world.inventory.Slot findSlot(double mouseX, double mouseY) {
        for(int i = 0; i < this.menu.slots.size(); ++i) {
            net.minecraft.world.inventory.Slot slot = this.menu.slots.get(i);
            if (isHovering(slot, mouseX, mouseY) && slot.isActive()) {
                return slot;
            }
        }
        return null;
    }

    private boolean isHovering(net.minecraft.world.inventory.Slot slot, double mouseX, double mouseY) {
        return this.isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY);
    }

    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        int i = this.leftPos;
        int j = this.topPos;
        mouseX -= (double)i;
        mouseY -= (double)j;
        return mouseX >= (double)(x - 1) && mouseX < (double)(x + width + 1) && mouseY >= (double)(y - 1) && mouseY < (double)(y + height + 1);
    }

    // 实现鼠标滚轮滚动逻辑
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        double delta = scrollY;
        int i = this.menu.getOffers().size();
        if (i > 7) {
            int j = i - 7;
            this.scrollOff = (int)((double)this.scrollOff - delta);
            this.scrollOff = Mth.clamp(this.scrollOff, 0, j);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // 实现鼠标拖拽滚动条逻辑
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        int i = this.menu.getOffers().size();
        if (this.isDragging) {
            // 条目 ≤7 时无滚动余量：拒绝拖拽并复位，防止 scrollOff 被 clamp 成负数
            if (i <= 7) {
                this.isDragging = false;
                return true;
            }
            int j = this.topPos + 18;
            int k = j + 139;
            int l = i - 7;
            float f = ((float)mouseY - (float)j - 13.5F) / ((float)(k - j) - 27.0F);
            f = f * (float)l + 0.5F;
            this.scrollOff = Mth.clamp((int)f, 0, l);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.isDragging = false;
        int x = this.leftPos;
        int y = this.topPos;

        // 检查点击区域：列表区域
        if (button == 0 && mouseX >= x + 5 && mouseX < x + 103 && mouseY >= y + 18 && mouseY < y + 158) {
            int index = (int)((mouseY - (y + 18)) / 20);
            if (index >= 0 && index < 7) {
                int realIndex = this.scrollOff + index;
                MerchantOffers offers = this.menu.getOffers();

                if (!offers.isEmpty() && realIndex >= 0 && realIndex < offers.size()) {
                    // 播放音效
                    this.minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));

                    // 更新选中项
                    this.shopItem = realIndex;

                    // 手动发送选择包，模拟原版行为
                    this.menu.setSelectionHint(realIndex);
                    this.minecraft.getConnection().send(new net.minecraft.network.protocol.game.ServerboundSelectTradePacket(realIndex));
                    return true;
                }
            }
        }

        // 检查点击区域：滚动条（条目 ≤7 时无滚动余量，禁止拖拽，避免 scrollOff 变负数）
        int i = this.menu.getOffers().size();
        if (i > 7 && mouseX >= x + 100 && mouseX < x + 100 + 6 && mouseY >= y + 18 && mouseY < y + 18 + 139) {
            this.isDragging = true;
        }

        // 【核心修改】处理 Slot 点击，支持 Shift、中键
        net.minecraft.world.inventory.Slot slot = findSlot(mouseX, mouseY);
        if (slot != null) {
            if (this.minecraft != null && this.minecraft.gameMode != null && this.minecraft.player != null) {
                net.minecraft.world.inventory.ClickType clickType = net.minecraft.world.inventory.ClickType.PICKUP;

                // 检测鼠标中键 (克隆物品，仅创造模式有效)
                if (button == 2) {
                    clickType = net.minecraft.world.inventory.ClickType.CLONE;
                }
                // 检测 Shift 键 (快速移动)
                else if (Screen.hasShiftDown()) {
                    clickType = net.minecraft.world.inventory.ClickType.QUICK_MOVE;
                }

                this.minecraft.gameMode.handleInventoryMouseClick(this.menu.containerId, slot.index, button, clickType, this.minecraft.player);
                return true;
            }
        }

        return super.mouseClicked(mouseX, mouseY, button);
    }

    // 【新增】处理键盘操作 (按 E 退出、快捷栏数字键交换、丢弃物品等)
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (super.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        if (this.minecraft == null || this.minecraft.player == null || this.minecraft.gameMode == null) return false;

        // 1. 恢复按 E 键（或玩家设置的背包键）关闭界面
        if (this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }

        // 获取当前鼠标悬停的 Slot 位置，用于键盘快捷操作
        double mouseX = this.minecraft.mouseHandler.xpos() * (double)this.minecraft.getWindow().getGuiScaledWidth() / (double)this.minecraft.getWindow().getScreenWidth();
        double mouseY = this.minecraft.mouseHandler.ypos() * (double)this.minecraft.getWindow().getGuiScaledHeight() / (double)this.minecraft.getWindow().getScreenHeight();
        net.minecraft.world.inventory.Slot slot = findSlot(mouseX, mouseY);

        if (slot != null) {
            // 2. 快捷键 1-9 (将物品在背包和快捷栏之间快速交换)
            if (this.minecraft.options.keyHotbarSlots != null) {
                for (int i = 0; i < 9; ++i) {
                    if (this.minecraft.options.keyHotbarSlots[i].matches(keyCode, scanCode)) {
                        this.minecraft.gameMode.handleInventoryMouseClick(this.menu.containerId, slot.index, i, net.minecraft.world.inventory.ClickType.SWAP, this.minecraft.player);
                        return true;
                    }
                }
            }

            // 3. 丢弃物品 (按 Q 丢弃一个，Ctrl+Q 丢弃一组)
            if (this.minecraft.options.keyDrop.matches(keyCode, scanCode)) {
                this.minecraft.gameMode.handleInventoryMouseClick(this.menu.containerId, slot.index, Screen.hasControlDown() ? 1 : 0, net.minecraft.world.inventory.ClickType.THROW, this.minecraft.player);
                return true;
            }
        }

        return false;
    }

    // 【新增】关闭界面时处理物品退还等逻辑
    @Override
    public void onClose() {
        super.onClose();
        // 关键：通知服务器容器已关闭，服务器会自动把交易槽和鼠标游标上抓着的物品退回玩家背包
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.closeContainer();
        }
    }

    // 必须重写 isPauseScreen
    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // 必须重写 tick 来更新 menu
    @Override
    public void tick() {
        super.tick();
        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.minecraft.player.closeContainer();
        }
    }

    private void renderTrades(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        MerchantOffers offers = this.menu.getOffers();
        if (offers.isEmpty()) return;

        int x = this.leftPos;
        int y = this.topPos;
        int startY = y + 18;

        // 背景
        for (int l = 0; l < 7; ++l) {
            int index = this.scrollOff + l;
            if (index >= offers.size()) break;

            int entryY = startY + l * 20;
            boolean isSelected = (index == this.shopItem);
            boolean isHovered = (mouseX >= x + 5 && mouseX < x + 103 && mouseY >= entryY && mouseY < entryY + 20);

            int bgColor = isSelected ? BTN_BG_SELECTED : (isHovered ? BTN_BG_HOVER : BTN_BG_NORMAL);
            int borderColor = isSelected ? HeroTheme.LABEL : (isHovered ? HeroTheme.BORDER_BRIGHT : BTN_BORDER);
            guiGraphics.fill(x + 6, entryY, x + 102, entryY + 20, bgColor);
            guiGraphics.renderOutline(x + 6, entryY, 96, 20, borderColor);
            guiGraphics.fill(x + 7, entryY + 1, x + 9, entryY + 19,
                    isSelected ? HeroTheme.LABEL : (isHovered ? HeroTheme.ACCENT_BRIGHT : HeroTheme.ACCENT));
        }

        // 物品和文字 (开启深度测试，防止重影)
        RenderSystem.enableDepthTest();
        // 稍微抬高 Z 轴，确保覆盖在刚才画的背景之上
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(0.0F, 0.0F, 5.0F);

        for (int l = 0; l < 7; ++l) {
            int index = this.scrollOff + l;
            // 双端保护：scrollOff 理论上可能残留负值，负 index 直接跳过
            if (index < 0 || index >= offers.size()) break;

            MerchantOffer offer = offers.get(index);
            ItemStack costA = offer.getCostA();
            ItemStack costB = offer.getCostB();
            ItemStack result = offer.getResult();
            int entryY = startY + l * 20;

            guiGraphics.renderItem(costA, x + 10, entryY + 2);
            guiGraphics.renderItemDecorations(this.font, costA, x + 10, entryY + 2);

            if (!costB.isEmpty()) {
                guiGraphics.renderItem(costB, x + 35, entryY + 2);
                guiGraphics.renderItemDecorations(this.font, costB, x + 35, entryY + 2);
            }

            guiGraphics.renderItem(result, x + 75, entryY + 2);
            guiGraphics.renderItemDecorations(this.font, result, x + 75, entryY + 2);

            // 绘制箭头
            guiGraphics.drawString(this.font, "->", x + 55, entryY + 6, HeroTheme.LABEL, false);

            if (offer.isOutOfStock()) {
                guiGraphics.pose().pushPose();
                guiGraphics.pose().translate(0.0F, 0.0F, 200.0F);
                guiGraphics.fill(x + 10, entryY + 10, x + 90, entryY + 11, HeroTheme.WARN);
                guiGraphics.pose().popPose();
            }
        }

        guiGraphics.pose().popPose();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        int x = this.leftPos;
        int y = this.topPos;
        int topBarHeight = 20;
        int sideBarWidth = 105;

        // 主背景
        guiGraphics.fill(x + sideBarWidth, y + topBarHeight, x + this.imageWidth, y + this.imageHeight, COL_BG_MAIN);
        guiGraphics.fill(x, y + topBarHeight, x + sideBarWidth, y + this.imageHeight, COL_BG_SIDE);
        guiGraphics.fill(x, y, x + this.imageWidth, y + topBarHeight, COL_BG_SIDE);

        guiGraphics.renderOutline(x, y, this.imageWidth, this.imageHeight, COL_BORDER);
        guiGraphics.fill(x + sideBarWidth, y + topBarHeight, x + sideBarWidth + 1, y + this.imageHeight, COL_BORDER);
        guiGraphics.fill(x, y + topBarHeight, x + this.imageWidth, y + topBarHeight + 1, COL_BORDER);

        // Neo-Constructivist 顶栏分段强调条与左侧立柱
        guiGraphics.fill(x + 1, y + 1, x + 4, y + topBarHeight, HeroTheme.ACCENT);
        guiGraphics.fill(x + 1, y + 1, x + 28, y + 3, HeroTheme.TEXT_BRIGHT);
        guiGraphics.fill(x + 28, y + 1, x + 120, y + 3, HeroTheme.ACCENT_BRIGHT);

        HeroTheme.sunken(guiGraphics, x + 5, y + 16, 98, 142);
        guiGraphics.renderOutline(x + 5, y + 16, 98, 142, COL_BORDER);

        drawSlotBackground(guiGraphics, x + 136, y + 37);
        drawSlotBackground(guiGraphics, x + 162, y + 37);
        drawSlotBackground(guiGraphics, x + 220, y + 37);

        for (int i = 0; i < 3; ++i) {
            for (int j = 0; j < 9; ++j) {
                drawSlotBackground(guiGraphics, x + 108 + j * 18, y + 84 + i * 18);
            }
        }
        for (int k = 0; k < 9; ++k) {
            drawSlotBackground(guiGraphics, x + 108 + k * 18, y + 142);
        }

        // 绘制箭头 (现在这是唯一的箭头了)
        int arrowX = x + 187;
        int arrowY = y + 37;
        drawArrow(guiGraphics, arrowX, arrowY);

        // 缺货 X 标记 (右侧)
        MerchantOffers offers = this.menu.getOffers();
        if (!offers.isEmpty() && this.shopItem >= 0 && this.shopItem < offers.size()) {
            MerchantOffer offer = offers.get(this.shopItem);
            if (offer.isOutOfStock()) {
                guiGraphics.fill(x + 212 + 35, y + 35, x + 212 + 35 + 28, y + 35 + 21, 0x60FF4658);
                guiGraphics.drawCenteredString(this.font, "X", x + 212 + 35 + 14, y + 35 + 6, HeroTheme.WARN);
            }
        }

        // 当前交易对象的信任值由菜单同步，不依赖客户端附近的实体。
        int trust = this.menu.getTrustLevel();
        int barX = x + 136;
        int barY = y + 65;
        int barWidth = 102;
        guiGraphics.drawString(this.font, "Trust: " + trust, barX, barY - 10, HeroTheme.LABEL, false);
        guiGraphics.fill(barX, barY, barX + barWidth, barY + 4, HeroTheme.SUNKEN);
        guiGraphics.renderOutline(barX, barY, barWidth, 4, HeroTheme.BORDER);
        float progress = Mth.clamp((float)trust / 100.0f, 0.0f, 1.0f);
        int color = trust < 30 ? HeroTheme.WARN : (trust < 70 ? HeroTheme.CAUTION : HeroTheme.GOOD);
        guiGraphics.fill(barX, barY, barX + (int)(barWidth * progress), barY + 4, color);

        renderCustomScroller(guiGraphics, x, y);
    }

    private void drawArrow(GuiGraphics guiGraphics, int x, int y) {
        int color = HeroTheme.LABEL;
        guiGraphics.fill(x, y + 6, x + 16, y + 10, color);
        guiGraphics.fill(x + 16, y + 2, x + 18, y + 14, color);
        guiGraphics.fill(x + 18, y + 4, x + 20, y + 12, color);
        guiGraphics.fill(x + 20, y + 6, x + 22, y + 10, color);
    }

    private void renderCustomScroller(GuiGraphics guiGraphics, int x, int y) {
        MerchantOffers offers = this.menu.getOffers();
        if (!offers.isEmpty()) {
            int i = offers.size() + 1 - 7;
            if (i > 1) {
                int i1 = Math.min(113, this.scrollOff * 113 / i);
                if (this.scrollOff == i - 1) i1 = 113;

                int scrollerX = x + 100;
                int scrollerY = y + 18 + i1;
                guiGraphics.fill(scrollerX, scrollerY, scrollerX + 6, scrollerY + 27, HeroTheme.LABEL);
                guiGraphics.renderOutline(scrollerX, scrollerY, 6, 27, HeroTheme.BORDER_BRIGHT);
            } else {
                int scrollerX = x + 100;
                int scrollerY = y + 18;
                guiGraphics.fill(scrollerX, scrollerY, scrollerX + 6, scrollerY + 27, HeroTheme.BG_SIDE);
                guiGraphics.renderOutline(scrollerX, scrollerY, 6, 27, COL_BORDER);
            }
        }
    }

    private void drawSlotBackground(GuiGraphics guiGraphics, int x, int y) {
        HeroTheme.drawSlot(guiGraphics, x, y, 18, false, false);
    }

    private void renderTradeTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        int startY = y + 18;

        MerchantOffers offers = this.menu.getOffers();
        if (!offers.isEmpty()) {
            for (int l = 0; l < 7; ++l) {
                int index = this.scrollOff + l;
                if (index >= offers.size()) break;
                int entryY = startY + l * 20;
                if (mouseX >= x + 5 && mouseX < x + 103 && mouseY >= entryY && mouseY < entryY + 20) {
                    MerchantOffer offer = offers.get(index);
                    ItemStack hoveredItem = ItemStack.EMPTY;
                    if (mouseX >= x + 10 && mouseX < x + 26 && mouseY >= entryY + 2 && mouseY < entryY + 18) {
                        hoveredItem = offer.getCostA();
                    } else if (mouseX >= x + 35 && mouseX < x + 51 && mouseY >= entryY + 2 && mouseY < entryY + 18) {
                        hoveredItem = offer.getCostB();
                    } else if (mouseX >= x + 75 && mouseX < x + 91 && mouseY >= entryY + 2 && mouseY < entryY + 18) {
                        hoveredItem = offer.getResult();
                    }
                    if (!hoveredItem.isEmpty()) {
                        guiGraphics.renderTooltip(this.font, hoveredItem, mouseX, mouseY);
                    }
                }
            }
        }
    }

    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        guiGraphics.drawString(this.font, this.title, this.leftPos + this.titleLabelX, this.topPos + this.titleLabelY, COL_TEXT_MAIN, false);
        guiGraphics.drawString(this.font, Component.translatable("container.inventory"), this.leftPos + this.inventoryLabelX, this.topPos + this.inventoryLabelY, COL_TEXT_MAIN, false);
    }
}
