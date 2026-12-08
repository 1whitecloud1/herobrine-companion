package com.whitecloud233.modid.herobrine_companion.client.desktop;

/**
 * Coordinates the multi-stage Rift-Step teleport animation for long-distance and cross-display moves.
 */
final class DesktopRiftTeleport {
    static final double DEPART_END = 0.40;
    static final double TOTAL_DURATION = 1.00;

    private boolean active, evading;

    void evade(double now, DesktopRoaming.Destination target, double fromX, int direction) {
        start(now, target, fromX, direction);
        evading = true;
    }

    boolean evading() { return active && evading; }
    private double startTime;
    private boolean relocated;
    private float side = 1F;
    private DesktopRoaming.Destination target;

    private boolean closing;
    boolean closeSeam(double now) {
        if (!active || closing) return false;
        if (!relocated) { side = -side; relocated = true; target = null; }
        closing = true;
        startTime = Math.min(startTime, now - .84);
        return true;
    }

    void start(double now, DesktopRoaming.Destination target, double originFeetX, int fallbackDirection) {
        closing = evading = false;
        this.active = true;
        this.startTime = now;
        this.relocated = false;
        this.target = target;
        double dx = target.feetX() - originFeetX;
        if (Math.abs(dx) > 8) this.side = dx >= 0 ? 1F : -1F;
        else this.side = fallbackDirection >= 0 ? 1F : -1F;
    }

    void startArrival(double now, int fallbackDirection) {
        closing = evading = false;
        this.active = true;
        this.startTime = now - DEPART_END;
        this.relocated = true;
        this.target = null;
        this.side = fallbackDirection >= 0 ? 1F : -1F;
    }

    void cancel() {
        active = false;
        relocated = false;
        target = null;
    }

    boolean active() {
        return active;
    }

    boolean inArrivalPhase(double now) {
        return active && (now - startTime) >= DEPART_END;
    }

    boolean advanceCheckFinished(double now) {
        if (!active) return false;
        if (now - startTime >= TOTAL_DURATION) {
            cancel();
            return true;
        }
        return false;
    }

    boolean shouldRelocate(double now) {
        return active && !relocated && (now - startTime) >= DEPART_END;
    }

    DesktopRoaming.Destination consumeTarget() {
        relocated = true;
        DesktopRoaming.Destination next = target;
        target = null;
        return next;
    }

    void updateTarget(DesktopRoaming.Destination updated) {
        if (active && !relocated) this.target = updated;
    }

    DesktopRoaming.Destination pendingTarget() {
        return target;
    }

    float side() {
        return side;
    }

    float targetFacing(double now) {
        float t = (float) Math.max(0, now - startTime);
        if (t < DEPART_END) return side * 66F;
        float turnBack = smooth(t, 0.54F, 0.90F);
        return -side * 46F * (1F - turnBack);
    }

    boolean stepping(double now) {
        float t = (float) Math.max(0, now - startTime);
        return (t >= 0.06F && t <= 0.35F) || (t >= 0.52F && t <= 0.84F);
    }

    float walkPhase(double now) {
        double t = Math.max(0, now - startTime);
        return (float) ((t * 1.8) % 1.0);
    }

    DesktopVisualFx applyFx(DesktopVisualFx base, double now) {
        if (!active) return base;
        float t = (float) Math.max(0, now - startTime);
        if (t < 0.38F) {
            float open = smooth(t, 0.00F, 0.13F) * (1F - smooth(t, 0.31F, 0.40F));
            float clip = smooth(t, 0.09F, 0.35F);
            float eyeTrail = smooth(t, 0.13F, 0.22F) * (1F - smooth(t, 0.28F, 0.39F)) * 0.95F;
            float glitch = smooth(t, 0.22F, 0.31F) * (1F - smooth(t, 0.31F, 0.38F)) * 0.34F;
            return base.withRift(DesktopVisualFx.RIFT_DEPART, clip, open, side, 0F, glitch, eyeTrail, 0F);
        }
        if (t < DEPART_END) {
            return base.withRift(DesktopVisualFx.RIFT_GAP, 1F, 0F, side, 0F, 0.15F, 0.25F, 0F);
        }
        if (t < TOTAL_DURATION) {
            float open = smooth(t, 0.40F, 0.54F) * (1F - smooth(t, 0.80F, 1.00F));
            float clip = 1F - smooth(t, 0.52F, 0.82F);
            float shimmer = smooth(t, 0.46F, 0.60F) * (1F - smooth(t, 0.78F, 1.00F));
            float glitch = smooth(t, 0.54F, 0.62F) * (1F - smooth(t, 0.66F, 0.86F)) * 0.32F;
            float eyeTrail = smooth(t, 0.52F, 0.60F) * (1F - smooth(t, 0.68F, 0.82F)) * 0.60F;
            float flash = smooth(t, 0.54F, 0.59F) * (1F - smooth(t, 0.59F, 0.67F)) * -0.45F;
            return base.withRift(DesktopVisualFx.RIFT_ARRIVE, clip, open, -side, shimmer, glitch, eyeTrail, flash);
        }
        return base;
    }

    private static float smooth(float t, float a, float b) {
        if (b <= a) return t >= a ? 1F : 0F;
        float x = Math.max(0F, Math.min(1F, (t - a) / (b - a)));
        return x * x * (3F - 2F * x);
    }
}
