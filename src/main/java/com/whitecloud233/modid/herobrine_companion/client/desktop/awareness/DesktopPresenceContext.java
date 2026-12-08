package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopMotion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;

import java.util.Comparator;

public record DesktopPresenceContext(Phase phase, Body body, boolean gameRunning) {
    public enum Phase { GAME, PREPARING, EXITING, COMMITTING, AWAY, ENTERING, RESTORING, UNAVAILABLE }
    public enum Pose { UNKNOWN, STANDING, WALKING, SEATED, FLOATING, DRAGGED }
    public record Body(Pose pose, int display, int displays, String horizontal, String vertical,
                       DesktopScene.WindowId supportingWindow, long observedNanos) {
        public static final Body UNKNOWN = new Body(Pose.UNKNOWN, 0, 0, "unknown", "unknown", null, Long.MIN_VALUE);
    }

    public DesktopPresenceContext {
        body = body == null ? Body.UNKNOWN : body;
        if (phase != Phase.AWAY) body = Body.UNKNOWN;
    }

    public boolean outsideGame() { return phase != Phase.GAME; }

    public static Body locate(DesktopScene scene, DesktopPose pose, double feetX, double feetY,
                              DesktopScene.WindowId supportingWindow, long now) {
        if (scene == null) return Body.UNKNOWN;
        var displays = scene.displays().stream().sorted(Comparator.comparingInt(DesktopMotion.Area::left)
                .thenComparingInt(DesktopMotion.Area::top)).toList();
        int monitor = -1;
        for (int i = 0; i < displays.size(); i++) {
            var area = displays.get(i);
            if (feetX >= area.left() && feetX < area.right() && feetY >= area.top() && feetY < area.bottom()) {
                monitor = i;
                break;
            }
        }
        String horizontal = "unknown", vertical = "unknown";
        if (monitor >= 0) {
            var area = displays.get(monitor);
            double x = (feetX - area.left()) / Math.max(1, area.right() - area.left());
            double y = (feetY - area.top()) / Math.max(1, area.bottom() - area.top());
            horizontal = x < .33 ? "left" : x > .67 ? "right" : "center";
            vertical = y < .33 ? "top" : y > .67 ? "bottom" : "center";
        }
        Pose posture = pose.dragging() ? Pose.DRAGGED : pose.sitting() >= .8F ? Pose.SEATED
                : pose.floating() ? Pose.FLOATING : pose.walking() ? Pose.WALKING : Pose.STANDING;
        return new Body(posture, monitor + 1, displays.size(), horizontal, vertical,
                pose.dragging() || pose.floating() ? null : supportingWindow, now);
    }
}
