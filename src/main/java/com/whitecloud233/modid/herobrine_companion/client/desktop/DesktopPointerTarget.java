package com.whitecloud233.modid.herobrine_companion.client.desktop;

/** Pointer position in avatar-canvas coordinates, safe to carry to the render thread. */
public record DesktopPointerTarget(float x, float y, int handSide) {
    public static final DesktopPointerTarget DEFAULT = new DesktopPointerTarget(.68F, .48F);
    public DesktopPointerTarget {
        x = bounded(x, .68F);
        y = bounded(y, .48F);
        handSide = handSide < 0 ? -1 : 1;
    }
    public DesktopPointerTarget(float x, float y) { this(x, y, x < .5F ? -1 : 1); }
    private static float bounded(float value, float fallback) {
        return Float.isFinite(value) ? Math.max(.06F, Math.min(.94F, value)) : fallback;
    }
}
