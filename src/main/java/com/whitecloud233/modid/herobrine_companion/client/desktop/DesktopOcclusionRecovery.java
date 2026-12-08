package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds a reachable landing or grip among the windows that actually cover the old foothold. */
final class DesktopOcclusionRecovery {
    record Climb(DesktopScene.Platform platform, double feetX) { }
    record Grip(DesktopWindowEdges.Edge edge, double gripY) { }
    private final Set<DesktopScene.WindowId> front = new HashSet<>();
    private final Set<DesktopScene.WindowId> covers = new HashSet<>();
    private final double x, y, halfWidth;
    private final int size;

    DesktopOcclusionRecovery(DesktopScene scene, DesktopScene.WindowId previous, double x, double y, int size) {
        this.x = x;
        this.y = y;
        this.size = size;
        halfWidth = size * DesktopMotion.FOOT_HALF_WIDTH;
        for (var window : scene.windows()) {
            if (window.id().equals(previous)) return;
            if (!window.standable()) continue;
            front.add(window.id());
            if (window.top() <= y + 4 && window.bottom() > y
                    && window.left() < x + halfWidth && window.right() > x - halfWidth) covers.add(window.id());
        }
        covers.clear(); // The original window disappeared.
    }

    boolean covered() { return !covers.isEmpty(); }

    Climb climb(List<DesktopScene.Platform> platforms) {
        Climb best = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (var p : platforms) {
            double height = y - p.top();
            if (!front.contains(p.window()) || height < -size * .25 || height > size * .85) continue;
            double target = Math.max(p.left() + halfWidth, Math.min(p.right() - halfWidth, x));
            double distance = Math.hypot(target - x, height);
            if (p.supports(target, halfWidth) && Math.abs(target - x) <= size * .55 && distance < nearest) {
                best = new Climb(p, target);
                nearest = distance;
            }
        }
        return best;
    }

    Grip grip(List<DesktopWindowEdges.Edge> edges) {
        Grip best = null;
        double nearest = size * .65;
        for (var edge : edges) {
            double distance = Math.abs(edge.x() - x);
            if (!covers.contains(edge.window()) || distance > nearest) continue;
            double grip = Math.max(edge.top() + size * .28, Math.min(edge.bottom() - size * .55, y - size * .59));
            if (edge.supports(grip, size)) {
                best = new Grip(edge, grip);
                nearest = distance;
            }
        }
        return best;
    }
}
