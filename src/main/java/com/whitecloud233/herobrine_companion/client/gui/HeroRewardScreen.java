package com.whitecloud233.herobrine_companion.client.gui;

import com.whitecloud233.herobrine_companion.client.gui.HeroTheme;
import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.event.HeroRewards;
import com.whitecloud233.herobrine_companion.client.network.ClientHeroContent;
import com.whitecloud233.herobrine_companion.network.ClaimRewardPacket;
import com.whitecloud233.herobrine_companion.network.PacketHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class HeroRewardScreen extends HeroPanelScreen {
    private final int entityId;
    private HeroEntity hero;
    private long contentRevision;
    private long rewardsRevision;
    private int trustLevel;
    private static final int PANEL_WIDTH = 300;
    private static final int PANEL_HEIGHT = 200;
    
    // 滚动相关
    private float scrollOffset = 0;
    private boolean isScrolling = false;
    private static final int ITEM_HEIGHT = 25; // 每行高度
    private static final int LIST_TOP_MARGIN = 30;
    private static final int LIST_BOTTOM_MARGIN = 30;
    
    // 缓存按钮以便在滚动时调整位置
    private final List<RewardButton> rewardButtons = new ArrayList<>();

    public HeroRewardScreen(int entityId) {
        super(Component.translatable("gui.herobrine_companion.rewards_title"));
        this.entityId = entityId;
    }

    /** 面板几何：宽高钳制到窗口内，居中。返回 {startX, startY, w, h}。 */
    private int[] panelDims() {
        HeroTheme.Frame frame = HeroTheme.frame(this.width, this.height,
                PANEL_WIDTH, PANEL_HEIGHT, 240, 160, 8);
        return new int[]{frame.left(), frame.top(), frame.width(), frame.height()};
    }

    @Override
    protected void init() {
        super.init();
        this.hero = null;
        if (this.minecraft.level != null) {
            Entity entity = this.minecraft.level.getEntity(this.entityId);
            if (entity instanceof HeroEntity h) {
                this.hero = h;
            }
        }

        int[] dims = panelDims();
        int startX = dims[0];
        int startY = dims[1];
        int panelW = dims[2];
        int panelH = dims[3];

        contentRevision = ClientHeroContent.revision();
        rewardsRevision = hero != null ? hero.getClaimedRewardsRevision() : -1L;
        trustLevel = hero != null ? hero.getTrustLevel() : Integer.MIN_VALUE;
        rewardButtons.clear();
        
        // 初始化按钮，但不添加到 Screen 的 renderables 中（我们手动渲染和处理）
        // 或者添加到 renderables 但在 render 中手动控制可见性和位置
        // 这里我们选择：添加到 renderables，但在 render 中更新它们的 Y 坐标，并根据裁剪区域设置 visible
        
        int index = 0;
        for (HeroRewards.Reward reward : ClientHeroContent.rewards()) {
            boolean unlocked = hero != null && hero.getTrustLevel() >= reward.requiredTrust;
            boolean claimed = hero != null && hero.hasClaimedReward(reward.id);

            RewardButton btn = new RewardButton(startX + panelW - 100, 0, 80, 20,
                Component.translatable(claimed ? "gui.herobrine_companion.claimed" : (unlocked ? "gui.herobrine_companion.claim" : "gui.herobrine_companion.locked")), 
                button -> requestReward(reward, button),
                Tooltip.create(Component.translatable("gui.herobrine_companion.reward_tooltip", reward.requiredTrust)),
                index
            );
            
            btn.active = unlocked && !claimed;
            this.addRenderableWidget(btn);
            rewardButtons.add(btn);
            
            index++;
        }

        this.addRenderableWidget(HeroTheme.button(
                startX + panelW / 2 - 40, startY + panelH - 25, 80, 20,
                Component.translatable("gui.back"), button -> {
                    this.onClose();
                    Minecraft.getInstance().setScreen(new HeroScreen(this.entityId));
                }));
    }

    private boolean needsStateRefresh() {
        Entity current = this.minecraft.level.getEntity(this.entityId);
        HeroEntity currentHero = current instanceof HeroEntity value ? value : null;
        return currentHero != hero || contentRevision != ClientHeroContent.revision()
                || (hero != null && (rewardsRevision != hero.getClaimedRewardsRevision()
                || trustLevel != hero.getTrustLevel()));
    }

    private void requestReward(HeroRewards.Reward reward, Button button) {
        if (hero != null && hero.getTrustLevel() >= reward.requiredTrust && !hero.hasClaimedReward(reward.id)) {
            PacketHandler.sendToServer(new ClaimRewardPacket(this.entityId, reward.id));
            // Keep the current label until the server confirms the result.
            button.active = false;
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        HeroTheme.dimOverlay(guiGraphics, this.width, this.height);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft == null || this.minecraft.level == null) return;
        if (needsStateRefresh()) { clearWidgets(); init(); }
        
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        
        int[] dims = panelDims();
        int startX = dims[0];
        int startY = dims[1];
        int panelW = dims[2];
        int panelH = dims[3];

        // 绘制背景
        HeroTheme.plainPanel(guiGraphics, startX, startY, panelW, panelH);

        // 标题
        guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, startY + 10, HeroTheme.LABEL);

        // --- 滚动列表区域 ---
        int listX = startX + 10;
        int listY = startY + LIST_TOP_MARGIN;
        int listWidth = panelW - 20;
        int listHeight = panelH - LIST_TOP_MARGIN - LIST_BOTTOM_MARGIN;
        
        int contentHeight = ClientHeroContent.rewards().size() * ITEM_HEIGHT;
        int maxScroll = Math.max(0, contentHeight - listHeight);
        
        // 限制滚动范围
        this.scrollOffset = Mth.clamp(this.scrollOffset, 0, maxScroll);

        // 启用裁剪 (Scissor Test)
        // 注意：enableScissor 使用的是窗口坐标，Y轴向上，需要转换
        double scale = this.minecraft.getWindow().getGuiScale();
        int scissorX = (int) (listX * scale);
        int scissorY = (int) ((this.height - (listY + listHeight)) * scale);
        int scissorW = (int) (listWidth * scale);
        int scissorH = (int) (listHeight * scale);
        
        RenderSystem.enableScissor(scissorX, scissorY, scissorW, scissorH);

        // 渲染列表内容
        int currentY = (int) (listY - scrollOffset);
        
        int index = 0;
        for (HeroRewards.Reward reward : ClientHeroContent.rewards()) {
            // 优化：只渲染可见范围内的条目
            if (currentY + ITEM_HEIGHT > listY && currentY < listY + listHeight) {
                int itemX = listX;
                
                // 渲染物品图标
                for (ItemStack item : reward.items) {
                    guiGraphics.renderItem(item, itemX, currentY + 2);
                    guiGraphics.renderItemDecorations(this.font, item, itemX, currentY + 2);
                    
                    // Tooltip 处理 (需要加上裁剪区域判断，防止在区域外显示)
                    if (isHovering(itemX, currentY + 2, 16, 16, mouseX, mouseY) && 
                        mouseY >= listY && mouseY <= listY + listHeight) {
                        // 延迟渲染 Tooltip，避免被裁剪
                        // 这里我们先不渲染，等裁剪结束后再渲染
                        // 或者使用 guiGraphics.renderTooltip，它通常会处理得比较好，但在 Scissor 下可能会被剪掉
                        // 最好的做法是记录下要渲染的 Tooltip，最后统一渲染。
                        // 但为了简单，我们先直接渲染，看看效果。如果被剪掉，再改。
                        // 实际上 renderTooltip 会在最上层绘制，不受 Scissor 影响（通常）。
                        // 但是 Scissor 是 GL 级别的，会影响所有绘制。
                        // 所以我们需要在 disableScissor 后再绘制 Tooltip。
                    }
                    
                    itemX += 18;
                }
                
                if (reward.items.size() == 1) {
                    guiGraphics.drawString(this.font, reward.items.get(0).getHoverName(), itemX + 4, currentY + 6, HeroTheme.TEXT_BRIGHT, false);
                }
                HeroTheme.divider(guiGraphics, listX, listX + listWidth - 10, currentY + ITEM_HEIGHT - 3);
            }
            
            // 更新按钮位置和可见性
            if (index < rewardButtons.size()) {
                RewardButton btn = rewardButtons.get(index);
                btn.setY(currentY);
                btn.visible = currentY + btn.getHeight() > listY && currentY < listY + listHeight;
            }

            currentY += ITEM_HEIGHT;
            index++;
        }

        RenderSystem.disableScissor();

        // --- 绘制滚动条 ---
        if (maxScroll > 0) {
            int scrollBarX = startX + panelW - 8;
            int scrollBarY = listY;
            int scrollBarHeight = listHeight;
            
            int barHeight = (int) ((float) (listHeight * listHeight) / contentHeight);
            barHeight = Math.max(32, barHeight);
            
            int barY = (int) (scrollOffset * (listHeight - barHeight) / maxScroll) + listY;
            
            guiGraphics.fill(scrollBarX, scrollBarY, scrollBarX + 5, scrollBarY + scrollBarHeight, HeroTheme.SUNKEN);
            guiGraphics.fill(scrollBarX, barY, scrollBarX + 5, barY + barHeight, HeroTheme.LABEL);
        }

        // 调用 super.render 绘制按钮 (它们会自动处理 visible)
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        
        // --- 再次遍历绘制 Tooltip (在 Scissor 之外) ---
        currentY = (int) (listY - scrollOffset);
        for (HeroRewards.Reward reward : ClientHeroContent.rewards()) {
            if (currentY + ITEM_HEIGHT > listY && currentY < listY + listHeight) {
                int itemX = listX;
                for (ItemStack item : reward.items) {
                    if (isHovering(itemX, currentY + 2, 16, 16, mouseX, mouseY) && 
                        mouseY >= listY && mouseY <= listY + listHeight) {
                        guiGraphics.renderTooltip(this.font, item, mouseX, mouseY);
                    }
                    itemX += 18;
                }
            }
            currentY += ITEM_HEIGHT;
        }
    }
    
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int contentHeight = ClientHeroContent.rewards().size() * ITEM_HEIGHT;
        // 列表高度按当前窗口钳制后的面板高度算，与 render 里的口径保持一致。
        int listHeight = panelDims()[3] - LIST_TOP_MARGIN - LIST_BOTTOM_MARGIN;
        int maxScroll = Math.max(0, contentHeight - listHeight);
        
        if (maxScroll > 0) {
            this.scrollOffset = (float) Mth.clamp(this.scrollOffset - scrollY * 10, 0, maxScroll); // 滚动速度 10
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        // 简单的滚动条拖动逻辑 (可选，这里先只实现滚轮)
        // 如果需要拖动滚动条，需要判断鼠标是否在滚动条区域
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private boolean isHovering(int x, int y, int width, int height, int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
    
    
    private static class RewardButton extends HeroTheme.HeroButton {
        public final int index;
        public RewardButton(int x, int y, int width, int height, Component message, OnPress onPress, Tooltip tooltip, int index) {
            super(x, y, width, height, message, onPress, tooltip);
            this.index = index;
        }
    }
}
