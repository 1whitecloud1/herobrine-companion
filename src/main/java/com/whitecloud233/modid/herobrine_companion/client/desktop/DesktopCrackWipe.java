package com.whitecloud233.modid.herobrine_companion.client.desktop;

/** Recognizes a back-and-forth stroke at the impact point using physical cursor travel. */
public final class DesktopCrackWipe {
    public static final float CENTER_X = .375F, CENTER_Y = .38F;
    private boolean tracking, reversed;
    private int lastX, lastY;
    private double lastDx, lastDy, distance;

    public boolean advance(float life, boolean enabled, int x, int y, int left, int top, int size) {
        if (!enabled || life <= .08F || life >= .88F || size <= 0
                || Math.hypot((x - left) / (double) size - CENTER_X, (y - top) / (double) size - CENTER_Y) > .20) {
            tracking = false;
            return false;
        }
        if (!tracking) {
            tracking = true;
            distance = lastDx = lastDy = 0;
            reversed = false;
        } else {
            double dx = x - lastX, dy = y - lastY, length = Math.hypot(dx, dy);
            if (length > 0) {
                reversed |= dx * lastDx + dy * lastDy < -.25 * length * Math.hypot(lastDx, lastDy);
                distance += length;
                lastDx = dx;
                lastDy = dy;
            }
        }
        lastX = x;
        lastY = y;
        if (!reversed || distance < size * .45) return false;
        tracking = false;
        return true;
    }
}
