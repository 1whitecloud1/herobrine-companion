package com.whitecloud233.modid.herobrine_companion.client.desktop;

public record DesktopCrossing(float progress, boolean returning, DesktopCrossingEdge edge) {
    public DesktopCrossing(float progress, boolean returning) {
        this(progress, returning, DesktopCrossingEdge.RIGHT);
    }

    public DesktopCrossing {
        progress = Math.max(0, Math.min(1, progress));
        edge = edge == null ? DesktopCrossingEdge.RIGHT : edge;
    }

    public float phase() { return returning ? 1 - progress : progress; }

    public float facing() {
        return switch (edge) {
            case RIGHT -> returning ? -65F : 65F;
            case LEFT -> returning ? 65F : -65F;
            case TOP, BOTTOM -> returning ? -18F : 18F;
        };
    }

    public void apply(float[] pose) {
        float phase = phase();
        if (phase < .45F) return;
        float settle = 1 - smooth((phase - .84F) / .16F);
        float lean = smooth((phase - .45F) / .2F) * settle;
        float lift = smooth((phase - .62F) / .22F) * settle;
        pose[3] = -14 * lean;
        pose[6] = -75 * lean;
        pose[9] = -50 * lean;
        pose[12] = -55 * lean;
        pose[15] = -25 * lean;
        pose[18] = -65 * lift;
        pose[24] = 70 * lift;
        pose[21] = -25 * lift;
        pose[27] = 45 * lift;
        pose[0] = 12 * lean;
    }

    public float screenFraction() { return .38F + .66F * smooth(progress); }
    public float rise() { return smooth((phase() - .5F) / .4F) * .22F; }
    public static float smooth(float value) { float t = Math.max(0, Math.min(1, value)); return t * t * (3 - 2 * t); }
}
