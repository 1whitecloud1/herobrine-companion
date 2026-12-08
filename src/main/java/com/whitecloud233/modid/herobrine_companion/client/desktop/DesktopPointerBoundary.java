package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;

import java.util.random.RandomGenerator;

/** Recognizes repeated fast face crossings and a quiet hand hover from pointer geometry alone. */
public final class DesktopPointerBoundary {
    private final RandomGenerator random;
    private boolean sampled, hovering;
    private double clock, nextReaction, burst, travel, hoverSeconds;
    private double fastX, fastY;
    private int previousX, previousY, previousAvatarX, previousAvatarY, hoverX, hoverY, reversals;

    public DesktopPointerBoundary(RandomGenerator random) { this.random = random; }

    public DesktopAction advance(double delta, int trust, boolean enabled, boolean quietPose,
                                 int cursorX, int cursorY, int avatarX, int avatarY, int size) {
        double dt = Double.isFinite(delta) ? Math.max(0, Math.min(.1, delta)) : 0;
        clock += dt;
        if (!enabled || size < 1 || dt == 0) { reset(); return DesktopAction.NONE; }
        if (!sampled) {
            sample(cursorX, cursorY, avatarX, avatarY);
            return DesktopAction.NONE;
        }
        double dx = (double) cursorX - previousX, dy = (double) cursorY - previousY;
        double movement = Math.hypot(dx, dy);
        boolean avatarStill = Math.hypot((double) avatarX - previousAvatarX, (double) avatarY - previousAvatarY) <= Math.max(2, size * .008);
        sample(cursorX, cursorY, avatarX, avatarY);
        double px = (cursorX - (double) avatarX) / size, py = (cursorY - (double) avatarY) / size;
        if (clock < nextReaction) { clearGesture(); return DesktopAction.NONE; }
        if (trust < 100) {
            hovering = false;
            hoverSeconds = 0;
            burst -= dt;
            if (burst <= 0) { travel = 0; reversals = 0; fastX = fastY = 0; }
            boolean face = px >= .25 && px <= .75 && py >= .06 && py <= .38;
            if (!face || !avatarStill || movement < size * 1.25 * dt || movement > size * 1.5) return DesktopAction.NONE;
            if (fastX * dx + fastY * dy < -.25 * Math.hypot(fastX, fastY) * movement) reversals++;
            fastX = dx;
            fastY = dy;
            travel += movement;
            burst = .65;
            if (reversals < 3 || travel < size * .75) return DesktopAction.NONE;
            nextReaction = clock + 8 + random.nextDouble() * 6;
            clearGesture();
            return px >= .5 ? DesktopAction.DODGE_LEFT : DesktopAction.DODGE_RIGHT;
        }
        burst = travel = 0;
        reversals = 0;
        boolean hand = py >= .38 && py <= .64 && ((px >= .22 && px <= .41) || (px >= .59 && px <= .78));
        if (!hand || !avatarStill || !quietPose) { hovering = false; hoverSeconds = 0; return DesktopAction.NONE; }
        if (!hovering || Math.hypot((double) cursorX - hoverX, (double) cursorY - hoverY) > Math.max(3, size * .015)) {
            hovering = true;
            hoverX = cursorX;
            hoverY = cursorY;
            hoverSeconds = 0;
        } else hoverSeconds += dt;
        if (hoverSeconds + 1e-9 < 2) return DesktopAction.NONE;
        nextReaction = clock + 12 + random.nextDouble() * 10;
        clearGesture();
        return random.nextDouble() < .7 ? DesktopAction.FINGERTIP_MOTE : DesktopAction.NONE;
    }

    private void sample(int x, int y, int avatarX, int avatarY) {
        sampled = true;
        previousX = x;
        previousY = y;
        previousAvatarX = avatarX;
        previousAvatarY = avatarY;
    }
    private void reset() { sampled = false; clearGesture(); }
    private void clearGesture() {
        hovering = false;
        burst = travel = hoverSeconds = fastX = fastY = 0;
        reversals = 0;
    }
}
