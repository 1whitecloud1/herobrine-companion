package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext.Body;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext.Pose;

import java.util.Objects;

/** A visit-local location, including geometry; a recycled native handle alone never identifies a place. */
public record DesktopDialogueLocation(int display, int displays, String horizontal, String vertical,
                                      Object displayBounds, DesktopScene.Window support) {
    public static DesktopDialogueLocation capture(Body body, DesktopScene scene, long now) {
        if (body == null || scene == null || body.display() <= 0 || body.display() > scene.displays().size()
                || body.observedNanos() == Long.MIN_VALUE || now < body.observedNanos()
                || now - body.observedNanos() > 3_000_000_000L
                || body.pose() != Pose.SEATED && body.pose() != Pose.STANDING) return null;
        var displays = scene.displays().stream().sorted(java.util.Comparator.comparingInt(
                com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopMotion.Area::left)
                .thenComparingInt(com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopMotion.Area::top)).toList();
        var support = scene.windows().stream().filter(w -> w.id().equals(body.supportingWindow())).findFirst().orElse(null);
        if (body.supportingWindow() != null && support == null) return null;
        return new DesktopDialogueLocation(body.display(), body.displays(), body.horizontal(), body.vertical(),
                displays.get(body.display() - 1), support);
    }

    public boolean matches(Body body, DesktopScene scene, long now) {
        return equals(capture(body, scene, now));
    }

    public boolean exists(DesktopScene scene) {
        return scene != null && scene.displays().contains(displayBounds)
                && (support == null || scene.windows().stream().anyMatch(w -> Objects.equals(w, support)));
    }
}
