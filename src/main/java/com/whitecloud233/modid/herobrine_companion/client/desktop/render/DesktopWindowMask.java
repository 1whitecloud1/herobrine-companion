package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopWindowEdges;

import java.util.Arrays;

/** Cuts the inside half of a peek out of the transparent overlay, including cosmetic layers. */
public final class DesktopWindowMask {
    private DesktopWindowMask() { }

    public static void apply(DesktopPose pose, int[] pixels, int size) {
        int side = pose.action().action().peekSide();
        if (side == 0 || pose.dragging() || pose.eating() || pose.crossing() != null) return;
        int cut = Math.round(size * DesktopWindowEdges.peekCut(side, pose.action().weight()));
        for (int row = 0; row < size; row++)
            Arrays.fill(pixels, row * size + (side < 0 ? cut : 0), row * size + (side < 0 ? size : cut), 0);
    }
}
