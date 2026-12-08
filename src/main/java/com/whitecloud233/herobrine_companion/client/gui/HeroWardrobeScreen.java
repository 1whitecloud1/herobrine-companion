package com.whitecloud233.herobrine_companion.client.gui;

import com.whitecloud233.herobrine_companion.api.compat.HeroAWCompat;
import com.whitecloud233.herobrine_companion.api.compat.HeroAccessoriesClientCompat;
import com.whitecloud233.herobrine_companion.api.compat.HeroAccessoriesCompat;
import com.whitecloud233.herobrine_companion.compat.screens.ExternalScreenShortcuts;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.world.inventory.HeroWardrobeMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;

@SuppressWarnings("removal")
public class HeroWardrobeScreen extends AbstractContainerScreen<HeroWardrobeMenu> {

    private static final ResourceLocation EMPTY_SLOT_HELMET = ResourceLocation.fromNamespaceAndPath("minecraft", "item/empty_armor_slot_helmet");
    private static final ResourceLocation EMPTY_SLOT_CHESTPLATE = ResourceLocation.fromNamespaceAndPath("minecraft", "item/empty_armor_slot_chestplate");
    private static final ResourceLocation EMPTY_SLOT_LEGGINGS = ResourceLocation.fromNamespaceAndPath("minecraft", "item/empty_armor_slot_leggings");
    private static final ResourceLocation EMPTY_SLOT_BOOTS = ResourceLocation.fromNamespaceAndPath("minecraft", "item/empty_armor_slot_boots");

    // === 标题栏右侧的两个快捷按钮（时装工坊 / 饰品栏）===
    private static final int SHORTCUT_BUTTON_WIDTH = 44;
    private static final int SHORTCUT_BUTTON_HEIGHT = 12;
    private static final int SHORTCUT_BUTTON_GAP = 3;

    private float xMouse;
    private float yMouse;

    public HeroWardrobeScreen(HeroWardrobeMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title);
        this.imageWidth = menu.getScreenWidth();
        this.imageHeight = menu.getScreenHeight();
    }

    @Override
    protected void init() {
        super.init();

        int rightEdge = this.leftPos + this.imageWidth - 2;
        int buttonY = this.topPos + 1;

        if (HeroAWCompat.isLoaded()) {
            this.addRenderableWidget(HeroTheme.button(
                    rightEdge - SHORTCUT_BUTTON_WIDTH * 2 - SHORTCUT_BUTTON_GAP,
                    buttonY,
                    SHORTCUT_BUTTON_WIDTH,
                    SHORTCUT_BUTTON_HEIGHT,
                    Component.translatable("gui.herobrine_companion.wardrobe.shortcut.aw"),
                    ignored -> openArmourersWorkshopWardrobe()));
        }

        if (HeroAccessoriesCompat.isLoaded()) {
            this.addRenderableWidget(HeroTheme.button(
                    rightEdge - SHORTCUT_BUTTON_WIDTH,
                    buttonY,
                    SHORTCUT_BUTTON_WIDTH,
                    SHORTCUT_BUTTON_HEIGHT,
                    Component.translatable("gui.herobrine_companion.wardrobe.shortcut.accessories"),
                    ignored -> HeroAccessoriesClientCompat.openAccessoriesScreen(this.menu.getHero())));
        }
    }

    private void openArmourersWorkshopWardrobe() {
        HeroEntity hero = this.menu.getHero();
        if (hero == null) {
            if (this.minecraft.player != null) {
                this.minecraft.player.displayClientMessage(
                        Component.translatable("message.herobrine_companion.wardrobe.hero_unavailable"), true);
            }
            return;
        }

        // 传入 Hero 的实体，而不是触发 AW 的玩家快捷键；AW 会据此打开 Herobrine 的玩家型时装页面。
        ExternalScreenShortcuts.runAfterClosingScreen(() -> {
            if (!HeroAWCompat.openWardrobeFor(hero) && Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.displayClientMessage(
                        Component.translatable("message.herobrine_companion.wardrobe.aw_open_failed"), true);
            }
        });
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        HeroTheme.dimOverlay(graphics, this.width, this.height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        this.xMouse = (float) mouseX;
        this.yMouse = (float) mouseY;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int relX = (this.width - this.imageWidth) / 2;
        int relY = (this.height - this.imageHeight) / 2;

        // 1. Neo-Constructivist 面板主底与顶栏
        HeroTheme.plainPanel(graphics, relX, relY, this.imageWidth, this.imageHeight);
        graphics.fill(relX + 1, relY + 1, relX + this.imageWidth - 1, relY + 14, HeroTheme.BG_SIDE);
        HeroTheme.divider(graphics, relX + 1, relX + this.imageWidth - 1, relY + 14);
        graphics.fill(relX + 1, relY + 1, relX + 4, relY + 14, HeroTheme.ACCENT);
        graphics.fill(relX + 1, relY + 1, Math.min(relX + this.imageWidth - 1, relX + 24), relY + 3, HeroTheme.TEXT_BRIGHT);
        graphics.fill(relX + 24, relY + 1, Math.min(relX + this.imageWidth - 1, relX + 84), relY + 3, HeroTheme.ACCENT_BRIGHT);

        // 3. 动态绘制槽位底框与虚影
        drawEnhancedSlotBackgrounds(graphics, relX, relY);

        if (this.menu.getHero() == null) {
            return;
        }

        HeroEntity hero = this.menu.getHero();
        int platformX = relX + 56;
        int platformY = relY + 15;
        HeroTheme.sunken(graphics, platformX, platformY, 64, 63);
        graphics.renderOutline(platformX, platformY, 64, 63, HeroTheme.BORDER);
        graphics.fill(platformX + 1, platformY + 1, platformX + 3, platformY + 16, HeroTheme.ACCENT);

        float oldYBodyRotO = hero.yBodyRotO;
        float oldYRotO = hero.yRotO;
        float oldXRotO = hero.xRotO;
        float oldYHeadRotO = hero.yHeadRotO;

        float lookX = (float) (relX + 88) - this.xMouse;
        float lookY = (float) (relY + 25) - this.yMouse;
        float f = (float) Math.atan(lookX / 40.0F);
        float f1 = (float) Math.atan(lookY / 40.0F);
        hero.yBodyRotO = 180.0F + f * 20.0F;
        hero.yRotO = 180.0F + f * 40.0F;
        hero.xRotO = -f1 * 20.0F;
        hero.yHeadRotO = hero.yRotO;

        InventoryScreen.renderEntityInInventoryFollowsMouse(
                graphics,
                relX + 58,
                relY + 12,
                relX + 118,
                relY + 72,
                30,
                0.0625F,
                this.xMouse,
                this.yMouse,
                hero
        );

        hero.yBodyRotO = oldYBodyRotO;
        hero.yRotO = oldYRotO;
        hero.xRotO = oldXRotO;
        hero.yHeadRotO = oldYHeadRotO;
    }

    private void drawEnhancedSlotBackgrounds(GuiGraphics graphics, int relX, int relY) {
        for (Slot slot : this.menu.slots) {
            int x = relX + slot.x - 1;
            int y = relY + slot.y - 1;

            HeroTheme.drawSlot(graphics, x, y, 18, false, false);

            ResourceLocation icon = getGhostIconForSlot(slot.index);
            if (!slot.hasItem() && icon != null) {
                renderGhostIcon(graphics, icon, x + 1, y + 1);
            }
        }
    }

    private ResourceLocation getGhostIconForSlot(int index) {
        if (index == 0) return EMPTY_SLOT_HELMET;
        if (index == 1) return EMPTY_SLOT_CHESTPLATE;
        if (index == 2) return EMPTY_SLOT_LEGGINGS;
        if (index == 3) return EMPTY_SLOT_BOOTS;
        if (index == this.menu.getCurioBackSlotIndex()) return CuriosClientSafeInvoker.getBackSlotIcon(this.menu.getHero());
        if (index == this.menu.getMainHandSlotIndex()) return ResourceLocation.fromNamespaceAndPath("minecraft", "item/empty_slot_sword");
        if (index == this.menu.getOffHandSlotIndex()) return ResourceLocation.fromNamespaceAndPath("minecraft", "item/empty_armor_slot_shield");
        return null;
    }

    private void renderGhostIcon(GuiGraphics graphics, ResourceLocation icon, int x, int y) {
        TextureAtlasSprite sprite = this.minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(icon);
        if (sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation())) {
            // Curios bridges/resource packs may provide the PNG without stitching it into this atlas.
            ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(icon.getNamespace(), "textures/" + icon.getPath() + ".png");
            if (this.minecraft.getResourceManager().getResource(texture).isPresent()) {
                graphics.blit(texture, x, y, 0, 0, 16, 16, 16, 16);
                return;
            }
            // An unavailable optional-mod icon must never render the purple/black missing sprite.
            sprite = this.minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(EMPTY_SLOT_CHESTPLATE);
        }
        graphics.blit(x, y, 0, 16, 16, sprite, 1.0F, 1.0F, 1.0F, 0.5F);
    }

    private static final class CuriosClientSafeInvoker {
        private static ResourceLocation getBackSlotIcon(HeroEntity hero) {
            return top.theillusivec4.curios.api.CuriosApi.getSlot("back", hero.level())
                    .map(top.theillusivec4.curios.api.type.ISlotType::getIcon)
                    .orElse(EMPTY_SLOT_CHESTPLATE);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY - 2, HeroTheme.TEXT_BRIGHT, false);
    }
}
