package com.whitecloud233.modid.herobrine_companion.client.desktop;

/** Detects desktop changes from window geometry and pointer position alone. */
public final class DesktopSceneActivity {
    public record Observation(boolean cursorActive, boolean sceneChanged) { }
    private DesktopScene previous;
    private boolean pointerKnown;
    private int pointerX, pointerY;

    public Observation observe(DesktopScene scene, int x, int y) {
        boolean moved = pointerKnown && (Math.abs((long) x - pointerX) > 2 || Math.abs((long) y - pointerY) > 2);
        boolean changed = previous != null && scene != null && !previous.equals(scene);
        if (moved || !pointerKnown) { pointerX = x; pointerY = y; }
        pointerKnown = true;
        previous = scene;
        return new Observation(moved, changed);
    }
}
