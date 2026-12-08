package com.whitecloud233.modid.herobrine_companion.client.gui.heroscreen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.whitecloud233.modid.herobrine_companion.client.event.ClientHooks;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroSkinScreen;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.ai.learning.SimpleNeuralNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Interactive True-3D Neo-Constructivist HUD widgets for {@link com.whitecloud233.modid.herobrine_companion.client.gui.HeroScreen}:
 * - Left-wing tilted control console (Cloud/Local, Skin, Leave) + original Control Dashboard & target telemetry
 * - Right-wing full scrollable 3D panoramic action rail with smooth inertia, kinetic scroll wave & portal folding
 */
public final class HeroConstructWidgets {
    private static final String SCRAMBLE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789/:#<>";

    private static final int COL_KLEIN = 0xFF1448FF;
    private static final int COL_KLEIN_BRIGHT = 0xFF3E72FF;
    private static final int COL_CONCRETE_WHITE = 0xFFEDF3FF;
    private static final int COL_VOID_INK = 0xFF060A16;
    private static final int COL_CARD_BG = 0xF3050914;
    private static final int COL_CARD_ACTIVE = 0xFFF4F8FF;
    private static final int COL_EXTRUDE_SIDE = 0xFF0B183C;
    private static final int COL_EXTRUDE_LIP = 0xFF1A357A;
    private static final int COL_EXTRUDE_INV = 0xFFB8CEFF;
    private static final int COL_BACKING_BLUE = 0x841448FF;
    private static final int COL_BACKING_ACTIVE = 0xCC1448FF;
    private static final int COL_BORDER_DIM = 0x883B68CC;
    private static final int COL_TEXT_WHITE = 0xFFF0F5FF;
    private static final int COL_TEXT_MUTED = 0xFF8AA2CE;
    private static final int COL_ALERT = 0xFFFF2942;

    private final List<HeroChannelModel.ActionSpec> actions;
    private final float[] rowHover;

    private float targetScroll = 0f;
    private float smoothScroll = 0f;
    private float scrollOvershoot = 0f;
    private float smoothVel = 0f;
    private float maxScroll = 0f;
    private float smoothMouseNx = 0f;
    private float smoothMouseNy = 0f;
    private long lastTickNs = System.nanoTime();

    // Dragging state for 3D scrollbar
    private boolean draggingScroll = false;
    private double dragStartY = 0.0;
    private float dragStartScroll = 0f;
    private float cachedTrackPixelH = 180f;

    // Cached projected screen quads for exact 3D hover/click hit-testing
    @Nullable private float[] quadBtnApi;
    @Nullable private float[] quadBtnSkin;
    @Nullable private float[] quadBtnExit;
    @Nullable private float[] quadScrollTrack;
    @Nullable private float[] quadRailViewport;
    private final List<ActionHit> visibleHits = new ArrayList<>();

    @Nullable
    private Component pendingTooltip;

    private record ActionHit(int actionIndex, float[] quad) {
    }

    public HeroConstructWidgets(List<HeroChannelModel.ActionSpec> actions) {
        this.actions = actions;
        this.rowHover = new float[Math.max(1, actions.size())];
    }

    public boolean isDrawerOpen() {
        return false;
    }

    public float drawerAnim() {
        return 0.0f;
    }

    public int stripWidth(int width) {
        return Mth.clamp(Math.round(width * 0.036f), 18, 26);
    }

    public int railX(int width) {
        int rW = Mth.clamp(Math.round(width * 0.300f), 160, 224);
        return width - rW - 6;
    }

    public void render(GuiGraphics g, Font font, HeroChannelModel.Host host,
                       int width, int height, int mouseX, int mouseY,
                       float timeSec, float reveal, boolean anyConfirming) {
        long now = System.nanoTime();
        float dt = Mth.clamp((now - lastTickNs) / 1_000_000_000.0f, 0.001f, 0.05f);
        lastTickNs = now;

        float targetNx = Mth.clamp(mouseX / (float) Math.max(1, width) - 0.5f, -0.5f, 0.5f);
        float targetNy = Mth.clamp(mouseY / (float) Math.max(1, height) - 0.5f, -0.5f, 0.5f);
        smoothMouseNx += (targetNx - smoothMouseNx) * Math.min(1f, dt * 8.0f);
        smoothMouseNy += (targetNy - smoothMouseNy) * Math.min(1f, dt * 8.0f);

        float prevEff = smoothScroll + scrollOvershoot;
        smoothScroll += (targetScroll - smoothScroll) * Math.min(1f, dt * 14.0f);
        if (Math.abs(targetScroll - smoothScroll) < 0.1f) {
            smoothScroll = targetScroll;
        }
        scrollOvershoot *= (float) Math.exp(-dt * 12.0);
        if (Math.abs(scrollOvershoot) < 0.08f) {
            scrollOvershoot = 0f;
        }
        float curEff = smoothScroll + scrollOvershoot;
        float instVel = (curEff - prevEff) / dt;
        smoothVel += (instVel - smoothVel) * Math.min(1f, dt * 10.0f);

        pendingTooltip = null;
        visibleHits.clear();

        g.flush();
        Matrix4f savedProj = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting savedSort = RenderSystem.getVertexSorting();
        PoseStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushPose();
        mvStack.setIdentity();
        RenderSystem.applyModelViewMatrix();

        try {
            Matrix4f persp = HeroUi3DHelper.buildPerspectiveMatrix(width, height);
            RenderSystem.setProjectionMatrix(persp, VertexSorting.DISTANCE_TO_ORIGIN);
            MultiBufferSource.BufferSource textBuf = Minecraft.getInstance().renderBuffers().bufferSource();

            renderTopLeft3D(persp, font, textBuf, host, width, height, mouseX, mouseY, reveal);
            renderBottomLeft3D(persp, font, textBuf, host, width, height, timeSec, reveal, anyConfirming);
            renderActionRail3D(persp, font, textBuf, width, height, mouseX, mouseY, dt, curEff, timeSec, reveal);
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            mvStack.popPose();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(savedProj, savedSort);
        }

        if (pendingTooltip != null) {
            g.renderTooltip(font, font.split(pendingTooltip, Math.min(220, Math.max(140, width / 2))), mouseX, mouseY);
        }
    }

    private void renderTopLeft3D(Matrix4f persp, Font font, MultiBufferSource.BufferSource textBuf,
                                 HeroChannelModel.Host host, int width, int height,
                                 int mouseX, int mouseY, float reveal) {
        if (reveal < 0.15f) {
            quadBtnApi = null;
            quadBtnSkin = null;
            quadBtnExit = null;
            return;
        }

        int stripW = stripWidth(width);
        float yaw = 16.5f + smoothMouseNx * 2.4f;
        float pitch = -6.0f - smoothMouseNy * 1.3f;
        float roll = 0.35f;
        Matrix4f panelMat = HeroUi3DHelper.buildPanelMatrix(
                width, height, stripW + 10f, 6f, 4f, yaw, pitch, roll
        );

        Component apiLabel = Component.translatable(ClientHooks.isApiEnabled()
                ? "gui.herobrine_companion.run_cloud"
                : "gui.herobrine_companion.run_local");
        Component skinLabel = Component.translatable("gui.herobrine_companion.change_skin");
        Component exitLabel = Component.translatable("gui.herobrine_companion.leave");

        float skew = 5.2f;
        float btnH = 17f;
        float[] x0 = {0f, 70f, 134f};
        float[] x1 = {65f, 129f, 184f};

        quadBtnApi = HeroUi3DHelper.projectSkewQuad(persp, panelMat, width, height, x0[0], 0f, x1[0], btnH, skew, 0f);
        quadBtnSkin = HeroUi3DHelper.projectSkewQuad(persp, panelMat, width, height, x0[1], 0f, x1[1], btnH, skew, 0f);
        quadBtnExit = HeroUi3DHelper.projectSkewQuad(persp, panelMat, width, height, x0[2], 0f, x1[2], btnH, skew, 0f);

        boolean hApi = HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadBtnApi);
        boolean hSkin = HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadBtnSkin);
        boolean hExit = HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadBtnExit);
        if (hApi) pendingTooltip = Component.translatable("gui.herobrine_companion.api_tooltip");
        else if (hSkin) pendingTooltip = Component.translatable("gui.herobrine_companion.switch_skin_tooltip");

        HeroEntity hero = HeroChannelModel.realHero(host.minecraft(), host.entityId());
        SimpleNeuralNetwork.MindState mind = hero != null ? hero.getMindState() : SimpleNeuralNetwork.MindState.OBSERVER;
        UUID uuid = hero != null ? hero.getUUID() : null;

        String dashStr = Component.translatable("gui.herobrine_companion.dashboard_title").getString();
        String targetStr = Component.translatable("gui.herobrine_companion.target").getString()
                + " " + Component.translatable("gui.herobrine_companion.target_name").getString();
        String mindValRaw = getMindStateText(mind).getString();
        String mindVal = reveal < 0.85f
                ? scrambleString(mindValRaw, (reveal - 0.15f) / 0.70f, Math.round(reveal * 40))
                : mindValRaw;
        String mindLine = Component.translatable("gui.herobrine_companion.mind_state").getString() + ": " + mindVal;
        String idLine = Component.translatable("gui.herobrine_companion.entity_id").getString()
                + ": " + (uuid == null ? "N/A" : "..." + uuid.toString().substring(0, 4).toUpperCase());

        float dashW = Math.max(46f, font.width(dashStr) + 14f);
        float targetW = Math.max(66f, font.width(targetStr) + 14f);
        float infoW = Math.max(dashW + targetW, font.width(mindLine + "  |  " + idLine) + 16f);

        BufferBuilder buf = HeroUi3DHelper.beginColorQuads();
        boolean[] hov = {hApi, hSkin, hExit};
        boolean[] activeAccent = {ClientHooks.isApiEnabled(), false, false};
        boolean[] whiteOut = {false, true, false};

        for (int pass = 0; pass < 2; pass++) {
            for (int t = 0; t < 3; t++) {
                if ((pass == 1) != hov[t]) continue;
                float bz = hov[t] ? 7.5f : 0f;
                int bg = hov[t] ? COL_CONCRETE_WHITE : (activeAccent[t] ? COL_KLEIN : 0xDD050914);
                int footCol = hov[t] ? COL_KLEIN : (activeAccent[t] ? COL_CONCRETE_WHITE : (whiteOut[t] ? COL_CONCRETE_WHITE : COL_KLEIN_BRIGHT));
                int topCol = hov[t] ? COL_CONCRETE_WHITE : (whiteOut[t] ? 0xAAEDF3FF : COL_BORDER_DIM);

                HeroUi3DHelper.emitSkewQuad(buf, panelMat, x0[t] + 3f, 2.5f, x1[t] + 3f, btnH + 2.5f,
                        skew, bz - 7.0f, hov[t] ? COL_BACKING_ACTIVE : 0x581448FF);
                HeroUi3DHelper.emitSkewExtrudeRim(buf, panelMat, x0[t], 0f, x1[t], btnH,
                        skew, bz, bz - 4.0f, hov[t] ? COL_KLEIN : COL_EXTRUDE_SIDE,
                        hov[t] ? COL_KLEIN_BRIGHT : COL_EXTRUDE_LIP);
                HeroUi3DHelper.emitSkewQuad(buf, panelMat, x0[t], 0f, x1[t], btnH, skew, bz, bg);
                HeroUi3DHelper.emitSkewBand(buf, panelMat, x0[t], x1[t], 0f, btnH, 0f, 1.2f, skew, bz + 0.1f, topCol);
                HeroUi3DHelper.emitSkewBand(buf, panelMat, x0[t], x1[t], 0f, btnH, btnH - 2.3f, btnH, skew, bz + 0.1f, footCol);
                HeroUi3DHelper.emitSkewBand(buf, panelMat, x0[t], x0[t] + 3.2f, 0f, btnH, 2.2f, 7.6f, skew, bz + 0.15f, footCol);
            }
        }

        // Row 1 below y=27 datum: Original "控制面板" skewed badge + "目标: Herobrine"
        float ty = 25.5f;
        float mSkew = 4.0f;
        HeroUi3DHelper.emitSkewQuad(buf, panelMat, 3f, ty + 2.5f, dashW + targetW + 3f, ty + 14.5f, mSkew, -6.0f, 0x551448FF);
        HeroUi3DHelper.emitSkewQuad(buf, panelMat, 0f, ty, dashW, ty + 12f, mSkew, 0f, COL_CONCRETE_WHITE);
        HeroUi3DHelper.emitSkewQuad(buf, panelMat, dashW, ty, dashW + targetW, ty + 12f, mSkew, 0f, 0xE6050914);
        HeroUi3DHelper.emitSkewBand(buf, panelMat, dashW, dashW + targetW, ty, ty + 12f, ty + 10.6f, ty + 12f, mSkew, 0.08f, COL_KLEIN_BRIGHT);

        // Row 2: Original "当前状态" & "实体 ID"
        float iy = ty + 14.0f;
        HeroUi3DHelper.emitSkewQuad(buf, panelMat, 0f, iy, infoW, iy + 11.5f, 3.6f, -1.0f, 0xEE050914);
        HeroUi3DHelper.emitSkewQuad(buf, panelMat, 0f, iy, 3.5f, iy + 11.5f, 3.6f, -0.8f, COL_KLEIN);
        HeroUi3DHelper.flushColorQuads(buf);

        Component[] labels = {apiLabel, skinLabel, exitLabel};
        for (int t = 0; t < 3; t++) {
            float bz = hov[t] ? 7.9f : 0.4f;
            int fg = hov[t] ? COL_VOID_INK : COL_TEXT_WHITE;
            Matrix4f txtMat = new Matrix4f(panelMat).translate(0f, 0f, bz);
            String clipped = clipText(font, labels[t].getString(), Math.round(x1[t] - x0[t] - 8f));
            float cx = (x0[t] + x1[t]) * 0.5f + skew * 0.5f;
            HeroUi3DHelper.drawCenteredText3D(font, textBuf, txtMat, clipped, cx, 4.5f, fg);
        }

        Matrix4f hdrTxtMat = new Matrix4f(panelMat).translate(0f, 0f, 0.4f);
        HeroUi3DHelper.drawText3D(font, textBuf, hdrTxtMat, dashStr, 7.0f, ty + 2.0f, COL_VOID_INK);
        HeroUi3DHelper.drawText3D(font, textBuf, hdrTxtMat, targetStr, dashW + 7.5f, ty + 2.0f, COL_TEXT_WHITE);

        Matrix4f subMat = new Matrix4f(panelMat).translate(0f, 0f, -0.6f);
        int mindW = font.width(mindLine);
        HeroUi3DHelper.drawText3D(font, textBuf, subMat, mindLine, 7.5f, iy + 1.8f, 0xFF70D8FF);
        HeroUi3DHelper.drawText3D(font, textBuf, subMat, idLine, 15.5f + mindW, iy + 1.8f, COL_TEXT_MUTED);
        textBuf.endBatch();
    }

    private void renderBottomLeft3D(Matrix4f persp, Font font, MultiBufferSource.BufferSource textBuf,
                                    HeroChannelModel.Host host, int width, int height,
                                    float timeSec, float reveal, boolean anyConfirming) {
        if (reveal < 0.20f) return;

        int stripW = stripWidth(width);
        HeroEntity hero = HeroChannelModel.realHero(host.minecraft(), host.entityId());
        int trust = hero != null ? hero.getTrustLevel() : 0;
        boolean battle = hero != null && hero.isBattleModeActive();

        String trustLabel = Component.translatable("gui.herobrine_companion.trust_level").getString() + " " + trust;
        String battleStr = Component.translatable("gui.herobrine_companion.battle_mode_status").getString() + ": "
                + Component.translatable(battle ? "gui.herobrine_companion.battle_mode_status_on"
                        : "gui.herobrine_companion.battle_mode_status_off").getString();
        String syncLabel = Component.translatable("gui.herobrine_companion.sync_status").getString();
        String pctStr = Mth.clamp(trust, 0, 100) + "%";

        float trustBadgeW = Math.max(54f, font.width(trustLabel) + 14f);
        float topLineW = trustBadgeW + 10f + font.width(battleStr) + 12f;
        float panelW = Mth.clamp(Math.max(166f, topLineW), 162f, Math.min(220f, width * 0.30f));
        float panelH = 49f;

        float yaw = 16.5f + smoothMouseNx * 2.4f;
        float pitch = 7.5f - smoothMouseNy * 1.3f;
        float roll = -1.0f;
        Matrix4f panelMat = HeroUi3DHelper.buildPanelMatrix(
                width, height, stripW + 10f, height - 56f, 4f, yaw, pitch, roll
        );

        BufferBuilder buf = HeroUi3DHelper.beginColorQuads();
        HeroUi3DHelper.emitDoubleChamfer(buf, panelMat, 5f, 4f, panelW, panelH, 6f, 10f, -9.5f, COL_BACKING_BLUE);
        HeroUi3DHelper.emitChamferExtrudeRim(buf, panelMat, 0f, 0f, panelW, panelH, 6f, 10f, 0f, -4.0f, COL_EXTRUDE_SIDE, COL_EXTRUDE_LIP);
        HeroUi3DHelper.emitDoubleChamfer(buf, panelMat, 0f, 0f, panelW, panelH, 6f, 10f, 0f, 0xF3040712);
        HeroUi3DHelper.emitChamferLeftSpine(buf, panelMat, 0f, 0f, panelH, 6f, 2.5f, 0.1f, anyConfirming ? COL_ALERT : COL_KLEIN);

        // Skewed Trust Badge
        float tSkew = 4.0f;
        HeroUi3DHelper.emitSkewQuad(buf, panelMat, 3f, 2f, 3f + trustBadgeW, 14f, tSkew, 0.15f,
                anyConfirming ? COL_ALERT : COL_CONCRETE_WHITE);

        // 10 skewed parallelogram capacitor cells (sync progress bar matching original trust tier color + white peak)
        int cells = 10;
        float barY0 = 28f;
        float barY1 = 35f;
        float cSkew = 3.2f;
        float cGap = 2.2f;
        float usableW = panelW - 18f;
        float cellW = Math.max(4f, (usableW - (cells - 1) * cGap) / cells);
        int litCells = Math.round((Mth.clamp(trust, 0, 100) / 100.0f) * cells);
        int tierCol = trust < 30 ? 0xFFFF4658 : (trust < 70 ? 0xFFFFD84A : COL_KLEIN_BRIGHT);
        for (int c = 0; c < cells; c++) {
            float cx0 = 7f + c * (cellW + cGap);
            int cCol = c < litCells ? (c == litCells - 1 ? 0xFFFFFFFF : tierCol) : 0x44223054;
            HeroUi3DHelper.emitSkewQuad(buf, panelMat, cx0, barY0, cx0 + cellW, barY1, cSkew, 0.2f, cCol);
        }

        // Bottom asymmetric split rule
        float beat = 0.5f + 0.5f * (float) Math.sin(timeSec * (battle ? 8.0f : 3.0f));
        int footCol = anyConfirming ? COL_ALERT : (beat > 0.65f ? 0xFFFFFFFF : COL_KLEIN);
        HeroUi3DHelper.emitQuad(buf, panelMat, 2f, panelH - 2.2f, panelW * 0.72f, panelH, 0.25f, footCol);
        HeroUi3DHelper.emitQuad(buf, panelMat, panelW * 0.76f, panelH - 2.7f, panelW - 10f, panelH, 0.25f, COL_KLEIN_BRIGHT);
        HeroUi3DHelper.flushColorQuads(buf);

        Matrix4f txtMat = new Matrix4f(panelMat).translate(0f, 0f, 0.45f);
        HeroUi3DHelper.drawText3D(font, textBuf, txtMat, trustLabel, 10f, 4f, COL_VOID_INK);
        HeroUi3DHelper.drawText3D(font, textBuf, txtMat, battleStr, panelW - font.width(battleStr) - 7f, 4f,
                battle ? 0xFF70E0FF : COL_TEXT_WHITE);
        HeroUi3DHelper.drawText3D(font, textBuf, txtMat, syncLabel, 7f, 17f, 0xFF8AA2CE);
        HeroUi3DHelper.drawText3D(font, textBuf, txtMat, pctStr, panelW - font.width(pctStr) - 9f, 17f, COL_TEXT_WHITE);
        textBuf.endBatch();
    }

    private void renderActionRail3D(Matrix4f persp, Font font, MultiBufferSource.BufferSource textBuf,
                                    int width, int height, int mouseX, int mouseY,
                                    float dt, float effScroll, float timeSec, float reveal) {
        if (actions.isEmpty() || reveal < 0.08f) return;

        float railW = Mth.clamp(width * 0.300f, 160f, 224f);
        float topEdge = 33f;
        float botEdge = height - 9f;
        float railH = Math.max(120f, botEdge - topEdge);
        float centerY = topEdge + railH * 0.5f;
        float anchorX = width - 8f;

        float yaw = -21.5f + smoothMouseNx * 2.6f;
        float pitch = 2.8f - smoothMouseNy * 1.2f;
        float roll = -1.4f;
        Matrix4f wingMat = HeroUi3DHelper.buildPanelMatrix(width, height, anchorX, centerY, 0f, yaw, pitch, roll);

        float x0 = -railW;
        float y0 = -railH * 0.5f;
        float headerH = 24f;
        float listTop = y0 + headerH + 4f;
        float listBot = y0 + railH - 4f;
        float listH = Math.max(20f, listBot - listTop);
        float viewMid = (listTop + listBot) * 0.5f;
        float halfSpan = Math.max(1f, listH * 0.5f);

        float rowH = 22f;
        float rowGap = 4.5f;
        float stride = rowH + rowGap;
        float contentH = Math.max(0f, actions.size() * stride - rowGap);
        this.maxScroll = Math.max(0f, contentH - listH);
        this.targetScroll = Mth.clamp(this.targetScroll, 0f, this.maxScroll);
        this.smoothScroll = Mth.clamp(this.smoothScroll, -16f, this.maxScroll + 16f);

        quadRailViewport = HeroUi3DHelper.projectQuad(persp, wingMat, width, height, x0 - 20f, listTop, 2f, listBot, 0f);

        float trackX = -5.5f;
        quadScrollTrack = maxScroll > 0.5f
                ? HeroUi3DHelper.projectQuad(persp, wingMat, width, height, trackX - 5f, listTop, 2f, listBot, 1.5f)
                : null;
        if (quadScrollTrack != null) {
            cachedTrackPixelH = Math.max(20f, Math.abs(quadScrollTrack[3] - quadScrollTrack[1]));
        }

        if (maxScroll > 0.5f) {
            BufferBuilder scrollBuf = HeroUi3DHelper.beginColorQuads();
            float thumbH = Mth.clamp((listH / Math.max(1f, contentH)) * listH, 18f, listH);
            float scrollFrac = Mth.clamp(effScroll / maxScroll, 0f, 1f);
            float thumbY = listTop + scrollFrac * (listH - thumbH);
            HeroUi3DHelper.emitQuad(scrollBuf, wingMat, trackX, listTop, trackX + 2.6f, listBot, 1.0f, 0x44223052);
            HeroUi3DHelper.emitQuad(scrollBuf, wingMat, trackX - 0.6f, thumbY, trackX + 3.2f, thumbY + thumbH, 2.2f,
                    draggingScroll ? COL_CONCRETE_WHITE : COL_KLEIN_BRIGHT);
            HeroUi3DHelper.flushColorQuads(scrollBuf);
        }

        // Prepare visible scrollable command blades with 3D cylindrical portal folding & kinetic velocity wave
        float velWave = Mth.clamp(smoothVel * 0.0042f, -1.0f, 1.0f);
        record BladeRender(int idx, HeroChannelModel.ActionSpec spec, Matrix4f mat, float sw,
                           boolean hov, float alpha, float zSort, int cantOffset) {}
        List<BladeRender> blades = new ArrayList<>();
        float rowRightX = maxScroll > 0.5f ? -11f : -2f;
        float baseRowW = (railW - 10f) + rowRightX;

        for (int i = 0; i < actions.size(); i++) {
            float ry = listTop + i * stride - effScroll;
            if (ry + rowH < listTop - 18f || ry > listBot + 18f) {
                rowHover[i] = Math.max(0f, rowHover[i] - dt * 8f);
                continue;
            }

            float rowRev = Mth.clamp((reveal - 0.06f - Math.min(8, i) * 0.032f) / 0.28f, 0f, 1f);
            if (rowRev <= 0.01f) continue;

            float rowMidY = ry + rowH * 0.5f;
            float norm = (rowMidY - viewMid) / halfSpan;
            float outTop = Math.max(0f, listTop - ry);
            float outBot = Math.max(0f, (ry + rowH) - listBot);
            float outPx = Math.max(outTop, outBot);
            float portalDir = outTop > 0f ? -1f : (outBot > 0f ? 1f : 0f);
            float portalT = Mth.clamp(outPx / 22.0f, 0f, 1.0f);
            float portalFade = portalT <= 0.06f ? 1.0f : Mth.clamp(1.0f - (portalT - 0.06f) / 0.70f, 0f, 1f);
            float alpha = portalFade * rowRev;
            if (alpha <= 0.05f) {
                rowHover[i] = Math.max(0f, rowHover[i] - dt * 8f);
                continue;
            }

            // Asymmetric Neo-Constructivist cantilever silhouette + portal gate fold + kinetic scroll wave
            int staggerMod = i % 3;
            float cant = staggerMod == 0 ? -9f : (staggerMod == 1 ? 0f : -5f);
            float sw = baseRowW - cant;
            float rowLeftRest = rowRightX - sw;

            float edgeZ = -34.0f * portalT * portalT;
            float edgePitch = portalDir * portalT * 32.0f;
            float edgeShiftX = 22.0f * portalT * portalT;
            float velPitch = -velWave * 6.5f;
            float velShiftX = Math.abs(velWave) * ((float) Math.sin(norm * 2.1f) * 4.5f + Math.abs(norm) * 6.0f);
            float velShiftZ = (1.0f - Math.min(1f, Math.abs(norm))) * Math.abs(velWave) * 7.0f;

            Matrix4f restMat = HeroUi3DHelper.buildLocalTiltedMatrix(
                    wingMat, rowLeftRest + sw * 0.5f, rowMidY,
                    edgeShiftX + velShiftX, 0f, edgeZ + velShiftZ,
                    edgePitch + velPitch, 0f
            );

            float[] hitQuad = null;
            boolean inClickableViewport = rowMidY >= listTop && rowMidY <= listBot && alpha >= 0.55f;
            if (inClickableViewport) {
                hitQuad = HeroUi3DHelper.projectQuad(persp, restMat, width, height, rowLeftRest, ry, rowRightX, ry + rowH, 0f);
                visibleHits.add(new ActionHit(i, hitQuad));
            }
            boolean hov = hitQuad != null && HeroUi3DHelper.pointInQuad(mouseX, mouseY, hitQuad)
                    && !HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadScrollTrack);

            float targetHov = hov ? 1.0f : 0.0f;
            rowHover[i] += (targetHov - rowHover[i]) * Math.min(1f, dt * 16.0f);
            float hAnim = rowHover[i];

            float revealX = (1.0f - easeOutCubic(rowRev)) * 42.0f;
            float hoverShiftX = -7.0f * hAnim;
            float liftZ = 15.0f * hAnim;
            float hoverYaw = 4.2f * hAnim;

            Matrix4f finalMat = HeroUi3DHelper.buildLocalTiltedMatrix(
                    wingMat, rowLeftRest + sw * 0.5f, rowMidY,
                    revealX + edgeShiftX + velShiftX + hoverShiftX, 0f, edgeZ + velShiftZ + liftZ,
                    edgePitch + velPitch, hoverYaw
            );
            blades.add(new BladeRender(i, actions.get(i), finalMat, sw, hov, alpha, edgeZ + velShiftZ + liftZ, staggerMod));
        }

        // Strict back-to-front painter's sort so hovered/popped blades overlap folded & resting neighbors cleanly
        blades.sort(Comparator.comparingDouble(b -> b.zSort));

        for (BladeRender b : blades) {
            HeroChannelModel.ActionSpec spec = b.spec;
            boolean unlocked = spec.isUnlocked();
            boolean confirming = spec.isConfirming();
            float hAnim = rowHover[b.idx];

            int staggerMod = b.cantOffset;
            float cant = staggerMod == 0 ? -9f : (staggerMod == 1 ? 0f : -5f);
            float sw = b.sw;
            float rx0 = rowRightX - sw;
            float ry = listTop + b.idx * stride - effScroll;
            float cutBladeTL = 7.0f;
            float cutBladeBR = 5.0f;

            int bg;
            int pylonCol;
            int ruleCol;
            if (confirming) {
                float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 16.0f);
                bg = pulse > 0.5f ? COL_ALERT : 0xEE5C0F1C;
                pylonCol = COL_VOID_INK;
                ruleCol = COL_TEXT_WHITE;
            } else if (!unlocked) {
                bg = b.hov ? 0xBA121622 : 0x99080B12;
                pylonCol = 0xFF555E70;
                ruleCol = 0x44505868;
            } else {
                bg = b.hov ? COL_CARD_ACTIVE : COL_CARD_BG;
                pylonCol = b.hov ? COL_KLEIN : (staggerMod == 0 ? COL_CONCRETE_WHITE : COL_KLEIN_BRIGHT);
                ruleCol = b.hov ? COL_KLEIN : COL_BORDER_DIM;
            }

            bg = HeroUi3DHelper.withAlphaMul(bg, b.alpha);
            pylonCol = HeroUi3DHelper.withAlphaMul(pylonCol, b.alpha);
            ruleCol = HeroUi3DHelper.withAlphaMul(ruleCol, b.alpha);

            BufferBuilder buf = HeroUi3DHelper.beginColorQuads();
            // Backing fin + 3D extruded bevel edge when hovered/confirming or prominently centered
            if (hAnim > 0.08f || confirming) {
                int bk = confirming ? HeroUi3DHelper.withAlphaMul(0x99FF2942, b.alpha)
                        : HeroUi3DHelper.withAlphaMul(COL_BACKING_ACTIVE, b.alpha * hAnim);
                HeroUi3DHelper.emitDoubleChamfer(buf, b.mat, rx0 + 4.5f, ry + 3.5f, sw - 2f, rowH, cutBladeTL, cutBladeBR, -6.5f, bk);
            }
            int exSide = HeroUi3DHelper.withAlphaMul(confirming ? 0xFF9E1022 : (b.hov ? COL_EXTRUDE_INV : COL_EXTRUDE_SIDE), b.alpha);
            int exLip = HeroUi3DHelper.withAlphaMul(confirming ? 0xFFFF7A8C : (b.hov ? COL_KLEIN_BRIGHT : COL_EXTRUDE_LIP), b.alpha);
            HeroUi3DHelper.emitChamferExtrudeRim(buf, b.mat, rx0, ry, sw, rowH, cutBladeTL, cutBladeBR, 0f, -(3.0f + 4.0f * hAnim), exSide, exLip);
            HeroUi3DHelper.emitDoubleChamfer(buf, b.mat, rx0, ry, sw, rowH, cutBladeTL, cutBladeBR, 0f, bg);
            HeroUi3DHelper.emitChamferLeftSpine(buf, b.mat, rx0, ry, rowH, cutBladeTL, b.hov ? 4.8f : 3.2f, 0.1f, pylonCol);

            // Structural open top rule & segmented Constructivist bottom bar
            HeroUi3DHelper.emitQuad(buf, b.mat, rx0 + cutBladeTL, ry, rowRightX, ry + 0.9f, 0.12f,
                    HeroUi3DHelper.withAlphaMul(b.hov ? COL_VOID_INK : COL_BORDER_DIM, b.alpha));
            HeroUi3DHelper.emitQuad(buf, b.mat, rx0, ry + rowH - 1.3f, rx0 + sw * 0.72f, ry + rowH, 0.12f, ruleCol);
            HeroUi3DHelper.emitQuad(buf, b.mat, rx0 + sw * 0.76f, ry + rowH - 1.9f, rowRightX - cutBladeBR, ry + rowH, 0.12f, pylonCol);

            // Mini index pill [01..21]
            int idxTagBg = HeroUi3DHelper.withAlphaMul(
                    confirming ? COL_VOID_INK : (b.hov ? COL_KLEIN : (unlocked ? 0xFF101D3E : 0xFF151924)), b.alpha);
            float idxX0 = rx0 + cutBladeTL + 2.5f;
            HeroUi3DHelper.emitQuad(buf, b.mat, idxX0, ry + 5f, idxX0 + 16f, ry + 15.5f, 0.15f, idxTagBg);

            if (confirming) {
                float progW = Math.max(2f, (sw - cutBladeTL - 4f) * (float) spec.confirmRemainingRatio());
                HeroUi3DHelper.emitQuad(buf, b.mat, rx0 + 2f, ry + rowH - 2.6f, rx0 + 2f + progW, ry + rowH - 0.4f, 0.2f,
                        HeroUi3DHelper.withAlphaMul(COL_CONCRETE_WHITE, b.alpha));
            }
            HeroUi3DHelper.flushColorQuads(buf);

            if (b.alpha >= 0.10f) {
                int txtAlpha = Math.max(12, Math.min(255, Math.round(b.alpha * 255f)));
                int idxTxtCol = ((confirming || b.hov) ? COL_TEXT_WHITE : (unlocked ? 0xFF8BB8FF : 0xFF6B7486));
                idxTxtCol = (txtAlpha << 24) | (idxTxtCol & 0x00FFFFFF);

                Matrix4f idxMat = new Matrix4f(b.mat).translate(0f, 0f, 0.35f);
                String numStr = String.format("%02d", b.idx + 1);
                HeroUi3DHelper.drawText3D(font, textBuf, idxMat, numStr, idxX0 + 2.5f, ry + 6.5f, idxTxtCol);

                Component lblComp = spec.label();
                String rawStr = lblComp.getString();
                float availW = Math.max(40f, rowRightX - (idxX0 + 21f) - 6f);
                int measuredW = font.width(lblComp);
                float txtScale = measuredW > availW ? Math.max(0.76f, availW / measuredW) : 1.0f;
                float drawX = idxX0 + 20f;
                float drawY = ry + (rowH - 8.0f * txtScale) * 0.5f;

                Matrix4f lblMat = new Matrix4f(b.mat).translate(drawX, drawY, 0.38f).scale(txtScale, txtScale, 1f);
                if (confirming || b.hov) {
                    int baseCol = (txtAlpha << 24) | (COL_VOID_INK & 0x00FFFFFF);
                    String fitted = clipText(font, rawStr, Math.round(availW / txtScale));
                    HeroUi3DHelper.drawText3D(font, textBuf, lblMat, fitted, 0f, 0f, baseCol);
                } else {
                    int baseCol = (txtAlpha << 24) | ((unlocked ? COL_TEXT_WHITE : 0xFF707A8C) & 0x00FFFFFF);
                    if (measuredW * txtScale > availW + 2f) {
                        String fitted = clipText(font, rawStr, Math.round(availW / txtScale));
                        HeroUi3DHelper.drawText3D(font, textBuf, lblMat, fitted, 0f, 0f, baseCol);
                    } else {
                        HeroUi3DHelper.drawText3D(font, textBuf, lblMat, lblComp, 0f, 0f, baseCol);
                    }
                }
            }
            textBuf.endBatch();

            if (b.hov) {
                Component tip = spec.tooltip();
                if (tip != null) {
                    pendingTooltip = tip;
                }
            }
        }

        // Fixed Top Header Cap drawn LAST so scrolled top blades fold cleanly behind it
        float cutTL = 11f;
        float cutBR = 6f;
        BufferBuilder hdrBuf = HeroUi3DHelper.beginColorQuads();
        HeroUi3DHelper.emitDoubleChamfer(hdrBuf, wingMat, x0 + 5f, y0 + 4f, railW - 3f, headerH, cutTL, cutBR, -7.5f, COL_BACKING_BLUE);
        HeroUi3DHelper.emitChamferExtrudeRim(hdrBuf, wingMat, x0, y0, railW, headerH, cutTL, cutBR, 3.0f, -1.5f, COL_EXTRUDE_SIDE, COL_EXTRUDE_LIP);
        HeroUi3DHelper.emitDoubleChamfer(hdrBuf, wingMat, x0, y0, railW, headerH, cutTL, cutBR, 3.0f, 0xFA060D20);
        HeroUi3DHelper.emitChamferLeftSpine(hdrBuf, wingMat, x0, y0, headerH, cutTL, 3.5f, 3.1f, COL_KLEIN);
        HeroUi3DHelper.emitQuad(hdrBuf, wingMat, x0 + cutTL, y0, 0f, y0 + 1.1f, 3.12f, COL_CONCRETE_WHITE);
        HeroUi3DHelper.emitQuad(hdrBuf, wingMat, x0, y0 + headerH - 1.6f, -cutBR, y0 + headerH, 3.12f, COL_KLEIN_BRIGHT);
        HeroUi3DHelper.flushColorQuads(hdrBuf);

        int firstVisibleIdx = Math.max(0, Math.min(actions.size() - 1, Math.round(effScroll / stride)));
        Matrix4f hdrTxtMat = new Matrix4f(wingMat).translate(0f, 0f, 3.5f);
        String availTitle = Component.translatable("gui.herobrine_companion.available_actions").getString();
        String countBadge = String.format("%02d / %02d", firstVisibleIdx + 1, actions.size());
        HeroUi3DHelper.drawText3D(font, textBuf, hdrTxtMat, availTitle, x0 + cutTL + 5f, y0 + 7.5f, COL_TEXT_WHITE);
        HeroUi3DHelper.drawText3D(font, textBuf, hdrTxtMat, countBadge, -font.width(countBadge) - 9f, y0 + 8.0f, 0xFF7EA6FF);
        textBuf.endBatch();
    }

    public boolean mouseClicked(HeroChannelModel.Host host, double mouseX, double mouseY, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }

        if (HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadBtnApi)) {
            playClick();
            ClientHooks.toggleApiEnabled();
            return true;
        }
        if (HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadBtnSkin)) {
            playClick();
            host.minecraft().setScreen(new HeroSkinScreen(host.entityId()));
            return true;
        }
        if (HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadBtnExit)) {
            playClick();
            host.closeScreen();
            return true;
        }

        if (maxScroll > 0.5f && HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadScrollTrack)) {
            draggingScroll = true;
            dragStartY = mouseY;
            dragStartScroll = targetScroll;
            float frac = Mth.clamp((float) ((mouseY - quadScrollTrack[1]) / cachedTrackPixelH), 0f, 1f);
            targetScroll = frac * maxScroll;
            return true;
        }

        for (ActionHit hit : visibleHits) {
            if (HeroUi3DHelper.pointInQuad(mouseX, mouseY, hit.quad) && hit.actionIndex < actions.size()) {
                HeroChannelModel.ActionSpec spec = actions.get(hit.actionIndex);
                if (spec.isUnlocked()) {
                    playClick();
                    spec.trigger();
                }
                return true;
            }
        }
        return false;
    }

    public boolean mouseDragged(double mouseX, double mouseY, int button) {
        if (draggingScroll && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && maxScroll > 0.5f) {
            float dy = (float) (mouseY - dragStartY);
            float scale = maxScroll / Math.max(24f, cachedTrackPixelH * 0.72f);
            targetScroll = Mth.clamp(dragStartScroll + dy * scale, 0f, maxScroll);
            return true;
        }
        return false;
    }

    public boolean mouseReleased(int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingScroll) {
            draggingScroll = false;
            return true;
        }
        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (maxScroll <= 0.5f) return false;
        if (HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadRailViewport)
                || HeroUi3DHelper.pointInQuad(mouseX, mouseY, quadScrollTrack)) {
            float step = (float) (-delta * 34.0);
            float rawTarget = targetScroll + step;
            if (rawTarget < 0f) {
                scrollOvershoot = Mth.clamp(scrollOvershoot + (rawTarget * 0.35f), -16f, 0f);
            } else if (rawTarget > maxScroll) {
                scrollOvershoot = Mth.clamp(scrollOvershoot + ((rawTarget - maxScroll) * 0.35f), 0f, 16f);
            }
            targetScroll = Mth.clamp(rawTarget, 0f, maxScroll);
            return true;
        }
        return false;
    }

    public boolean keyPressed(int keyCode) {
        if (maxScroll <= 0.5f) return false;
        if (keyCode == GLFW.GLFW_KEY_DOWN) {
            targetScroll = Mth.clamp(targetScroll + 26.5f, 0f, maxScroll);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_UP) {
            targetScroll = Mth.clamp(targetScroll - 26.5f, 0f, maxScroll);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
            targetScroll = Mth.clamp(targetScroll + 132.5f, 0f, maxScroll);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_PAGE_UP) {
            targetScroll = Mth.clamp(targetScroll - 132.5f, 0f, maxScroll);
            return true;
        }
        return false;
    }

    private static String clipText(Font font, String text, int maxW) {
        if (font.width(text) <= maxW) return text;
        int ellW = font.width("..");
        return font.plainSubstrByWidth(text, Math.max(1, maxW - ellW)) + "..";
    }

    private static Component getMindStateText(SimpleNeuralNetwork.MindState state) {
        String suffix = switch (state) {
            case OBSERVER -> "observer";
            case PROTECTOR -> "protector";
            case JUDGE -> "judge";
            case PRANKSTER -> "prankster";
            case MAINTAINER -> "maintainer";
            case GLITCH_LORD -> "glitch_lord";
            case MONSTER_KING -> "monster_king";
            case REMINISCING -> "reminiscing";
        };
        return Component.translatable("gui.herobrine_companion.mind_state." + suffix);
    }

    private static String scrambleString(String target, float progress, int frameSeed) {
        float p = Mth.clamp(progress, 0f, 1f);
        int revealed = Math.round(target.length() * p);
        StringBuilder sb = new StringBuilder(target.length());
        for (int i = 0; i < target.length(); i++) {
            char c = target.charAt(i);
            if (i < revealed || Character.isWhitespace(c)) {
                sb.append(c);
            } else {
                int idx = Math.abs((frameSeed * 31 + i * 17) % SCRAMBLE_CHARS.length());
                sb.append(SCRAMBLE_CHARS.charAt(idx));
            }
        }
        return sb.toString();
    }

    private static void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static float easeOutCubic(float t) {
        float u = 1.0f - Mth.clamp(t, 0f, 1f);
        return 1.0f - u * u * u;
    }
}
