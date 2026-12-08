package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.List;

public final class DesktopSupport {
    public record Contact(double feetX, double feetY) { }
    private DesktopScene.Platform platform;
    private double fraction;

    public boolean attached() { return platform != null; }
    public DesktopScene.WindowId window() { return platform == null ? null : platform.window(); }
    DesktopScene.Platform surface() { return platform; }

    public Contact follow(List<DesktopScene.Platform> platforms, double halfWidth) {
        if (platform == null) return null;
        for (var next : platforms) {
            if (!next.window().equals(platform.window())) continue;
            double feet = next.frameLeft() + fraction * ((double) next.frameRight() - next.frameLeft());
            if (next.supports(feet, halfWidth)) {
                platform = next;
                return new Contact(feet, next.top());
            }
        }
        detach();
        return null;
    }

    public void attach(DesktopScene.Platform surface, double feetX) {
        platform = surface;
        fraction = (feetX - surface.frameLeft()) / ((double) surface.frameRight() - surface.frameLeft());
    }

    public boolean walkTo(double feetX, double halfWidth) {
        if (platform == null || !platform.supports(feetX, halfWidth)) { detach(); return false; }
        attach(platform, feetX);
        return true;
    }

    public void detach() { platform = null; }

    public static DesktopScene.Platform nearby(List<DesktopScene.Platform> platforms, double x, double y,
                                               double halfWidth, double tolerance) {
        DesktopScene.Platform nearest = null;
        double distance = tolerance;
        for (var surface : platforms) {
            double gap = Math.abs(y - surface.top());
            if (surface.supports(x, halfWidth) && gap <= distance) { nearest = surface; distance = gap; }
        }
        return nearest;
    }

    public static DesktopScene.Platform landing(List<DesktopScene.Platform> platforms, double fromX, double fromY,
                                                double toX, double toY, double halfWidth) {
        if (toY <= fromY) return null;
        DesktopScene.Platform landing = null;
        double first = 2;
        for (var surface : platforms) {
            double fraction = (surface.top() - fromY) / (toY - fromY);
            if (fraction <= 0 || fraction > 1 || fraction >= first) continue;
            double x = fromX + (toX - fromX) * fraction;
            if (surface.supports(x, halfWidth)) { first = fraction; landing = surface; }
        }
        return landing;
    }
}
