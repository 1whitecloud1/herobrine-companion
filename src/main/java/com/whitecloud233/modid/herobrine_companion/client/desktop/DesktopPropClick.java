package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;

public enum DesktopPropClick {
    NONE, CUBE, RIFT, RIFT_STEP, HOLOGRAM, PEEK;

    public static boolean exposed(DesktopPose pose, float u) {
        int side = pose.action().action().peekSide();
        if (side == 0) return true;
        float cut = DesktopWindowEdges.peekCut(side, pose.action().weight());
        return side < 0 ? u < cut : u >= cut;
    }

    public static DesktopPropClick at(DesktopPose pose, float u, float v) {
        if (pose.eating() || pose.dragging() || pose.crossing() != null || !exposed(pose, u)) return NONE;
        var state = pose.action();
        var fx = pose.fx();
        float facing = pose.facing();
        if (fx.hologramAlpha() > .15F && fx.hologramDismiss() == 0
                && near(u, v, DesktopPropLayout.hologramX(facing), DesktopPropLayout.hologramY(pose.seconds()), .16F, .12F)) return HOLOGRAM;
        if (fx.riftOpen() > .01F && near(u, v, DesktopPropLayout.stepX(fx.riftSide()), .55F,
                DesktopPropLayout.stepWidth(fx.riftOpen()) / 2 + .015F, .39F)) return RIFT_STEP;
        if (!state.active() || state.weight() == 0) return NONE;
        if (state.action() == DesktopAction.POCKET_CUBE && state.seconds() >= .12F && state.seconds() < DesktopPropLayout.CUBE_CRUSH
                && near(u, v, DesktopPropLayout.cubeX(facing), DesktopPropLayout.cubeY(pose.seconds()), .11F, .11F)) return CUBE;
        if (state.action() == DesktopAction.RIFT && near(u, v, DesktopPropLayout.riftX(facing), .5F, .095F, .26F)) return RIFT;
        var zone = DesktopHitZone.at(u, v, pose);
        if (state.action().peekSide() != 0 && zone != DesktopHitZone.OUTSIDE) return PEEK;
        if (state.action() == DesktopAction.GAME_WINDOW_PEEK && (zone == DesktopHitZone.HEAD || zone == DesktopHitZone.TORSO
                || zone == DesktopHitZone.SHOULDER || zone == DesktopHitZone.EYES)) return PEEK;
        return NONE;
    }

    private static boolean near(float u, float v, float x, float y, float w, float h) {
        return Math.abs(u - x) <= w && Math.abs(v - y) <= h;
    }
}
