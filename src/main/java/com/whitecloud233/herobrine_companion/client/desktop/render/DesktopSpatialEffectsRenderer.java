package com.whitecloud233.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.herobrine_companion.client.desktop.animation.DesktopAction;
import net.minecraft.client.renderer.GameRenderer;

/** Canvas-local traces for spatial encounters; never creates particles in the game world. */
final class DesktopSpatialEffectsRenderer {
    private static final ByteBufferBuilder BUFFER = new ByteBufferBuilder(8_192);
    private DesktopSpatialEffectsRenderer() { }

    static void draw(DesktopPose pose, boolean foreground) {
        var state = pose.action();
        if (!state.active() || state.weight() <= 0 || pose.dragging() || pose.eating() || pose.crossing() != null) return;
        DesktopAction action = state.action();
        boolean front = action == DesktopAction.FINGERTIP_MOTE || action == DesktopAction.CURSOR_NUDGE || action == DesktopAction.HAND_TAP;
        boolean behind = action.dodgeSide() != 0 || action == DesktopAction.VOID_CATCH || action == DesktopAction.WINDOW_JUMP;
        if (foreground ? !front : !behind) return;
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(770, 771, 1, 771);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        BufferBuilder buffer = new BufferBuilder(BUFFER, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        try {
            float t = state.seconds(), fade = state.weight();
            if (action.dodgeSide() != 0) afterimage(buffer, action.dodgeSide(), t, fade);
            else if (action == DesktopAction.HAND_TAP) {
                for (int i = 0; i < 4; i++) {
                    float angle = i * 1.57F + .4F, radius = .014F + t * .095F;
                    rect(buffer, pose.pointer().x() + radius * sin(angle), pose.pointer().y() + radius * sin(angle + 1.57F),
                            .009F, .009F, i % 2 == 0 ? 0xBC99FF : 0xDFFFFF, fade * (1 - state.progress()));
                }
            } else if (front) mote(buffer, pose, t, fade);
            else if (action == DesktopAction.VOID_CATCH) suspension(buffer, t, fade);
            else slit(buffer, pose.facing() < 0 ? 1 : -1, t, fade);
            var mesh = buffer.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        } finally {
            BUFFER.clear();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
    }

    private static void afterimage(BufferBuilder buffer, int side, float t, float fade) {
        float alpha = fade * (float) Math.exp(-t * 2.8);
        float cx = .5F - side * (.23F + .025F * sin(t * 12));
        for (int row = 0; row < 17; row++) {
            float y = .18F + row * .039F;
            float width = row < 3 ? .13F : row < 10 ? .20F : .11F;
            float shift = .012F * sin(row * 2.3 + t * 30);
            for (int pixel = 0; pixel < 5; pixel++) {
                if ((pixel + row) % 3 == 0) continue;
                rect(buffer, cx - width * .5F + pixel * width / 5 + shift, y, width / 6, .019F,
                        row < 3 ? 0xCFFBFF : 0x9867E8, alpha * .65F);
            }
        }
        rect(buffer, cx - .045F, .23F, .03F, .009F, 0xF0FFFF, alpha);
        rect(buffer, cx + .015F, .23F, .03F, .009F, 0xF0FFFF, alpha);
    }

    private static void mote(BufferBuilder buffer, DesktopPose pose, float t, float fade) {
        float handX = pose.pointer().handSide() < 0 ? .32F : .68F, handY = .48F;
        float reach = Math.max(0, Math.min(1, (t - .25F) / .65F));
        reach = reach * reach * (3 - 2 * reach);
        float tx = Math.max(handX - .17F, Math.min(handX + .17F, pose.pointer().x()));
        float ty = Math.max(handY - .16F, Math.min(handY + .16F, pose.pointer().y()));
        float x = handX + (tx - handX) * reach + .007F * sin(t * 4);
        float y = handY + (ty - handY) * reach + .007F * sin(t * 3.1);
        float pulse = .8F + .2F * sin(t * 8);
        rect(buffer, x - .035F, y - .035F, .07F, .07F, 0x6F3CC9, fade * .13F * pulse);
        rect(buffer, x - .018F, y - .018F, .036F, .036F, 0xAC7DFF, fade * .45F * pulse);
        rect(buffer, x - .006F, y - .006F, .012F, .012F, 0xE5FFFF, fade * pulse);
        for (int i = 0; i < 5; i++) {
            float phase = t * 2 + i * 1.2566F;
            rect(buffer, x + .028F * sin(phase), y + .021F * sin(phase + 1.57), .005F, .005F, 0xBF99FF, fade * .7F);
        }
    }

    private static void suspension(BufferBuilder buffer, float t, float fade) {
        for (int i = 0; i < 12; i++) {
            float phase = (float) (i * Math.PI * 2 / 12 + t * .7);
            float x = .5F + .18F * sin(phase), y = .86F + .025F * sin(phase + 1.57);
            rect(buffer, x - .014F, y, .028F, .006F, i % 3 == 0 ? 0xDFFAFF : 0x9B5CDE, fade * .7F);
        }
    }

    private static void slit(BufferBuilder buffer, int side, float t, float fade) {
        float x = .5F + side * .26F;
        for (int i = 0; i < 6; i++) {
            float y = .47F + i * .047F;
            float width = .008F + .005F * sin(i * 2 + t * 8);
            rect(buffer, x - width * 2, y, width * 4, .042F, 0x742DBA, fade * .25F);
            rect(buffer, x - width * .5F, y, width, .04F, 0xE1BFFF, fade * .8F);
        }
    }

    private static void rect(BufferBuilder buffer, float x, float y, float width, float height, int color, float opacity) {
        int alpha = Math.round(Math.max(0, Math.min(1, opacity)) * 255);
        if (alpha == 0) return;
        float left = (x - .5F) * 2.5F, right = (x + width - .5F) * 2.5F;
        float top = (.5F - y) * 2.5F, bottom = (.5F - y - height) * 2.5F;
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        buffer.addVertex(left, bottom, 0).setColor(r, g, b, alpha);
        buffer.addVertex(right, bottom, 0).setColor(r, g, b, alpha);
        buffer.addVertex(right, top, 0).setColor(r, g, b, alpha);
        buffer.addVertex(left, top, 0).setColor(r, g, b, alpha);
    }
    private static float sin(double value) { return (float) Math.sin(value); }
}
