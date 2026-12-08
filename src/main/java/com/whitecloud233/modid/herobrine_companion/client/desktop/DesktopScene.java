package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.List;

/** Only window geometry crosses the native boundary; no window titles or contents are retained. */
public record DesktopScene(List<Window> windows, List<DesktopMotion.Area> displays, List<DesktopMotion.Area> workAreas) {
    public enum Occupancy { WINDOWED, OPEN, MAXIMIZED, FULLSCREEN }
    public record WindowId(long handle, int process) { }
    public record Window(WindowId id, int left, int top, int right, int bottom, boolean standable, boolean maximized) {
        public Window(WindowId id, int left, int top, int right, int bottom, boolean standable) {
            this(id, left, top, right, bottom, standable, false);
        }

        public Window {
            if (id == null || right <= left || bottom <= top) throw new IllegalArgumentException("Invalid desktop window bounds");
        }
    }
    public record Platform(WindowId window, int left, int right, int top, int frameLeft, int frameRight) {
        public boolean supports(double feetX, double halfWidth) { return feetX - halfWidth >= left && feetX + halfWidth <= right; }
    }

    public DesktopScene(List<Window> windows, List<DesktopMotion.Area> displays) {
        this(windows, displays, displays);
    }

    public DesktopScene {
        windows = List.copyOf(windows);
        displays = List.copyOf(displays);
        workAreas = List.copyOf(workAreas);
        if (displays.isEmpty()) throw new IllegalArgumentException("Desktop needs at least one display");
        if (workAreas.size() != displays.size()) throw new IllegalArgumentException("Each display needs a work area");
    }

    public List<Occupancy> occupancies(int size) { return DesktopDisplayOccupancy.classify(this, size); }

    public int displayIndexAt(double x, double y) {
        int nearest = 0;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < displays.size(); i++) {
            var display = displays.get(i);
            if (x >= display.left() && x < display.right() && y >= display.top() && y < display.bottom()) return i;
            double dx = Math.max(display.left() - x, Math.max(0, x - display.right()));
            double dy = Math.max(display.top() - y, Math.max(0, y - display.bottom()));
            double distance = dx * dx + dy * dy;
            if (distance < best) { nearest = i; best = distance; }
        }
        return nearest;
    }

    public DesktopMotion.Area bounds() {
        int left = Integer.MAX_VALUE, top = Integer.MAX_VALUE, right = Integer.MIN_VALUE, bottom = Integer.MIN_VALUE;
        for (var display : displays) {
            left = Math.min(left, display.left()); top = Math.min(top, display.top());
            right = Math.max(right, display.right()); bottom = Math.max(bottom, display.bottom());
        }
        return new DesktopMotion.Area(left, top, right, bottom);
    }
}
