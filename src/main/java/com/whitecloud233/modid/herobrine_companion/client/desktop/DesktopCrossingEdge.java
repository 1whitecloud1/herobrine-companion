package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.List;

/**
 * Window boundary through which Herobrine crosses between the game viewport and the desktop.
 */
public enum DesktopCrossingEdge {
    RIGHT,
    LEFT,
    TOP,
    BOTTOM;

    public boolean horizontal() {
        return this == LEFT || this == RIGHT;
    }

    /**
     * Selects the most natural exit boundary based on the hero's projected screen anchor and
     * available desktop space outside each side of the game window.
     */
    public static DesktopCrossingEdge chooseExit(DesktopScreenAnchor anchor,
                                                 int windowX, int windowY, int windowWidth, int windowHeight,
                                                 int petSize, List<DesktopMotion.Area> displays) {
        if (anchor == null) {
            return RIGHT;
        }
        float dLeft = Math.max(0.02F, anchor.centerX());
        float dRight = Math.max(0.02F, 1.0F - anchor.centerX());
        float headY = Math.max(0.02F, anchor.feetY() - anchor.bodyHeight() * 0.5F);
        // Slightly favor horizontal doorway crossings unless the hero is very close to top/bottom edges.
        float dTop = headY * 1.45F;
        float dBottom = Math.max(0.02F, 1.0F - anchor.feetY()) * 1.45F;

        int safeW = Math.max(1, windowWidth);
        int safeH = Math.max(1, windowHeight);
        int margin = Math.max(24, petSize / 2);

        boolean hasLeft = hasDisplayPoint(displays, windowX - margin, windowY + safeH / 2);
        boolean hasRight = hasDisplayPoint(displays, windowX + safeW + margin, windowY + safeH / 2);
        boolean hasTop = hasDisplayPoint(displays, windowX + safeW / 2, windowY - margin);
        boolean hasBottom = hasDisplayPoint(displays, windowX + safeW / 2, windowY + safeH + margin);

        DesktopCrossingEdge best = RIGHT;
        float bestScore = Float.POSITIVE_INFINITY;
        DesktopCrossingEdge[] candidates = {RIGHT, LEFT, BOTTOM, TOP};
        float[] dists = {dRight, dLeft, dBottom, dTop};
        boolean[] open = {hasRight, hasLeft, hasBottom, hasTop};

        for (int i = 0; i < candidates.length; i++) {
            float score = dists[i] + (open[i] ? 0.0F : 10.0F);
            if (score < bestScore) {
                bestScore = score;
                best = candidates[i];
            }
        }
        return best;
    }

    /**
     * Selects the closest boundary of the game window to a desktop character position on return.
     */
    public static DesktopCrossingEdge chooseReturn(int petCenterX, int petCenterY,
                                                   int windowX, int windowY, int windowWidth, int windowHeight) {
        int safeW = Math.max(1, windowWidth);
        int safeH = Math.max(1, windowHeight);
        float dLeft = Math.abs(petCenterX - windowX) / (float) safeW;
        float dRight = Math.abs(petCenterX - (windowX + safeW)) / (float) safeW;
        float dTop = Math.abs(petCenterY - windowY) / (float) safeH * 1.15F;
        float dBottom = Math.abs(petCenterY - (windowY + safeH)) / (float) safeH * 1.15F;

        DesktopCrossingEdge[] candidates = {RIGHT, LEFT, BOTTOM, TOP};
        float[] dists = {dRight, dLeft, dBottom, dTop};
        DesktopCrossingEdge best = RIGHT;
        float bestDist = Float.POSITIVE_INFINITY;
        for (int i = 0; i < candidates.length; i++) {
            if (dists[i] < bestDist) {
                bestDist = dists[i];
                best = candidates[i];
            }
        }
        return best;
    }

    private static boolean hasDisplayPoint(List<DesktopMotion.Area> displays, int px, int py) {
        if (displays == null || displays.isEmpty()) {
            return true;
        }
        for (DesktopMotion.Area area : displays) {
            if (px >= area.left() && px <= area.right() && py >= area.top() && py <= area.bottom()) {
                return true;
            }
        }
        return false;
    }
}
