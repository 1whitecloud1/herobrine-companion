package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;

import java.util.Arrays;

public final class DesktopAnimationSampler {
    public static final int CHANNELS = 34;
    public static final int OFFSET_X = 30, OFFSET_Y = 31, OFFSET_Z = 32, LOOK_WEIGHT = 33;
    private final float[] gesture = new float[CHANNELS];

    public void sample(DesktopPose pose, float[] output) {
        if (output.length != CHANNELS) throw new IllegalArgumentException("Invalid desktop pose buffer");
        Arrays.fill(output, 0);
        output[LOOK_WEIGHT] = 1;
        double time = Double.isFinite(pose.seconds()) ? pose.seconds() : 0;
        idle(time, output);
        if (pose.walking()) walk(pose.walkPhase(), output);
        else if (pose.floating()) {
            output[OFFSET_Y] = .22F * sin(time * 1.6);
            output[12] = -10 + 2 * sin(time);
            output[15] = -10 - 2 * sin(time);
        }
        if (pose.crossing() != null) {
            pose.crossing().apply(output);
            return;
        }
        if (pose.dragging()) {
            Arrays.fill(output, 0);
            output[0] = 12;
            output[8] = 145 + 5 * sin(time * 5);
            output[11] = -145 + 5 * sin(time * 5);
            output[12] = -20;
            output[15] = -20;
            output[18] = 8 * sin(time * 4);
            output[21] = -output[18];
            output[24] = 14 + 8 * sin(time * 4);
            output[27] = 14 - 8 * sin(time * 4);
            output[5] = 3 * sin(time * 4);
            if (pose.action().action() == DesktopAction.DRAG_WRIGGLE) {
                float kick = pose.action().weight() * sin(pose.action().seconds() * 26);
                output[5] += 7 * kick;
                output[24] += 18 * kick;
                output[27] -= 18 * kick;
            }
            output[LOOK_WEIGHT] = .3F;
            return;
        }
        if (pose.eating()) {
            output[6] = -52;
            output[12] = -65 + 7 * sin(time * 8);
            output[0] = 7;
            return;
        }
        DesktopActionState state = pose.action();
        float weight = state.weight();
        if (weight > 0) {
            Arrays.fill(gesture, 0);
            if (!DesktopSpaceAnimations.sample(pose, gesture)) DesktopGestureAnimations.sample(state, gesture);
            for (int i = 0; i < CHANNELS; i++) output[i] += (gesture[i] - output[i]) * weight;
        }
        DesktopSeatedAnimation.apply(pose.sitting(), time, state.active(), output);
        if (state.action() == DesktopAction.FOOT_TUCK && pose.sitting() > 0) {
            int knee = pose.pointer().handSide() < 0 ? 24 : 27;
            output[knee] += (125 - output[knee]) * weight * pose.sitting();
        }
    }

    private static void idle(double time, float[] pose) {
        pose[0] = 1.2F * sin(time * .7);
        pose[1] = 2.2F * sin(time * .43);
        pose[5] = .7F * sin(time * .9);
        pose[6] = 1.5F * sin(time * .9);
        pose[9] = -pose[6];
        pose[8] = 2;
        pose[11] = -2;
        pose[12] = -4;
        pose[15] = -5;
    }

    private static void walk(float phase, float[] pose) {
        double cycle = (Float.isFinite(phase) ? phase : 0) * Math.PI * 2;
        float stride = sin(cycle);
        pose[6] = -24 * stride;
        pose[9] = 24 * stride;
        pose[12] = -10 - 10 * Math.max(0, stride);
        pose[15] = -10 - 10 * Math.max(0, -stride);
        pose[18] = 23 * stride;
        pose[21] = -23 * stride;
        pose[24] = 28 * Math.max(0, -sin(cycle - .45));
        pose[27] = 28 * Math.max(0, sin(cycle - .45));
        pose[4] = 3 * stride;
        pose[5] = 1.4F * stride;
    }

    private static float sin(double value) { return (float) Math.sin(value); }
}
