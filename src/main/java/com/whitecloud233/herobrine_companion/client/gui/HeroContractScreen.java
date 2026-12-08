package com.whitecloud233.herobrine_companion.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.herobrine_companion.network.ContractPacket;
import com.whitecloud233.herobrine_companion.network.PacketHandler;
import com.whitecloud233.herobrine_companion.world.inventory.HeroContractMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class HeroContractScreen extends AbstractContainerScreen<HeroContractMenu> {

    public HeroContractScreen(HeroContractMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(HeroTheme.button(
                this.leftPos + 48, this.topPos + 55, 80, 20,
                Component.translatable("gui.herobrine_companion.sign_contract"),
                button -> PacketHandler.sendToServer(new ContractPacket())));
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        HeroTheme.dimOverlay(guiGraphics, this.width, this.height);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        this.renderTooltip(guiGraphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        int x = (this.width - this.imageWidth) / 2;
        int y = (this.height - this.imageHeight) / 2;

        HeroTheme.plainPanel(guiGraphics, x, y, this.imageWidth, this.imageHeight);

        // 契约槽位（下界之星 + 龙息）
        drawSlotBackground(guiGraphics, x + 60, y + 25, 0x2670D8FF);
        drawSlotBackground(guiGraphics, x + 100, y + 25, 0x263E72FF);

        // 绘制半透明虚影材料提示
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.5F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (!this.menu.getSlot(0).hasItem()) {
            guiGraphics.renderFakeItem(new ItemStack(Items.NETHER_STAR), x + 60, y + 25);
        }

        if (!this.menu.getSlot(1).hasItem()) {
            guiGraphics.renderFakeItem(new ItemStack(Items.DRAGON_BREATH), x + 100, y + 25);
        }

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();

        // 绘制玩家背包的槽位背景
        for (int i = 0; i < 3; ++i) {
            for (int j = 0; j < 9; ++j) {
                drawSlotBackground(guiGraphics, x + 8 + j * 18, y + 84 + i * 18, 0);
            }
        }
        // 绘制快捷栏的槽位背景
        for (int k = 0; k < 9; ++k) {
            drawSlotBackground(guiGraphics, x + 8 + k * 18, y + 142, 0);
        }

        // 绘制标题和中间的 "+" 号
        guiGraphics.drawCenteredString(this.font, this.title, x + this.imageWidth / 2, y + 10, HeroTheme.TEXT_BRIGHT);
        guiGraphics.drawCenteredString(this.font, "+", x + 88, y + 29, HeroTheme.LABEL);
    }

    private void drawSlotBackground(GuiGraphics guiGraphics, int x, int y, int tintColor) {
        HeroTheme.drawSlot(guiGraphics, x - 1, y - 1, 18, false, false);
        if (tintColor != 0) {
            guiGraphics.fill(x, y, x + 16, y + 16, tintColor);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        // 覆盖默认方法以防止原版在默认位置渲染标题和 "Inventory" 标签
    }
}