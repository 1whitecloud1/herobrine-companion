package com.whitecloud233.modid.herobrine_companion.client.desktop;

/** Measures in screen pixels so a moving layered window cannot turn a drag back into a tap. */
public final class DesktopClickRecognizer {
    public enum Kind { NONE, CLICK_TAP, CLICK_DOUBLE_TAP, DRAG_RELEASE }
    public record Release(Kind kind, int originX, int originY, float u, float v) {
        public boolean tap() { return kind == Kind.CLICK_TAP || kind == Kind.CLICK_DOUBLE_TAP; }
    }

    private static final int SLOP = 6, TAP_MS = 260, DOUBLE_MS = 320;
    private int startX, startY, localX, localY, pressSize, x, y, lastTapX, lastTapY;
    private long pressedAt, lastTapAt;
    private boolean pressed, moved, hasLastTap;

    public void onPress(int screenX, int screenY, int localX, int localY, int size, long nowMs) {
        if (pressed) cancel();
        pressed = size > 0;
        moved = false;
        pressedAt = nowMs;
        pressSize = size;
        startX = x = screenX;
        startY = y = screenY;
        this.localX = localX;
        this.localY = localY;
    }

    public boolean onDragMove(int screenX, int screenY) {
        if (!pressed) return false;
        x = screenX;
        y = screenY;
        moved |= !near(x, y, startX, startY);
        return moved;
    }

    public long pressedAtMs() { return pressedAt; }
    public boolean held(long nowMs) { return pressed && nowMs - pressedAt > TAP_MS; }
    public int windowX() { return x - localX; }
    public int windowY() { return y - localY; }

    public Release onRelease(int screenX, int screenY, int size, long nowMs) {
        if (!pressed) return new Release(Kind.NONE, 0, 0, 0, 0);
        onDragMove(screenX, screenY);
        int originX = startX - localX, originY = startY - localY;
        Kind kind = Kind.DRAG_RELEASE;
        if (!moved && size == pressSize && nowMs >= pressedAt && !held(nowMs)) {
            boolean pair = hasLastTap && nowMs >= lastTapAt && nowMs - lastTapAt <= DOUBLE_MS
                    && near(x, y, lastTapX, lastTapY);
            kind = pair ? Kind.CLICK_DOUBLE_TAP : Kind.CLICK_TAP;
            hasLastTap = !pair;
            lastTapAt = nowMs;
            lastTapX = x;
            lastTapY = y;
        } else forgetTap();
        pressed = false;
        return new Release(kind, originX, originY, (x - (float) originX) / pressSize, (y - (float) originY) / pressSize);
    }

    public void forgetTap() { hasLastTap = false; }
    public void cancel() { pressed = false; forgetTap(); }
    private static boolean near(int x, int y, int otherX, int otherY) {
        return Math.abs((long) x - otherX) <= SLOP && Math.abs((long) y - otherY) <= SLOP;
    }
}
