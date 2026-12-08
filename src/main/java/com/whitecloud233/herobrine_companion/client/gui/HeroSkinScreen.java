package com.whitecloud233.herobrine_companion.client.gui;

import com.whitecloud233.herobrine_companion.client.gui.HeroTheme;
import com.whitecloud233.herobrine_companion.init.*;

import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.herobrine_companion.config.ThemedEditBox;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.network.PacketHandler;
import com.whitecloud233.herobrine_companion.network.ToggleSkinPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class HeroSkinScreen extends HeroPanelScreen {

    private final int entityId;

    private static class SkinOption {
        int variantId;
        String nameKey;
        HeroEntity dummyEntity;

        public SkinOption(int id, String key) {
            this.variantId = id;
            this.nameKey = key;
        }
    }

    private final List<SkinOption> skinOptions = new ArrayList<>();

    private static final int PANEL_WIDTH = 340;
    private static final int PANEL_HEIGHT = 220;

    /** 面板实际尺寸：init/render 时按窗口钳制后写入，供布局使用。 */
    private int panelW = PANEL_WIDTH;
    private int panelH = PANEL_HEIGHT;

    /** 面板几何：宽高钳制到窗口内，居中。返回 {startX, startY}，并更新 panelW/panelH。 */
    private int[] panelDims() {
        HeroTheme.Frame frame = HeroTheme.frame(this.width, this.height,
                PANEL_WIDTH, PANEL_HEIGHT, 240, 180, 8);
        this.panelW = frame.width();
        this.panelH = frame.height();
        return new int[]{frame.left(), frame.top()};
    }

    private static final int COL_BG_MAIN    = HeroTheme.BG_MAIN;
    private static final int COL_BORDER     = HeroTheme.BORDER;
    private static final int COL_TITLE      = HeroTheme.LABEL;

    private int selectedSkinId = 0;
    private String customSkinName = "";
    private boolean initializedState = false;

    private int currentPage = 0;
    private static final int ITEMS_PER_PAGE = 2;

    private EditBox customSkinInput;

    public HeroSkinScreen(int entityId) {
        super(Component.translatable("gui.herobrine_companion.skin_title"));
        this.entityId = entityId;

        skinOptions.add(new SkinOption(HeroEntity.SKIN_HEROBRINE, "gui.herobrine_companion.skin.herobrine_name"));
        skinOptions.add(new SkinOption(HeroEntity.SKIN_HERO, "gui.herobrine_companion.skin.hero_name"));
        skinOptions.add(new SkinOption(HeroEntity.SKIN_HEROBRINE2, "gui.herobrine_companion.skin.herobrine2_name"));
        skinOptions.add(new SkinOption(HeroEntity.SKIN_CUSTOM, "gui.herobrine_companion.skin.custom_name"));
    }

    @Override
    protected void init() {
        super.init();
        if (this.minecraft == null || this.minecraft.level == null) return;

        for (SkinOption option : skinOptions) {
            if (option.dummyEntity == null) {
                option.dummyEntity = ModEntities.HERO.get().create(this.minecraft.level);
                if (option.dummyEntity != null) {
                    option.dummyEntity.setSkinVariant(option.variantId);
                    if (option.variantId == HeroEntity.SKIN_CUSTOM) {
                        option.dummyEntity.setCustomSkinName(this.customSkinName);
                    }
                }
            }
        }

        if (!initializedState) {
            Entity realEntity = this.minecraft.level.getEntity(this.entityId);
            if (realEntity instanceof HeroEntity realHero) {
                this.selectedSkinId = realHero.getSkinVariant();
                this.customSkinName = realHero.getCustomSkinName();
                for (SkinOption option : skinOptions) {
                    if (option.variantId == HeroEntity.SKIN_CUSTOM && option.dummyEntity != null) {
                        option.dummyEntity.setCustomSkinName(this.customSkinName);
                    }
                }
            }
            initializedState = true;
        }

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int[] dims = panelDims();
        int startX = dims[0];
        int startY = dims[1];
        int btnY = startY + panelH - 50;

        int startIndex = currentPage * ITEMS_PER_PAGE;
        int endIndex = Math.min(startIndex + ITEMS_PER_PAGE, skinOptions.size());

        int slotWidth = panelW / ITEMS_PER_PAGE;

        for (int i = startIndex; i < endIndex; i++) {
            SkinOption option = skinOptions.get(i);
            int relativeIndex = i - startIndex;
            int itemCenterX = startX + slotWidth * relativeIndex + slotWidth / 2;

            boolean isSelected = (this.selectedSkinId == option.variantId);

            if (option.variantId == HeroEntity.SKIN_CUSTOM && isSelected) {
                this.customSkinInput = new ThemedEditBox(this.font, itemCenterX - 50, btnY - 45, 100, 20, Component.translatable("gui.herobrine_companion.skin.custom_input"));
                this.customSkinInput.setMaxLength(256);
                this.customSkinInput.setValue(this.customSkinName);
                this.customSkinInput.setResponder(name -> {
                    this.customSkinName = name;
                    if (option.dummyEntity != null) {
                        option.dummyEntity.setCustomSkinName(name);
                    }
                });
                this.addRenderableWidget(this.customSkinInput);

                Button fileBtn = new HeroScreen.ThemedButton(
                        itemCenterX - 50,
                        btnY - 20,
                        100, 20,
                        Component.translatable("gui.herobrine_companion.skin.select_file"),
                        button -> {
                            openFileChooser();
                        },
                        null
                );
                this.addRenderableWidget(fileBtn);

                Button confirmBtn = new HeroScreen.ThemedButton(
                        itemCenterX - 40,
                        btnY + 5,
                        80, 20,
                        Component.translatable("gui.herobrine_companion.confirm"),
                        button -> {
                            // 自定义皮肤确认：把本地文件字节上传到服务端，让其他玩家可见
                            sendCustomSkin();
                        },
                        null
                );
                this.addRenderableWidget(confirmBtn);
            } else {
                Button selectBtn = new HeroScreen.ThemedButton(
                        itemCenterX - 40,
                        btnY,
                        80, 20,
                        Component.translatable(isSelected ? "gui.herobrine_companion.skin.selected" : "gui.herobrine_companion.skin.select"),
                        button -> {
                            if (this.selectedSkinId != option.variantId) {
                                this.selectedSkinId = option.variantId;
                                if (option.variantId != HeroEntity.SKIN_CUSTOM) {
                                    // 切换到内置皮肤变体：直接发送该变体 ID
                                    PacketHandler.sendToServer(new ToggleSkinPacket(this.entityId, option.variantId));
                                }
                                this.rebuildWidgets();
                            }
                        },
                        null
                );
                selectBtn.active = !isSelected;
                this.addRenderableWidget(selectBtn);
            }
        }

        if (skinOptions.size() > ITEMS_PER_PAGE) {
            if (currentPage > 0) {
                this.addRenderableWidget(new HeroScreen.ThemedButton(
                        startX + 10, centerY, 20, 20, Component.literal("<"),
                        b -> { currentPage--; rebuildWidgets(); }, null
                ));
            }

            if (endIndex < skinOptions.size()) {
                this.addRenderableWidget(new HeroScreen.ThemedButton(
                        startX + panelW - 30, centerY, 20, 20, Component.literal(">"),
                        b -> { currentPage++; rebuildWidgets(); }, null
                ));
            }
        }

        this.addRenderableWidget(new HeroScreen.ThemedButton(
                centerX - 40,
                startY + panelH - 25,
                80, 20,
                Component.translatable("gui.herobrine_companion.back"),
                button -> {
                    this.onClose();
                    Minecraft.getInstance().setScreen(new HeroScreen(this.entityId));
                },
                null
        ));
    }

    private void openFileChooser() {
        new Thread(() -> {
            try {
                String result = null;

                try (MemoryStack stack = MemoryStack.stackPush()) {
                    PointerBuffer filters = stack.mallocPointer(1);
                    filters.put(stack.UTF8("*.png"));
                    filters.flip();

                    result = TinyFileDialogs.tinyfd_openFileDialog(
                            "Select Skin Texture",
                            "",
                            filters,
                            "PNG Images",
                            false
                    );
                } catch (Throwable t) {
                    t.printStackTrace();
                    Minecraft.getInstance().execute(() -> {
                        if (Minecraft.getInstance().player != null) {
                            Minecraft.getInstance().player.displayClientMessage(Component.translatable("message.herobrine_companion.skin.file_dialog_unavailable"), false);
                        }
                    });
                }

                if (result != null) {
                    String filePath = result;
                    Minecraft.getInstance().execute(() -> {
                        this.customSkinName = filePath;
                        if (this.customSkinInput != null) {
                            this.customSkinInput.setValue(filePath);
                        }
                        for (SkinOption option : skinOptions) {
                            if (option.variantId == HeroEntity.SKIN_CUSTOM && option.dummyEntity != null) {
                                option.dummyEntity.setCustomSkinName(filePath);
                            }
                        }
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, "SkinFileChooserThread").start();
    }
    private void sendCustomSkin() {
        try {
            PacketHandler.sendToServer(new ToggleSkinPacket(this.entityId, HeroEntity.SKIN_CUSTOM,
                    this.customSkinName, readCustomSkinBytes()));
        } catch (IOException | IllegalArgumentException error) {
            if (this.minecraft != null && this.minecraft.player != null) {
                this.minecraft.player.displayClientMessage(Component.translatable("message.herobrine_companion.skin.read_failed",
                        java.util.Objects.toString(error.getMessage(), error.getClass().getSimpleName())), false);
            }
        }
    }

    private byte[] readCustomSkinBytes() throws IOException {
        if (this.customSkinName == null || this.customSkinName.isBlank()) {
            return new byte[0];
        }

        int maxBytes = ToggleSkinPacket.maxCustomSkinBytes(this.customSkinName);
        try (InputStream input = Files.newInputStream(Path.of(this.customSkinName))) {
            // Bound the read itself, including files changed after opening the selector.
            byte[] data = input.readNBytes(maxBytes + 1);
            if (data.length > maxBytes) {
                throw new IOException(Component.translatable("message.herobrine_companion.skin.too_large", maxBytes).getString());
            }
            return data;
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        HeroTheme.dimOverlay(guiGraphics, this.width, this.height);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // 1.21.1: renderBackground 需要这几个额外参数来正确渲染暗色遮罩
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        int centerX = this.width / 2;
        int centerY = this.height / 2;
        int[] dims = panelDims();
        int startX = dims[0];
        int startY = dims[1];

        HeroTheme.plainPanel(guiGraphics, startX, startY, panelW, panelH);

        guiGraphics.drawCenteredString(this.font, this.title, centerX, startY + 10, COL_TITLE);

        int startIndex = currentPage * ITEMS_PER_PAGE;
        int endIndex = Math.min(startIndex + ITEMS_PER_PAGE, skinOptions.size());
        int slotWidth = panelW / ITEMS_PER_PAGE;

        for (int i = startIndex; i < endIndex; i++) {
            SkinOption option = skinOptions.get(i);
            int relativeIndex = i - startIndex;
            int itemCenterX = startX + slotWidth * relativeIndex + slotWidth / 2;

            guiGraphics.drawCenteredString(this.font, Component.translatable(option.nameKey), itemCenterX, startY + 30,
                    this.selectedSkinId == option.variantId ? HeroTheme.LABEL : HeroTheme.TEXT_BRIGHT);
            HeroTheme.divider(guiGraphics, itemCenterX - 36, itemCenterX + 36, startY + 41);

            // 名字画在 startY+30，脚底基准下移并缩小缩放，避免模型头顶压住名字
            if (option.dummyEntity != null) {
                renderEntity(guiGraphics, itemCenterX, startY + 150, 50, mouseX, mouseY, option.dummyEntity);
            }
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private void renderEntity(GuiGraphics guiGraphics, int x, int y, int scale, int mouseX, int mouseY, HeroEntity entity) {
        float lookX = (float)x - mouseX;
        float lookY = (float)(y - 70) - mouseY;

        float f = (float)Math.atan(lookX / 40.0F);
        float f1 = (float)Math.atan(lookY / 40.0F);
        entity.yBodyRotO = 180.0F + f * 20.0F;
        entity.yRotO = 180.0F + f * 40.0F;
        entity.xRotO = -f1 * 20.0F;
        entity.yHeadRotO = entity.yRotO;

        guiGraphics.pose().pushPose();
        InventoryScreen.renderEntityInInventoryFollowsMouse(
                guiGraphics,
                x - scale,              // x1: 渲染边界左侧
                y - scale * 2,          // y1: 渲染边界顶部
                x + scale,              // x2: 渲染边界右侧
                y,                      // y2: 渲染边界底部 (实体的脚部基准线)
                scale,                  // scale: 缩放比例
                0.0625F,                // yOffset: 1.21.1 原版标准的Y轴微调值
                mouseX,                 // 原始鼠标X (无需传 lookX)
                mouseY,                 // 原始鼠标Y (无需传 lookY)
                entity                  // 目标实体
        );
        guiGraphics.pose().popPose();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
