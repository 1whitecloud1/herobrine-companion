package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import java.util.random.RandomGenerator;

/** Emits at most five cancellable physical-pixel steps on the pointer's original display. */
public final class DesktopCursorNudge {
    public record Position(int x, int y) { }
    public record Update(boolean announce, boolean cancelled, Position nextCursorPos, boolean last) { }
    private static final Update NONE = new Update(false, false, null, false);
    private static final Update ANNOUNCE = new Update(true, false, null, false);
    private static final Update CANCEL = new Update(false, true, null, false);
    private final RandomGenerator random;
    private Position anchor, expected, target;
    private DesktopMotion.Area originalArea;
    private double dwell, elapsed, cooldown;
    private int steps;

    public DesktopCursorNudge(RandomGenerator random) { this.random = random; }

    public Update advance(double dt, boolean enabled, boolean interactive, DesktopScene.Occupancy occupancy,
                          boolean busy, boolean buttonsDown, DesktopAction action, int x, int y,
                          int left, int top, int size, DesktopMotion.Area work) {
        boolean ongoing = target != null;
        boolean uninterrupted = Double.isFinite(dt) && dt >= 0 && dt <= .25;
        if (uninterrupted) cooldown = Math.max(0, cooldown - dt);
        if (!uninterrupted || !enabled || !interactive || busy || buttonsDown || work == null
                || occupancy == DesktopScene.Occupancy.FULLSCREEN || occupancy == DesktopScene.Occupancy.MAXIMIZED
                || (ongoing ? action != DesktopAction.CURSOR_NUDGE : action != DesktopAction.NONE)
                || (!ongoing && cooldown > 0)) return cancel();

        boolean face = x >= left + size * .30 && x <= left + size * .70
                && y >= top + size * .08 && y <= top + size * .35;
        if (ongoing) {
            if (!work.equals(originalArea) || !matchesExpected(x, y) || (steps == 0 && !face)) return cancel();
            elapsed += dt;
            if (elapsed < .45 + steps * .04) return NONE;
            double t = ++steps / 5.0;
            double blend = t * t * (3 - 2 * t);
            var point = new Position(anchor.x + (int) Math.round((target.x - anchor.x) * blend),
                    anchor.y + (int) Math.round((target.y - anchor.y) * blend));
            return new Update(false, false, point, steps == 5);
        }
        if (!face) return cancel();
        if (anchor == null || Math.hypot(x - anchor.x, y - anchor.y) > Math.max(4, size * .015)) {
            anchor = new Position(x, y);
            dwell = 0;
            return NONE;
        }
        dwell += dt;
        if (dwell < 2.5) return NONE;
        // Every intermediate point must already fit inside the same inset work rectangle.
        int minX = work.left() + 16, maxX = work.right() - 16;
        int minY = work.top() + 16, maxY = work.bottom() - 16;
        if (x < minX || x > maxX || y < minY || y > maxY) return cancel();
        int tx = maxX - x >= x - minX ? Math.min(maxX, x + 68) : Math.max(minX, x - 68);
        if (Math.abs(tx - x) < 55) return cancel();
        target = new Position(tx, Math.max(minY, Math.min(maxY, y + random.nextInt(-8, 9))));
        expected = anchor = new Position(x, y);
        originalArea = work;
        cooldown = 45;
        return ANNOUNCE;
    }

    public boolean matchesExpected(int x, int y) {
        return expected != null && Math.hypot(x - expected.x, y - expected.y) <= 10;
    }

    /** Called only after the native move succeeds. */
    public void moved(Update update) {
        expected = update.nextCursorPos();
        if (update.last()) {
            cooldown = 45;
            cancel();
        }
    }

    public Update cancel() {
        boolean ongoing = target != null;
        anchor = expected = target = null;
        originalArea = null;
        steps = 0;
        elapsed = dwell = 0;
        return ongoing ? CANCEL : NONE;
    }
}
