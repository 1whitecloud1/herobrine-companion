package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.*;

import java.util.Arrays;

public final class DesktopAnimationChecks {
    private static int checks;

    public static void main(String[] args) {
        channels();
        priorities();
        System.out.println("DesktopAnimationChecks: " + checks + " checks passed");
    }

    private static void channels() {
        DesktopAnimationSampler sampler = new DesktopAnimationSampler();
        float[] base = new float[DesktopAnimationSampler.CHANNELS];
        float[] sampled = new float[DesktopAnimationSampler.CHANNELS];
        DesktopPose pose = new DesktopPose(4, .2F, false, 0, 10, 10, false).floating(true);
        sampler.sample(pose, base);
        for (DesktopAction action : DesktopAction.ANIMATED) {
            sampler.sample(pose.action(new DesktopActionState(action, 0)), sampled);
            check(Arrays.equals(base, sampled), action + " blends in from the baseline");
            sampler.sample(pose.action(new DesktopActionState(action, 1)), sampled);
            check(Arrays.equals(base, sampled), action + " returns to the baseline");
            float[] previous = null;
            float largestDifference = 0;
            for (int frame = 0; frame <= 300; frame++) {
                sampler.sample(pose.action(new DesktopActionState(action, frame / 300F)), sampled);
                for (float value : sampled) require(Float.isFinite(value) && Math.abs(value) <= 180, "Invalid animation channel: " + action);
                if (previous != null) for (int i = 0; i < 30; i++) largestDifference = Math.max(largestDifference, Math.abs(sampled[i] - previous[i]));
                previous = sampled.clone();
            }
            check(largestDifference < 15, action + " interpolates smoothly throughout its timeline");
            sampler.sample(pose.action(new DesktopActionState(action, .4F)), sampled);
            check(!Arrays.equals(base, sampled), action + " has a visible authored pose");
        }
        check(new DesktopActionState(DesktopAction.WAVE, Float.NaN).progress() == 0, "Non-finite progress is sanitized");
        check(new DesktopActionState(null, 1).equals(new DesktopActionState(DesktopAction.NONE, 1)), "Null action resolves to none");
        sampler.sample(pose, sampled);
        sampled[0] = 999;
        sampler.sample(pose, sampled);
        check(Arrays.equals(base, sampled), "Reusable channel buffers never retain a previous animation");
    }

    private static void priorities() {
        DesktopAnimationSampler sampler = new DesktopAnimationSampler();
        float[] baseline = new float[DesktopAnimationSampler.CHANNELS];
        float[] override = new float[DesktopAnimationSampler.CHANNELS];
        DesktopActionState gesture = new DesktopActionState(DesktopAction.STRETCH, .5F);
        DesktopPose crossing = DesktopPose.IDLE.crossing(new DesktopCrossing(.7F, false));
        sampler.sample(crossing, baseline);
        sampler.sample(crossing.action(gesture), override);
        check(Arrays.equals(baseline, override), "Boundary crossing overrides desktop gestures");
        DesktopPose dragged = new DesktopPose(1, 0, false, 0, 0, 0, true);
        sampler.sample(dragged, baseline);
        sampler.sample(dragged.action(gesture), override);
        check(Arrays.equals(baseline, override), "Dragging overrides desktop gestures");
        sampler.sample(DesktopPose.IDLE.eating(true), baseline);
        sampler.sample(DesktopPose.IDLE.eating(true).action(gesture), override);
        check(Arrays.equals(baseline, override), "Eating overrides desktop gestures");
        DesktopPose pose = DesktopPose.IDLE.floating(true).action(gesture);
        check(pose.eating(false).floating() && pose.floating(false).action().equals(gesture), "Pose copies preserve independent state");
        check(!pose.crossing(new DesktopCrossing(.5F, false)).action().active(), "Crossing starts without a stale action");
    }

    private static void check(boolean value, String message) { require(value, message); checks++; }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
