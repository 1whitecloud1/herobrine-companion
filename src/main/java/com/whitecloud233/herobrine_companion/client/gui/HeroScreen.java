package com.whitecloud233.herobrine_companion.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.whitecloud233.herobrine_companion.client.gui.heroscreen.HeroChannelModel;
import com.whitecloud233.herobrine_companion.client.gui.heroscreen.HeroConstructDollRenderer;
import com.whitecloud233.herobrine_companion.client.gui.heroscreen.HeroConstructPose;
import com.whitecloud233.herobrine_companion.client.gui.heroscreen.HeroConstructWidgets;
import com.whitecloud233.herobrine_companion.client.gui.heroscreen.HeroPerspectiveRenderer;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.init.ModEntities;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;

/**
 * Full-screen Neo-Constructivist Hero interaction terminal.
 * Preserves {@link ThemedButton} for secondary mod screens while upgrading the
 * main screen into a 3D perspective + GLSL dynamic HUD.
 */
public class HeroScreen extends Screen implements HeroChannelModel.Host {
    private static final String DUMMY_BATTLE_SYNC_INIT = "HeroScreen.init.syncDummyBattleMode";
    private static final String DUMMY_BATTLE_SYNC_RENDER = "HeroScreen.render.syncDummyBattleMode";

    private final int entityId;
    private HeroEntity dummyHero;
    private HeroConstructWidgets widgets;

    private boolean confirmingVoid = false;
    private long confirmTime = 0L;

    private boolean confirmingDesolate = false;
    private long confirmDesolateTime = 0L;

    private boolean confirmingFlatten = false;
    private long confirmFlattenTime = 0L;

    // 挑战难度状态：0=简单, 1=普通, 2=困难
    private int challengeMode = 0;

    private long openMillis = 0L;
    private long lastFrameNs = System.nanoTime();
    private float smoothMouseX = 0.0f;
    private float smoothMouseY = 0.0f;
    private float smoothTension = 0.0f;
    private boolean realHeroPoseEditing = false;

    public HeroScreen(int entityId) {
        super(Component.translatable("gui.herobrine_companion.title"));
        this.entityId = entityId;
    }

    @Override
    protected void init() {
        if (this.minecraft == null) return;
        super.init();

        if (this.openMillis == 0L) {
            this.openMillis = Util.getMillis();
        }

        if (this.minecraft.level != null && this.dummyHero == null) {
            this.dummyHero = ModEntities.HERO.get().create(this.minecraft.level);
            syncDummyFromRealHero(DUMMY_BATTLE_SYNC_INIT);
        }

        if (this.widgets == null) {
            this.widgets = new HeroConstructWidgets(HeroChannelModel.buildAllActions(this));
        }
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Rendered with custom darkened translucent GLSL backdrop in render().
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft == null) return;
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        long nowMs = System.currentTimeMillis();
        if (confirmingVoid && nowMs - confirmTime > HeroChannelModel.CONFIRM_TIMEOUT_MS) {
            confirmingVoid = false;
        }
        if (confirmingDesolate && nowMs - confirmDesolateTime > HeroChannelModel.CONFIRM_TIMEOUT_MS) {
            confirmingDesolate = false;
        }
        if (confirmingFlatten && nowMs - confirmFlattenTime > HeroChannelModel.CONFIRM_TIMEOUT_MS) {
            confirmingFlatten = false;
        }

        syncDummyFromRealHero(DUMMY_BATTLE_SYNC_RENDER);

        long nowNs = System.nanoTime();
        float dt = Mth.clamp((nowNs - lastFrameNs) / 1_000_000_000.0f, 0.001f, 0.05f);
        lastFrameNs = nowNs;

        float targetMx = (mouseX / (float) Math.max(1, this.width)) * 2.0f - 1.0f;
        float targetMy = (mouseY / (float) Math.max(1, this.height)) * 2.0f - 1.0f;
        float damp = Math.min(1.0f, dt * 8.5f);
        smoothMouseX += (targetMx - smoothMouseX) * damp;
        smoothMouseY += (targetMy - smoothMouseY) * damp;

        float timeSec = Math.max(0.0f, (Util.getMillis() - this.openMillis) / 1000.0f);
        float reveal = Mth.clamp(timeSec / 0.52f, 0.0f, 1.0f);

        HeroEntity realHero = HeroChannelModel.realHero(this.minecraft, this.entityId);
        int trust = realHero != null ? realHero.getTrustLevel() : 0;
        float trustNorm = Mth.clamp(trust / 100.0f, 0.0f, 1.0f);
        boolean battleMode = realHero != null && realHero.isBattleModeActive();
        boolean anyConfirming = confirmingVoid || confirmingDesolate || confirmingFlatten;
        float targetTension = (battleMode || anyConfirming) ? 1.0f : 0.0f;
        smoothTension += (targetTension - smoothTension) * Math.min(1.0f, dt * 6.0f);
        float alertPulse = anyConfirming ? (0.65f + 0.35f * (float) Math.sin(timeSec * 14.0f)) : 0.0f;
        boolean visitedEndRing = HeroChannelModel.hasVisitedEndRing(this.minecraft);

        int stripW = this.widgets != null ? this.widgets.stripWidth(this.width) : 20;
        int railX = this.widgets != null ? this.widgets.railX(this.width) : this.width - 180;
        float drawerAnim = this.widgets != null ? this.widgets.drawerAnim() : 0.0f;

        HeroConstructPose.PoseFrame poseFrame = HeroConstructPose.apply(
                this.dummyHero, timeSec, drawerAnim, smoothMouseX, smoothMouseY,
                smoothTension, realHeroPoseEditing
        );
        HeroConstructDollRenderer.Projection heroProj = HeroConstructDollRenderer.projectMetrics(
                this.width, this.height, drawerAnim, smoothMouseX, smoothMouseY, poseFrame.hoverBob()
        );

        // Layer 0: Darkened semi-transparent Constructivist shader backdrop over live world
        HeroPerspectiveRenderer.drawBackdrop(
                guiGraphics, this.width, this.height,
                timeSec, reveal, smoothMouseX, smoothMouseY,
                trustNorm, battleMode, alertPulse, visitedEndRing,
                this.widgets != null && this.widgets.isDrawerOpen()
        );

        // Layer 1: Deep 3D perspective stage (End Ring monolith, diagonal walls, fracture branches)
        HeroPerspectiveRenderer.drawBackPerspectiveStage(
                this.width, this.height, timeSec, reveal, drawerAnim, smoothMouseX, smoothMouseY, battleMode, alertPulse
        );

        // Layer 2: Vector SDF star orbits, Poppy-Starburst, Trust Moon Phase Arc locked behind Hero's sternum
        float orbitHalf = Mth.clamp(Math.min(this.width, this.height) * 0.44f, 104.0f, 240.0f);
        HeroPerspectiveRenderer.drawFocalOrbits(
                guiGraphics, heroProj.centerX(), heroProj.sternumY(), orbitHalf,
                timeSec, reveal, smoothMouseX, smoothMouseY,
                trustNorm, battleMode, alertPulse, visitedEndRing
        );

        // Layer 3: True-3D Constructivist paper-doll with Klein-blue & halftone offset echoes + emissive eyes
        if (this.dummyHero != null) {
            HeroConstructDollRenderer.render(
                    this.dummyHero, poseFrame,
                    this.width, this.height, timeSec, reveal,
                    drawerAnim, smoothMouseX, smoothMouseY,
                    smoothTension, battleMode, alertPulse
            );
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }

        // Layer 3.5: Foreground chalkboard crossbeam sweeping IN FRONT of Hero's lower shins
        HeroPerspectiveRenderer.drawFrontPerspectiveBeam(
                this.width, this.height, timeSec, reveal, drawerAnim, smoothMouseX, smoothMouseY, battleMode, alertPulse
        );

        // Layer 4: Foreground Klein-blue telemetry strip, conduit & minimal editorial registration ticks
        HeroPerspectiveRenderer.drawForegroundAccents(
                guiGraphics, this.width, this.height, stripW,
                heroProj, railX, timeSec, reveal, battleMode, alertPulse
        );

        // Layer 5: Interactive 4-channel slabs, telemetry readouts, and slide-out sub-command drawer
        if (this.widgets != null) {
            this.widgets.render(
                    guiGraphics, this.font, this,
                    this.width, this.height, mouseX, mouseY,
                    timeSec, reveal, anyConfirming
            );
        }

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private void syncDummyFromRealHero(String battleSyncSource) {
        if (this.dummyHero == null || this.minecraft == null || this.minecraft.level == null) {
            return;
        }
        Entity realEntity = this.minecraft.level.getEntity(this.entityId);
        if (realEntity instanceof HeroEntity hero) {
            this.dummyHero.setSkinVariant(hero.getSkinVariant());
            if (this.dummyHero.isBattleModeActive() != hero.isBattleModeActive()) {
                this.dummyHero.setBattleModeActiveFrom(battleSyncSource, hero.isBattleModeActive());
            }
            if (hero.getSkinVariant() == HeroEntity.SKIN_CUSTOM) {
                this.dummyHero.setCustomSkinName(hero.getCustomSkinName());
            }
            this.realHeroPoseEditing = hero.isPoseEditing;
            if (hero.isPoseEditing) {
                this.dummyHero.isPoseEditing = true;
                for (int i = 0; i < 10; i++) {
                    System.arraycopy(hero.customPoseAngles[i], 0, this.dummyHero.customPoseAngles[i], 0, 3);
                }
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.widgets != null && this.widgets.mouseClicked(this, mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (this.widgets != null && this.widgets.mouseDragged(mouseX, mouseY, button)) {
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (this.widgets != null && this.widgets.mouseReleased(button)) {
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double delta) {
        if (this.widgets != null && this.widgets.mouseScrolled(mouseX, mouseY, horizontal, delta)) {
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.widgets != null && this.widgets.keyPressed(keyCode)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // --- HeroChannelModel.Host ---

    @Override
    public Minecraft minecraft() {
        return this.minecraft;
    }

    @Override
    public HeroScreen screen() {
        return this;
    }

    @Override
    public int entityId() {
        return this.entityId;
    }

    @Override
    @Nullable
    public HeroEntity dummyHero() {
        return this.dummyHero;
    }

    @Override
    public void closeScreen() {
        this.onClose();
    }

    @Override
    public boolean isConfirmingVoid() {
        return this.confirmingVoid;
    }

    @Override
    public void setConfirmingVoid(boolean value, long timeMs) {
        this.confirmingVoid = value;
        this.confirmTime = timeMs;
    }

    @Override
    public long confirmVoidTime() {
        return this.confirmTime;
    }

    @Override
    public boolean isConfirmingDesolate() {
        return this.confirmingDesolate;
    }

    @Override
    public void setConfirmingDesolate(boolean value, long timeMs) {
        this.confirmingDesolate = value;
        this.confirmDesolateTime = timeMs;
    }

    @Override
    public long confirmDesolateTime() {
        return this.confirmDesolateTime;
    }

    @Override
    public boolean isConfirmingFlatten() {
        return this.confirmingFlatten;
    }

    @Override
    public void setConfirmingFlatten(boolean value, long timeMs) {
        this.confirmingFlatten = value;
        this.confirmFlattenTime = timeMs;
    }

    @Override
    public long confirmFlattenTime() {
        return this.confirmFlattenTime;
    }

    @Override
    public int challengeMode() {
        return this.challengeMode;
    }

    @Override
    public void cycleChallengeMode() {
        this.challengeMode = (this.challengeMode + 1) % 3;
    }

    // --- Retained for backward compatibility with secondary screens ---
    public static class ThemedButton extends HeroTheme.HeroButton {
        public ThemedButton(int x, int y, int width, int height, Component message, OnPress onPress) {
            this(x, y, width, height, message, onPress, null);
        }

        public ThemedButton(int x, int y, int width, int height, Component message, OnPress onPress, Tooltip tooltip) {
            super(x, y, width, height, message, onPress, tooltip);
        }
    }
}
