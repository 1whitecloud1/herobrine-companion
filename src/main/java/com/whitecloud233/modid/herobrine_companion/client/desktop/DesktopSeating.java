package com.whitecloud233.modid.herobrine_companion.client.desktop;

/** Keeps the hips on a window edge while the animation bends the legs below it. */
public final class DesktopSeating {
    private float amount;

    public boolean holdingPosition() { return amount > 0; }
    public float amount() { return amount; }

    public float advance(double deltaSeconds, boolean sitting, boolean supported, boolean interrupted) {
        if (!supported || interrupted) { reset(); return 0; }
        float step = (float) (Double.isFinite(deltaSeconds) ? Math.max(0, Math.min(.1, deltaSeconds)) / .45 : 0);
        amount = sitting ? Math.min(1, amount + step) : Math.max(0, amount - step);
        return smooth(amount);
    }

    public void reset() { amount = 0; }

    public static int windowOffset(int size, float blend) {
        // Twelve model pixels from soles to hips, at the registered renderer's 0.9375 scale.
        return Math.round(size * .28125F * blend);
    }

    private static float smooth(float t) { return t * t * (3 - 2 * t); }
}
