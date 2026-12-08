package com.whitecloud233.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopCrackWipe;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPropLayout;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopVisualFx;
import com.whitecloud233.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.herobrine_companion.client.desktop.animation.DesktopActionState;
import net.minecraft.client.renderer.ShaderInstance;

import java.util.function.Consumer;

/**
 * Coordinates shader-driven cross-dimensional desktop VFX before and after the hero composite pass.
 */
final class DesktopAnomalyRenderer {
    private static final ByteBufferBuilder BUFFER = new ByteBufferBuilder(65_536);

    private DesktopAnomalyRenderer() { }

    static void drawBehind(DesktopPose pose) {
        DesktopActionState state = pose.action();
        if (!state.active() || state.weight() <= 0 || pose.dragging() || pose.eating() || pose.crossing() != null) return;
        DesktopAction action = state.action();
        if (action != DesktopAction.CONJURE_CHAIR && action != DesktopAction.RIFT) return;

        ShaderInstance vfx = DesktopShaders.vfx();
        if (vfx == null) return;

        beginPass();
        try {
            float time = (float) pose.seconds();
            float t = state.seconds();
            float fade = state.weight();
            if (action == DesktopAction.CONJURE_CHAIR) {
                drawChair(vfx, time, t, fade);
            } else {
                float open = Math.min(1F, t / 0.45F) * Math.min(1F, (action.duration() - t) / 0.55F);
                float cx = DesktopPropLayout.riftX(pose.facing());
                drawRiftBatch(vfx, time, open, buf ->
                        DesktopVfxQuad.quad(buf, cx - .085F, .25F, .17F, .50F, 0x8F36FF, fade));
                drawMotes(vfx, time, fade, cx, .49F, .13F, 16, false);
            }
        } finally {
            endPass();
        }
    }

    static void drawForeground(DesktopPose pose) {
        if (pose.crossing() != null) return;
        ShaderInstance vfx = DesktopShaders.vfx();
        if (vfx == null) return;

        DesktopActionState state = pose.action();
        DesktopVisualFx fx = pose.fx();
        boolean hasAction = state.active() && state.weight() > 0 && !pose.dragging() && !pose.eating();
        DesktopAction action = hasAction ? state.action() : DesktopAction.NONE;

        boolean drawKnock = action == DesktopAction.KNOCK;
        boolean residualCracks = fx.crackLife() > .005F && fx.crackLife() < .995F;
        boolean drawJournal = action == DesktopAction.JOURNAL_WRITE;
        boolean drawAlert = action == DesktopAction.WORLD_ALERT;
        boolean drawPats = action == DesktopAction.HEAD_PAT || action == DesktopAction.PAT_SHY;
        boolean drawFingertipMote = action == DesktopAction.FINGERTIP_MOTE;
        boolean drawVoidCatch = action == DesktopAction.VOID_CATCH;
        boolean drawCube = action == DesktopAction.POCKET_CUBE;
        boolean drawRiftStep = fx.riftOpen() > 0.01F || fx.riftShimmer() > 0.01F;
        boolean drawElectric = fx.electricArc() > 0.01F;
        boolean drawHologram = (fx.hologramAlpha() > 0.01F || fx.hologramDismiss() > 0.01F) && !pose.eating();

        if (!drawKnock && !residualCracks && !drawJournal && !drawAlert && !drawPats && !drawFingertipMote && !drawVoidCatch
                && !drawCube && !drawRiftStep && !drawElectric && !drawHologram) {
            return;
        }

        beginPass();
        try {
            float time = (float) pose.seconds();
            float t = state.seconds();
            float fade = state.weight();

            if (drawRiftStep) {
                if (fx.riftOpen() > 0.01F) {
                    float riftCenterX = DesktopPropLayout.stepX(fx.riftSide());
                    float width = DesktopPropLayout.stepWidth(fx.riftOpen());
                    drawRiftBatch(vfx, time, fx.riftOpen(), buf -> DesktopVfxQuad.quad(
                            buf, riftCenterX - width * 0.5F, 0.16F, width, 0.78F,
                            0x9238FF, Math.min(1F, fx.riftOpen() * 1.15F)));
                }
                if (fx.riftShimmer() > 0.01F) {
                    float cx = 0.5F + fx.riftSide() * 0.06F;
                    drawMotes(vfx, time * 1.6F, fx.riftShimmer(), cx, 0.62F, 0.22F, 22, true);
                }
            }

            boolean legacyCracks = drawKnock && t >= .12F && fx.crackSeed() == 0;
            if (residualCracks || legacyCracks) {
                float life = residualCracks ? fx.crackLife() : Math.min(1F, (t - .12F) / 2.65F);
                var segments = DesktopGlassCracks.cached(residualCracks ? fx.crackSeed() : fx.vfxSeed(),
                        DesktopCrackWipe.CENTER_X, DesktopCrackWipe.CENTER_Y);
                float pulse = drawKnock ? .85F + .15F * Math.max(0F, (float) Math.sin(t * 8)) : 0;
                emitMode(vfx, 2F, time, life, Math.max(pulse, fx.crackPulse()),
                        buf -> DesktopGlassCracks.emit(buf, segments, residualCracks ? 1F : fade));
            }
            if (drawKnock && t >= .12F) {
                float tapCycle = ((t * 8F) / (float) (Math.PI * 2.0)) % 1F;
                if (tapCycle < 0.35F) {
                    float r = 0.025F + tapCycle * 0.08F;
                    drawMotes(vfx, time * 2F, fade * (1F - tapCycle / 0.35F) * 0.75F, 0.375F, 0.38F, r, 6, false);
                }
            }

            if (drawJournal) {
                drawJournalWrite(vfx, time, t, fade);
            }

            if (drawAlert) {
                drawWorldAlert(vfx, time, fade);
            }

            if (drawPats) {
                drawMotes(vfx, time, fade * 0.85F, 0.50F, 0.24F, 0.18F, 8, false);
            }

            if (drawFingertipMote) {
                float mx = Math.max(0.08F, Math.min(0.92F, pose.pointer().x()));
                float my = Math.max(0.08F, Math.min(0.92F, pose.pointer().y()));
                drawMotes(vfx, time * 1.4F, fade, mx, my, 0.045F, 5, false);
            }

            if (drawVoidCatch) {
                drawMotes(vfx, time * 1.8F, fade * 0.9F, 0.50F, 0.72F, 0.16F, 10, true);
            }

            if (drawCube) {
                float crush = DesktopPocketCube.crushAmount(t);
                if (t < 3.36F) {
                    emitMode(vfx, 4F, time, crush, 1F, buf -> DesktopPocketCube.emitCube(buf, time, t, fade, fx.vfxSeed(), pose.facing()));
                }
                if (DesktopPocketCube.burstActive(t)) {
                    emitMode(vfx, 5F, time, 1F, 1F, buf -> DesktopPocketCube.emitBurstParticles(buf, t, fade, fx.vfxSeed(), pose.facing()));
                }
            }

            if (drawHologram) {
                RenderSystem.setShaderTexture(0, DesktopHologramEffect.HOLOGRAM_TEXTURE);
                emitMode(vfx, 1F, time, fx.hologramDismiss(), fx.hologramAlpha(),
                        buf -> DesktopHologramEffect.emitPanel(buf, pose, fx.hologramAlpha(), fx.hologramDismiss()));
                if (fx.hologramDismiss() > 0.01F) {
                    emitMode(vfx, 5F, time, 1F, 1F,
                            buf -> DesktopHologramEffect.emitDismissStreaks(buf, pose, fx.hologramDismiss(), fx.vfxSeed()));
                }
            }

            if (drawElectric) {
                emitMode(vfx, 3F, time, fx.electricArc(), fx.electricArc(),
                        buf -> DesktopLightningArcs.emit(buf, pose, fx.electricArc(), fx.vfxSeed()));
            }
        } finally {
            endPass();
        }
    }

    private static void drawChair(ShaderInstance vfx, float time, float actionSec, float fade) {
        float build = Math.min(1F, actionSec / 0.5F);
        float y = 0.64F + (1F - build) * 0.09F;
        emitMode(vfx, 4F, time, 0F, 1F, buf -> {
            DesktopVfxQuad.quad(buf, 0.34F, y - 0.23F, 0.32F, 0.025F, 0x9F64DF, fade);
            for (int i = 0; i < 5; i++) {
                float x = 0.34F + i * 0.064F;
                DesktopVfxQuad.quad(buf, x, y - 0.205F, 0.057F, 0.19F, i % 2 == 0 ? 0x3D2D52 : 0x52396A, fade * 0.96F);
            }
            DesktopVfxQuad.quad(buf, 0.315F, y, 0.37F, 0.035F, 0x67477D, fade);
            DesktopVfxQuad.quad(buf, 0.335F, y + 0.035F, 0.035F, 0.205F, 0x573B70, fade);
            DesktopVfxQuad.quad(buf, 0.63F, y + 0.035F, 0.035F, 0.205F, 0x573B70, fade);
        });
        drawMotes(vfx, time, fade * 0.75F, 0.5F, y, 0.23F, 12, false);
    }

    private static void drawJournalWrite(ShaderInstance vfx, float time, float actionSec, float fade) {
        float hover = 0.005F * (float) Math.sin(actionSec * 2.8);
        float px = 0.39F, py = 0.44F + hover;
        float progress = Math.max(0F, Math.min(1F, (actionSec - 0.3F) / 2.3F));
        emitMode(vfx, 5F, time, 1F, 1F, buf -> {
            DesktopVfxQuad.quad(buf, px - 0.006F, py - 0.006F, 0.162F, 0.182F, 0x9F8362, fade * 0.88F);
            DesktopVfxQuad.quad(buf, px, py, 0.15F, 0.17F, 0xEBDCC2, fade * 0.95F);
            DesktopVfxQuad.quad(buf, px, py, 0.15F, 0.012F, 0x7DF9FF, fade * 0.65F);
            for (int row = 0; row < 3; row++) {
                float rowStart = row / 3F;
                if (progress <= rowStart) continue;
                float fill = Math.min(1F, (progress - rowStart) * 3F);
                float lw = 0.105F * fill;
                float ly = py + 0.032F + row * 0.036F;
                DesktopVfxQuad.quad(buf, px + 0.02F, ly, lw, 0.011F, row == 0 ? 0x62C8FF : 0xA96EFF, fade * 0.88F);
            }
        });
        float handoff = Math.max(0F, Math.min(1F, (actionSec - 2.4F) / 0.7F));
        if (handoff > 0) {
            drawRiftBatch(vfx, time * 1.4F, handoff, buf ->
                    DesktopVfxQuad.quad(buf, 0.66F, 0.31F, 0.12F, 0.24F, 0xA450FF, fade * handoff));
        }
    }

    private static void drawWorldAlert(ShaderInstance vfx, float time, float fade) {
        float flicker = 0.65F + 0.35F * Math.abs((float) Math.sin(time * 15));
        float expand = 0.012F * (float) Math.sin(time * 6);
        int cyan = 0x9DF7FF;
        int crimson = 0xFF4D6D;
        int frameColor = Math.sin(time * 18) > 0 ? crimson : cyan;
        float left = 0.29F - expand, right = 0.71F + expand, top = 0.22F, bottom = 0.62F;
        emitMode(vfx, 5F, time, 1F, 1F, buf -> {
            DesktopVfxQuad.quad(buf, left, top, 0.055F, 0.009F, frameColor, fade * 0.9F * flicker);
            DesktopVfxQuad.quad(buf, left, top, 0.009F, 0.055F, frameColor, fade * 0.9F * flicker);
            DesktopVfxQuad.quad(buf, right - 0.055F, top, 0.055F, 0.009F, frameColor, fade * 0.9F * flicker);
            DesktopVfxQuad.quad(buf, right - 0.009F, top, 0.009F, 0.055F, frameColor, fade * 0.9F * flicker);
            DesktopVfxQuad.quad(buf, left, bottom - 0.009F, 0.055F, 0.009F, cyan, fade * 0.75F);
            DesktopVfxQuad.quad(buf, left, bottom - 0.055F, 0.009F, 0.055F, cyan, fade * 0.75F);
            DesktopVfxQuad.quad(buf, right - 0.055F, bottom - 0.009F, 0.055F, 0.009F, cyan, fade * 0.75F);
            DesktopVfxQuad.quad(buf, right - 0.009F, bottom - 0.055F, 0.009F, 0.055F, cyan, fade * 0.75F);
        });
    }

    private static void drawRiftBatch(ShaderInstance vfx, float time, float open, Consumer<BufferBuilder> emitter) {
        emitMode(vfx, 0F, time, open, open, emitter);
    }

    private static void drawMotes(ShaderInstance vfx, float time, float fade, float centerX, float centerY,
                                  float radius, int count, boolean voxels) {
        if (fade <= 0.01F) return;
        emitMode(vfx, 5F, time, voxels ? 1F : 0F, fade, buf -> {
            for (int i = 0; i < count; i++) {
                float phase = (time * 0.25F + i * 0.618034F) % 1F;
                float x = centerX + radius * (float) Math.sin(i * 2.4 + time * 0.7);
                float y = centerY + radius * (0.6F - phase * 1.2F);
                if (x < 0.04F || x > 0.96F || y < 0.04F || y > 0.96F) continue;
                float side = 0.011F + (i % 3) * 0.004F;
                int color = i % 3 == 0 ? 0xF0D6FF : (i % 3 == 1 ? 0xAC62F2 : 0x76E4FF);
                DesktopVfxQuad.quad(buf, x - side * 0.5F, y - side * 0.5F, side, side,
                        color, fade * (float) Math.sin(phase * Math.PI) * 0.92F);
            }
        });
    }

    private static void emitMode(ShaderInstance vfx, float mode, float time, float progress, float intensity,
                                 Consumer<BufferBuilder> emitter) {
        vfx.safeGetUniform("VfxState").set(mode, time, progress, intensity);
        BufferBuilder vertices = new BufferBuilder(BUFFER, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        try {
            emitter.accept(vertices);
            MeshData rendered = vertices.build();
            if (rendered == null) return;
            RenderSystem.setShader(() -> vfx);
            BufferUploader.drawWithShader(rendered);
        } finally {
            BUFFER.clear();
        }
    }

    private static void beginPass() {
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(1, 771, 1, 771);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
    }

    private static void endPass() {
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }
}
