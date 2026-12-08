package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

final class DesktopSeatedAnimation {
    private DesktopSeatedAnimation() { }

    static void apply(float amount, double time, boolean gesturing, float[] pose) {
        if (amount <= 0) return;
        float swing = (float) Math.sin(time * 2.4);
        blend(pose, 18, -90, amount);
        blend(pose, 21, -90, amount);
        blend(pose, 24, 88 + 9 * swing, amount);
        blend(pose, 27, 88 - 9 * swing, amount);
        // A seated upper-body gesture must not lift the hips off their support.
        blend(pose, DesktopAnimationSampler.OFFSET_Y, 0, amount);
        if (!gesturing) {
            blend(pose, 3, -4, amount);
            blend(pose, 6, 14, amount);
            blend(pose, 9, 14, amount);
            blend(pose, 12, -16, amount);
            blend(pose, 15, -16, amount);
        }
    }

    private static void blend(float[] pose, int channel, float value, float amount) {
        pose[channel] += (value - pose[channel]) * amount;
    }
}
