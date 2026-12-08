package com.whitecloud233.modid.herobrine_companion.client.desktop;

/** Distinguishes a gentle head touch from a deliberate drag, without native API dependencies. */
public final class DesktopPointerGesture {
    private boolean pressed;
    private boolean head;
    private boolean dragging;
    private boolean patted;
    private int size;
    private double held;
    private double nextPat;

    public boolean press(int localX, int localY, int size) {
        cancel();
        this.size = size;
        pressed = true;
        head = localX >= size * .29 && localX <= size * .71
                && localY >= size * .07 && localY <= size * .36;
        dragging = !head;
        nextPat = .3;
        return dragging;
    }

    public boolean move(int dx, int dy) {
        if (!pressed) return false;
        if (!dragging && (Math.abs(dx) > Math.max(8, size * .16) || Math.abs(dy) > Math.max(8, size * .10)))
            dragging = true;
        return dragging;
    }

    public boolean advance(double deltaSeconds) {
        if (!pressed || !head || dragging) return false;
        held += Double.isFinite(deltaSeconds) ? Math.max(0, Math.min(.1, deltaSeconds)) : 0;
        if (held < nextPat) return false;
        nextPat = held + 3.4;
        patted = true;
        return true;
    }

    public boolean release() {
        boolean pat = pressed && head && !dragging && !patted;
        cancel();
        return pat;
    }

    public boolean pressed() { return pressed; }
    public void cancel() { pressed = head = dragging = patted = false; held = 0; }
}
