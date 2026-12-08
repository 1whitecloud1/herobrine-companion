package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionState;

import java.util.List;
import java.util.random.RandomGenerator;

/** Owns window-relative encounters; DesktopMotion remains the sole writer of the avatar position. */
final class DesktopWindowTraversal {
    record Frame(double feetX, double feetY, DesktopActionState action, DesktopScene.Platform landing, boolean lostSupport) { }
    private final RandomGenerator random;
    private DesktopAction action = DesktopAction.NONE;
    private DesktopScene cachedScene;
    private int cachedSize;
    private List<DesktopWindowEdges.Edge> edges = List.of();
    private DesktopWindowEdges.Edge edge;
    private DesktopScene.Platform source, target;
    private double fraction, sourceFraction, targetFraction;
    private double fromX, fromY, started, nextChoice;
    private double nextRecovery;
    private double catchAt = Double.POSITIVE_INFINITY;

    DesktopWindowTraversal(RandomGenerator random) { this.random = random; }
    boolean active() { return action != DesktopAction.NONE; }
    DesktopScene.WindowId anchor() {
        if (action.peekSide() != 0) return edge.window();
        if (action == DesktopAction.WINDOW_CLIMB) return target.window();
        return action == DesktopAction.LOOK_DOWN ? source.window() : null;
    }

    boolean choose(DesktopScene scene, List<DesktopScene.Platform> platforms, DesktopScene.Platform surface,
                   double x, double y, int direction, int size, double clock) {
        if (active() || clock < nextChoice) return false;
        if (surface != null) {
            double boundary = direction < 0 ? surface.left() : surface.right();
            if (Math.abs(x - boundary) > size * .32) return false;
            DesktopScene.Platform below = null;
            double best = Double.POSITIVE_INFINITY, landingX = 0;
            for (var candidate : platforms) {
                double drop = candidate.top() - y;
                if (candidate.window().equals(surface.window()) || drop < size * .12 || drop > size * 2) continue;
                double px = Math.max(candidate.left() + size * DesktopMotion.FOOT_HALF_WIDTH,
                        Math.min(candidate.right() - size * DesktopMotion.FOOT_HALF_WIDTH, x + direction * size * .65));
                double score = Math.hypot(px - x, drop);
                if (candidate.supports(px, size * DesktopMotion.FOOT_HALF_WIDTH) && Math.abs(px - x) <= size * 1.6 && score < best) {
                    below = candidate;
                    best = score;
                    landingX = px;
                }
            }
            if (below != null && random.nextDouble() < .75) {
                source = surface;
                target = below;
                sourceFraction = platformFraction(surface, x);
                targetFraction = platformFraction(below, landingX);
                begin(DesktopAction.LOOK_DOWN, x, y, clock);
                return true;
            }
        }
        DesktopWindowEdges.Edge nearest = null;
        double best = size * 1.1, grip = 0;
        for (var candidate : edges(scene, size)) {
            if (surface != null && (!candidate.window().equals(surface.window()) || candidate.side() != direction)) continue;
            double py = Math.max(candidate.top() + size * .28, Math.min(candidate.bottom() - size * .55, y - size * .59));
            double score = Math.hypot(candidate.x() + candidate.side() * size * .06 - x, py + size * .59 - y);
            if (candidate.supports(py, size) && score < best) { nearest = candidate; best = score; grip = py; }
        }
        if (nearest == null) return false;
        nextChoice = clock + 8 + random.nextDouble() * 8;
        if (random.nextDouble() >= .45) return false;
        edge = nearest;
        fraction = edge.fraction(grip);
        begin(edge.side() < 0 ? DesktopAction.WINDOW_PEEK_LEFT : DesktopAction.WINDOW_PEEK_RIGHT, x, y, clock);
        return true;
    }

    boolean recoverOcclusion(DesktopScene scene, List<DesktopScene.Platform> platforms, DesktopScene.WindowId previous,
                             double x, double y, int seatedOffset, int size, double clock) {
        if (clock < nextRecovery) return false;
        var recovery = new DesktopOcclusionRecovery(scene, previous, x, y, size);
        if (!recovery.covered()) return false;
        var climb = recovery.climb(platforms);
        if (climb != null) {
            target = climb.platform();
            targetFraction = platformFraction(target, climb.feetX());
            begin(DesktopAction.WINDOW_CLIMB, x, y + seatedOffset, clock);
        } else {
            var grip = recovery.grip(edges(scene, size));
            if (grip == null) return false;
            edge = grip.edge();
            fraction = edge.fraction(grip.gripY());
            begin(edge.side() < 0 ? DesktopAction.WINDOW_PEEK_LEFT : DesktopAction.WINDOW_PEEK_RIGHT, x, y + seatedOffset, clock);
        }
        nextRecovery = clock + 4;
        return true;
    }

    void supportLost(double clock) {
        cancel();
        catchAt = random.nextDouble() < .85 ? clock + .20 + random.nextDouble() * .10 : Double.POSITIVE_INFINITY;
    }

    Frame advance(DesktopScene scene, List<DesktopScene.Platform> platforms, double x, double y, int size, double clock) {
        if (!active() && clock >= catchAt) {
            catchAt = Double.POSITIVE_INFINITY;
            begin(DesktopAction.VOID_CATCH, x, y, clock);
        }
        if (!active()) return null;
        double seconds = Math.max(0, clock - started);
        if (action.peekSide() != 0) {
            DesktopWindowEdges.Edge current = null;
            for (var candidate : edges(scene, size)) if (candidate.window().equals(edge.window()) && candidate.side() == edge.side()
                    && candidate.supports(candidate.grip(fraction), size)) { current = candidate; break; }
            if (current == null) return lost(x, y);
            edge = current;
            double t = smooth(Math.min(1, seconds / .55));
            x = fromX + (edge.x() + edge.side() * size * .06 - fromX) * t;
            y = fromY + (edge.grip(fraction) + size * .59 - fromY) * t;
        } else if (action == DesktopAction.WINDOW_CLIMB) {
            target = follow(platforms, target, targetFraction, size);
            if (target == null) return lost(x, y);
            double p = Math.min(1, seconds / action.duration());
            double t = smooth(Math.max(0, (p - .25) / .75));
            double tx = platformX(target, targetFraction);
            x = fromX + (tx - fromX) * t;
            y = fromY + (target.top() - fromY) * t - size * .12 * Math.sin(Math.PI * t);
            if (p >= 1) {
                var landed = target;
                cancel();
                return new Frame(tx, landed.top(), DesktopActionState.NONE, landed, false);
            }
        } else if (action == DesktopAction.LOOK_DOWN || action == DesktopAction.WINDOW_JUMP) {
            target = follow(platforms, target, targetFraction, size);
            if (target == null) return lost(x, y);
            if (action == DesktopAction.LOOK_DOWN) {
                source = follow(platforms, source, sourceFraction, size);
                if (source == null) return lost(x, y);
                x = platformX(source, sourceFraction);
                y = source.top();
                if (seconds >= action.duration()) {
                    begin(DesktopAction.WINDOW_JUMP, x, y, clock);
                    seconds = 0;
                }
            }
            if (action == DesktopAction.WINDOW_JUMP) {
                double t = Math.min(1, seconds / action.duration());
                double tx = platformX(target, targetFraction), ty = target.top();
                x = fromX + (tx - fromX) * t;
                y = fromY + (ty - fromY) * t - Math.max(size * .38, Math.abs(ty - fromY) * .5) * Math.sin(t * Math.PI);
                if (t >= 1) {
                    var landed = target;
                    cancel();
                    return new Frame(tx, ty, DesktopActionState.NONE, landed, false);
                }
            }
        } else if (action == DesktopAction.VOID_CATCH) {
            x = fromX;
            y = fromY;
        }
        if (seconds >= action.duration()) {
            cancel();
            return new Frame(x, y, DesktopActionState.NONE, null, false);
        }
        return new Frame(x, y, new DesktopActionState(action, (float) (seconds / action.duration())), null, false);
    }

    void cancel() {
        action = DesktopAction.NONE;
        source = target = null;
        edge = null;
        catchAt = Double.POSITIVE_INFINITY;
    }

    private Frame lost(double x, double y) {
        cancel();
        return new Frame(x, y, DesktopActionState.NONE, null, true);
    }
    private void begin(DesktopAction next, double x, double y, double clock) {
        action = next;
        fromX = x;
        fromY = y;
        started = clock;
        nextChoice = Math.max(nextChoice, clock + next.duration() + 6);
    }
    private List<DesktopWindowEdges.Edge> edges(DesktopScene scene, int size) {
        if (scene != cachedScene || size != cachedSize) {
            cachedScene = scene;
            cachedSize = size;
            edges = DesktopWindowEdges.visible(scene, size);
        }
        return edges;
    }
    private static DesktopScene.Platform follow(List<DesktopScene.Platform> platforms, DesktopScene.Platform previous, double fraction, int size) {
        for (var candidate : platforms) if (candidate.window().equals(previous.window())
                && candidate.supports(platformX(candidate, fraction), size * DesktopMotion.FOOT_HALF_WIDTH)) return candidate;
        return null;
    }
    private static double platformX(DesktopScene.Platform platform, double fraction) {
        return platform.frameLeft() + fraction * ((double) platform.frameRight() - platform.frameLeft());
    }
    private static double platformFraction(DesktopScene.Platform platform, double x) {
        return (x - platform.frameLeft()) / ((double) platform.frameRight() - platform.frameLeft());
    }
    private static double smooth(double t) { return t * t * (3 - 2 * t); }
}
