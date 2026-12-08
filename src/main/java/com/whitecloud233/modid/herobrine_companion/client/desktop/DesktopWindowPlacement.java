package com.whitecloud233.modid.herobrine_companion.client.desktop;

public record DesktopWindowPlacement(long gameWindow, float progress, boolean returning,
                                     DesktopScreenAnchor anchor, DesktopCrossingEdge edge) {
    public DesktopWindowPlacement(long gameWindow, float progress, boolean returning) {
        this(gameWindow, progress, returning, null, DesktopCrossingEdge.RIGHT);
    }

    public DesktopWindowPlacement(long gameWindow, float progress, boolean returning, DesktopScreenAnchor anchor) {
        this(gameWindow, progress, returning, anchor, DesktopCrossingEdge.RIGHT);
    }

    public DesktopWindowPlacement {
        progress = Math.max(0, Math.min(1, progress));
        edge = edge == null ? DesktopCrossingEdge.RIGHT : edge;
    }
}
