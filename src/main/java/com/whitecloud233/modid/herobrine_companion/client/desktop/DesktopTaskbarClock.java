package com.whitecloud233.modid.herobrine_companion.client.desktop;

/** Locates the bottom clock band from display geometry alone. */
public final class DesktopTaskbarClock {
    private DesktopTaskbarClock() { }

    public static boolean near(DesktopScene scene, double x, double y, int size, DesktopScene.Occupancy occupancy) {
        if (scene == null || occupancy == DesktopScene.Occupancy.FULLSCREEN) return false;
        int primary = 0;
        for (int i = 0; i < scene.displays().size(); i++) {
            var d = scene.displays().get(i);
            if (d.left() <= 0 && d.right() > 0 && d.top() <= 0 && d.bottom() > 0) {
                primary = i;
                break;
            }
        }
        var display = scene.displays().get(primary);
        var work = scene.workAreas().get(primary);
        if (display.bottom() - work.bottom() < 24 || scene.displayIndexAt(x, y) != primary) return false;
        double band = Math.max(180, Math.min(280, size * .75));
        if (occupancy == DesktopScene.Occupancy.MAXIMIZED) band = Math.max(band, size * .58 + 1);
        return x >= Math.max(work.left(), work.right() - band) && x <= work.right()
                && Math.abs(y - work.bottom()) <= Math.max(24, size * .18);
    }
}
