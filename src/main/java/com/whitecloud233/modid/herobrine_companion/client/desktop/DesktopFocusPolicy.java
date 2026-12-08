package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.List;
import java.util.Objects;

/** Tracks display focus and deliberate placement; it never changes the avatar's position. */
final class DesktopFocusPolicy {
    record Frame(DesktopScene.Occupancy occupancy, DesktopMotion.Area workArea, boolean changed,
                 boolean resuming, boolean hidden, boolean manuallyPlaced) {
        boolean restricted() { return occupancy == DesktopScene.Occupancy.MAXIMIZED || occupancy == DesktopScene.Occupancy.FULLSCREEN; }
    }

    private DesktopScene scene;
    private int size;
    private List<DesktopScene.Occupancy> occupancies = List.of();
    private DesktopScene.Occupancy previous = DesktopScene.Occupancy.OPEN;
    private DesktopMotion.Area previousDisplay, previousWorkArea, placedDisplay;
    private boolean previousTopmost, pinned;
    private double placementUntil;

    void scene(DesktopScene next, int size) {
        if (scene == next && this.size == size) return;
        scene = next;
        this.size = size;
        occupancies = next.occupancies(size);
    }

    List<DesktopScene.Occupancy> occupancies() { return occupancies; }
    DesktopScene.Occupancy at(double x, double y) { return occupancies.get(scene.displayIndexAt(x, y)); }

    Frame observe(double x, double y, boolean topmost, double clock) {
        int index = scene.displayIndexAt(x, y);
        var occupancy = occupancies.get(index);
        var display = scene.displays().get(index);
        var workArea = scene.workAreas().get(index);
        boolean samePlacement = display.equals(placedDisplay);
        if (occupancy != DesktopScene.Occupancy.FULLSCREEN || !samePlacement) pinned = false;
        else if (clock < placementUntil) pinned = true;
        boolean manual = samePlacement && (pinned || clock < placementUntil);
        boolean changed = previous != occupancy || !Objects.equals(previousDisplay, display)
                || !Objects.equals(previousWorkArea, workArea)
                || (occupancy == DesktopScene.Occupancy.FULLSCREEN && previousTopmost != topmost);
        boolean resuming = (previous == DesktopScene.Occupancy.FULLSCREEN || previous == DesktopScene.Occupancy.MAXIMIZED)
                && occupancy != DesktopScene.Occupancy.FULLSCREEN && occupancy != DesktopScene.Occupancy.MAXIMIZED;
        previous = occupancy;
        previousDisplay = display;
        previousWorkArea = workArea;
        previousTopmost = topmost;
        return new Frame(occupancy, workArea, changed, resuming,
                occupancy == DesktopScene.Occupancy.FULLSCREEN && !topmost, manual);
    }

    void placed(double x, double y, double until) {
        placedDisplay = scene.displays().get(scene.displayIndexAt(x, y));
        placementUntil = until;
        pinned = at(x, y) == DesktopScene.Occupancy.FULLSCREEN;
    }

    void clearPlacement() {
        placedDisplay = null;
        placementUntil = 0;
        pinned = false;
    }

    boolean allowsRift(double fromX, double fromY, DesktopRoaming.Destination target) {
        return roaming(at(fromX, fromY)) && roaming(at(target.feetX(), target.feetY()));
    }

    boolean allowsPath(double fromX, double fromY, double toX, double toY) {
        double dx = toX - fromX, dy = toY - fromY;
        for (int i = 0; i < occupancies.size(); i++) {
            if (occupancies.get(i) != DesktopScene.Occupancy.FULLSCREEN) continue;
            var area = scene.displays().get(i);
            double enter = 0, exit = 1;
            if (Math.abs(dx) < .001) {
                if (fromX < area.left() || fromX >= area.right()) continue;
            } else {
                double a = (area.left() - fromX) / dx, b = (area.right() - fromX) / dx;
                enter = Math.max(enter, Math.min(a, b)); exit = Math.min(exit, Math.max(a, b));
            }
            if (Math.abs(dy) < .001) {
                if (fromY < area.top() || fromY >= area.bottom()) continue;
            } else {
                double a = (area.top() - fromY) / dy, b = (area.bottom() - fromY) / dy;
                enter = Math.max(enter, Math.min(a, b)); exit = Math.min(exit, Math.max(a, b));
            }
            if (enter < exit) return false;
        }
        return true;
    }

    private static boolean roaming(DesktopScene.Occupancy occupancy) {
        return occupancy == DesktopScene.Occupancy.OPEN || occupancy == DesktopScene.Occupancy.WINDOWED;
    }
}
