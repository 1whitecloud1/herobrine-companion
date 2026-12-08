package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopWindowMask;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

public final class DesktopSpatialChecks {
    private static final DesktopMotion.Area DISPLAY = new DesktopMotion.Area(-800, -200, 1600, 1200);
    private static final DesktopScene.WindowId A = new DesktopScene.WindowId(100, 1), B = new DesktopScene.WindowId(200, 2);
    private static int checks;

    public static void main(String[] args) {
        exposedBorders();
        peekAttachment();
        crossWindowLanding();
        autonomousEncounters();
        missingSupport();
        occlusionRecovery();
        pointerBoundaries();
        quietHandHover();
        dodgeMotion();
        poseAndMask();
        System.out.println("DesktopSpatialChecks: " + checks + " checks passed");
    }

    private static void exposedBorders() {
        var host = new DesktopScene.Window(A, -400, 100, 600, 1000, true);
        var cover = new DesktopScene.Window(B, 550, 300, 900, 600, false);
        var edges = DesktopWindowEdges.visible(scene(cover, host), 200);
        var left = edges.stream().filter(edge -> edge.side() < 0).toList();
        var right = edges.stream().filter(edge -> edge.side() > 0).toList();
        check(left.size() == 1 && left.get(0).top() == 100 && left.get(0).bottom() == 1000,
                "Negative-coordinate left border remains exposed");
        check(right.size() == 2 && right.get(0).bottom() == 300 && right.get(1).top() == 600,
                "A higher non-standable window splits only the covered side");
        var full = new DesktopScene.Window(B, -700, 0, 1100, 1100, false);
        check(DesktopWindowEdges.visible(scene(full, host), 200).isEmpty(), "Covered borders cannot be gripped");
        var maximized = new DesktopScene.Window(A, -800, -200, 1600, 1200, true);
        check(DesktopWindowEdges.visible(scene(maximized), 200).isEmpty(), "A peek needs visible space outside the monitor border");
        var tiny = new DesktopScene.Window(A, 100, 100, 600, 200, true);
        check(DesktopWindowEdges.visible(scene(tiny), 200).isEmpty(), "A short window cannot hold the hanging pose");
        var gapScene = new DesktopScene(List.of(new DesktopScene.Window(A, -20, 100, 500, 900, true)),
                List.of(new DesktopMotion.Area(-800, -200, -100, 1000), new DesktopMotion.Area(100, 0, 1600, 1200)));
        check(DesktopWindowEdges.visible(gapScene, 200).stream().noneMatch(edge -> edge.side() < 0),
                "Monitor gaps are not treated as visible desktop space");
    }

    private static void peekAttachment() {
        for (int side : new int[]{-1, 1}) {
            var host = new DesktopScene.Window(A, 200, 300, 900, 1000, true);
            DesktopScene initial = scene(host);
            var platforms = DesktopPlatforms.visible(initial, 40);
            DesktopWindowTraversal traversal = new DesktopWindowTraversal(always());
            double x = side < 0 ? 230 : 870;
            check(traversal.choose(initial, platforms, platforms.get(0), x, 300, side, 200, 0), "Approaching either vertical border can start a peek");
            var first = traversal.advance(initial, platforms, x, 300, 200, 1);
            check(first.action().action().peekSide() == side && traversal.anchor().equals(A), "Peeking retains the exact window identity and side");
            var moved = scene(new DesktopScene.Window(A, 300, 350, 1000, 1050, true));
            var following = traversal.advance(moved, DesktopPlatforms.visible(moved, 40), first.feetX(), first.feetY(), 200, 1.1);
            check(close(following.feetX() - first.feetX(), 100) && close(following.feetY() - first.feetY(), 50),
                    "A hanging companion follows the dragged window on both axes");
            var resized = scene(new DesktopScene.Window(A, 300, 350, 1200, 1150, true));
            var scaled = traversal.advance(resized, DesktopPlatforms.visible(resized, 40), following.feetX(), following.feetY(), 200, 1.2);
            double fraction = (first.feetY() - 118 - host.top()) / (host.bottom() - (double) host.top());
            check(close(scaled.feetY(), 350 + fraction * 800 + 118), "Resizing preserves the relative hand position");
            var reused = scene(new DesktopScene.Window(new DesktopScene.WindowId(100, 99), 300, 350, 1200, 1150, true));
            var lost = traversal.advance(reused, DesktopPlatforms.visible(reused, 40), scaled.feetX(), scaled.feetY(), 200, 1.3);
            check(lost.lostSupport() && traversal.anchor() == null, "A reused handle cannot inherit a grip from another process");
        }
    }

    private static void crossWindowLanding() {
        var top = new DesktopScene.Window(A, 400, 400, 900, 950, true);
        var lower = new DesktopScene.Window(B, 50, 650, 350, 1100, true);
        var desktop = scene(top, lower);
        DesktopMotion motion = new DesktopMotion(DISPLAY, 200, always());
        motion.setScene(desktop);
        check(motion.standNear(430, 400), "Jump starts from the exposed source edge");
        DesktopActionDirector director = new DesktopActionDirector(always());
        boolean looked = false, jumped = false, landed = false;
        for (int tick = 0; tick < 120; tick++) {
            var movement = motion.advance(.05, !director.holdingPosition(), false, false, 0, 0);
            var pose = director.advance(.05, movement, context(motion));
            looked |= pose.action().action() == DesktopAction.LOOK_DOWN;
            jumped |= pose.action().action() == DesktopAction.WINDOW_JUMP;
            if (jumped && pose.action().action() == DesktopAction.LAND && B.equals(motion.supportingWindow())) { landed = true; break; }
        }
        check(looked && jumped && landed, "Autonomous traversal observes below, jumps, and triggers LAND on the second window");
        check(close(motion.feetY(), 650), "Jump landing aligns feet to the destination top");
        double x = motion.feetX();
        var moved = scene(top, new DesktopScene.Window(B, 100, 700, 400, 1150, true));
        motion.setScene(moved);
        motion.advance(.05, false, false, true, 0, 0);
        check(close(motion.feetX(), x + 50) && close(motion.feetY(), 700), "The landed attachment follows subsequent target movement");

        var platforms = DesktopPlatforms.visible(desktop, 40);
        DesktopWindowTraversal interrupted = new DesktopWindowTraversal(always());
        check(interrupted.choose(desktop, platforms, platforms.get(0), 430, 400, -1, 200, 0), "Second jump fixture starts");
        interrupted.advance(desktop, platforms, 430, 400, 200, .8);
        var hidden = scene(top);
        var lost = interrupted.advance(hidden, DesktopPlatforms.visible(hidden, 40), 430, 400, 200, 1);
        check(lost.lostSupport() && !interrupted.active(), "A disappearing destination cancels the jump instead of landing on stale geometry");
    }

    private static void occlusionRecovery() {
        var host = new DesktopScene.Window(A, 200, 450, 950, 1000, true);
        var cover = new DesktopScene.Window(B, 300, 370, 900, 900, true);
        for (int scenario = 0; scenario < 4; scenario++) {
            var motion = new DesktopMotion(DISPLAY, 200, always());
            motion.setScene(scene(host));
            motion.standNear(500, 450);
            var tall = new DesktopScene.Window(B, 460, 100, 1000, 900, true);
            motion.setScene(scene(scenario == 3 ? tall : cover, host));
            var start = motion.advance(.05, false, false, false, 0, 0, 56);
            check(close(motion.feetY(), 506), "Leaving a seat preserves the visible origin");
            if (scenario == 3) {
                check(start.action().action() == DesktopAction.WINDOW_PEEK_LEFT && B.equals(motion.supportingWindow()),
                        "A tall cover offers a side grip");
                continue;
            }
            check(start.action().action() == DesktopAction.WINDOW_CLIMB, "A reachable cover starts a climb");
            var moved = new DesktopScene.Window(B, 360, 330, 1260, 960, true);
            var blocker = new DesktopScene.Window(new DesktopScene.WindowId(300, 3), 200, 260, 1500, 900, false);
            motion.setScene(scenario == 0 ? scene(moved, host) : scenario == 1 ? scene(host) : scene(blocker, moved, host));
            boolean caught = false;
            for (int i = 0; i < 35; i++) caught |= motion.advance(.05, false, false, false, 0, 0)
                    .action().action() == DesktopAction.VOID_CATCH;
            if (scenario == 0) check(!caught && motion.standingOnWindow() && B.equals(motion.supportingWindow())
                    && close(motion.feetX(), 660) && close(motion.feetY(), 330), "Climb follows a moved and resized landing");
            else check(caught && !motion.standingOnWindow(), "Closing or covering the target interrupts a climb");
        }
    }

    private static void missingSupport() {
        var host = new DesktopScene.Window(A, 200, 400, 900, 1000, true);
        for (boolean covered : new boolean[]{false, true}) {
            DesktopMotion motion = new DesktopMotion(DISPLAY, 200, always());
            motion.setScene(scene(host));
            motion.standNear(500, 400);
            var cover = new DesktopScene.Window(B, -600, 0, 1400, 1100, false);
            motion.setScene(covered ? scene(cover, host) : scene());
            double startY = motion.feetY();
            DesktopPose pose = motion.advance(.05, false, false, false, 0, 0);
            check(pose.action().action() != DesktopAction.VOID_CATCH && motion.feetY() > startY,
                    "Lost support first causes a brief visible fall");
            motion.unseat(56);
            for (int tick = 0; tick < 8 && pose.action().action() != DesktopAction.VOID_CATCH; tick++)
                pose = motion.advance(.05, false, false, false, 0, 0);
            check(pose.action().action() == DesktopAction.VOID_CATCH && !motion.standingOnWindow(),
                    "Minimization or occlusion catches the fall, including after unseating");
            double hoverY = motion.feetY();
            for (int tick = 0; tick < 12; tick++) motion.advance(.05, false, false, false, 0, 0);
            check(close(motion.feetY(), hoverY), "Void suspension stops downward movement");
            motion.beginDrag();
            pose = motion.advance(.05, false, true, false, 0, 0);
            check(!pose.action().active(), "Dragging cancels a pending or active suspension");
        }
        Random random = new Random(19);
        int catches = 0;
        for (int i = 0; i < 200; i++) {
            DesktopWindowTraversal traversal = new DesktopWindowTraversal(random);
            traversal.supportLost(0);
            if (traversal.advance(scene(), List.of(), 100, 200, 200, .5) != null) catches++;
        }
        check(catches > 150 && catches < 190, "Suspension is likely while preserving occasional uninterrupted falls");
    }

    private static void autonomousEncounters() {
        var desktop = scene(new DesktopScene.Window(A, 400, 350, 1100, 900, true),
                new DesktopScene.Window(B, -400, 650, 350, 1100, true),
                new DesktopScene.Window(new DesktopScene.WindowId(300, 3), 1150, 700, 1500, 1100, true));
        DesktopMotion motion = new DesktopMotion(DISPLAY, 200, new Random(7));
        motion.setScene(desktop);
        DesktopActionDirector director = new DesktopActionDirector(new Random(19));
        DesktopSeating seating = new DesktopSeating();
        DesktopPose pose = DesktopPose.IDLE;
        boolean peeked = false, jumped = false;
        for (int tick = 0; tick < 12_000 && !(peeked && jumped); tick++) {
            var movement = motion.advance(.1, !director.holdingPosition() && !seating.holdingPosition(), false, false, -900, -300);
            pose = director.advance(.1, movement.sitting(pose.sitting()), context(motion));
            pose = pose.sitting(seating.advance(.1, director.sitting(), motion.standingOnWindow(), false));
            peeked |= pose.action().action().peekSide() != 0;
            jumped |= pose.action().action() == DesktopAction.WINDOW_JUMP;
        }
        check(peeked && jumped, "Roaming, sitting and idle actions still allow peeks and cross-window jumps without commands");
    }

    private static void pointerBoundaries() {
        for (int trust : new int[]{0, 49, 50, 99, 100}) {
            DesktopPointerBoundary detector = new DesktopPointerBoundary(always());
            int reactions = 0;
            for (int tick = 0; tick < 100; tick++) {
                int x = tick % 2 == 0 ? 70 : 130;
                var action = detector.advance(.04, trust, true, true, x, 40, 0, 0, 200);
                if (action.dodgeSide() != 0) reactions++;
            }
            check(reactions == (trust < 100 ? 1 : 0), "Repeated fast face crossings respect trust and the dodge cooldown");
        }
        DesktopPointerBoundary gentle = new DesktopPointerBoundary(always());
        DesktopPointerBoundary movingAvatar = new DesktopPointerBoundary(always());
        for (int tick = 0; tick < 120; tick++) {
            int x = 100 + (int) (10 * Math.sin(tick * .2));
            check(gentle.advance(.05, 0, true, true, x, 40, 0, 0, 200) == DesktopAction.NONE,
                    "Slow strokes do not count as harassment");
            check(movingAvatar.advance(.05, 0, true, false, 100, 40, tick % 2 == 0 ? -20 : 20, 0, 200) == DesktopAction.NONE,
                    "Window motion beneath a stationary pointer never manufactures pointer harassment");
        }
        DesktopActionDirector director = new DesktopActionDirector(always());
        var enabled = new DesktopBehaviorContext(true, A, false, false, false, false, false);
        director.advance(.1, DesktopPose.IDLE, enabled);
        check(director.reactToPointer(DesktopAction.DODGE_LEFT), "A boundary reaction can interrupt a current pose");
        var dodged = director.advance(.05, DesktopPose.IDLE, new DesktopBehaviorContext(true, null, false, false, false, false, false));
        check(dodged.action().action() == DesktopAction.DODGE_LEFT && !director.sitting(), "Support detachment cannot erase a queued dodge");
        director.advance(.1, new DesktopPose(1, 0, false, 0, 0, 0, true), enabled);
        check(!director.holdingPosition(), "Dragging cancels pointer reactions");
    }

    private static void quietHandHover() {
        for (int size : new int[]{192, 384, 512}) for (float hand : new float[]{.32F, .68F}) {
            DesktopPointerBoundary detector = new DesktopPointerBoundary(always());
            int x = -500 + Math.round(size * hand), y = 200 + Math.round(size * .48F);
            for (int tick = 0; tick < 20; tick++)
                check(detector.advance(.1, 100, true, true, x, y, -500, 200, size) == DesktopAction.NONE,
                        "The fingertip particle cannot appear before a full two-second dwell");
            DesktopAction reaction = DesktopAction.NONE;
            for (int tick = 0; tick < 4; tick++) {
                var next = detector.advance(.1, 100, true, true, x, y, -500, 200, size);
                if (next != DesktopAction.NONE) reaction = next;
            }
            check(reaction == DesktopAction.FINGERTIP_MOTE, "High trust can offer a mote at either hand and every supported avatar size");
            for (int tick = 0; tick < 40; tick++)
                check(detector.advance(.1, 100, true, true, x, y, -500, 200, size) == DesktopAction.NONE,
                        "Continued hovering does not restart the particle repeatedly");
        }
        DesktopPointerBoundary reset = new DesktopPointerBoundary(always());
        for (int tick = 0; tick < 16; tick++) reset.advance(.1, 100, true, true, 64, 96, 0, 0, 200);
        reset.advance(.1, 100, false, true, 64, 96, 0, 0, 200);
        for (int tick = 0; tick < 16; tick++) check(reset.advance(.1, 100, true, true, 64, 96, 0, 0, 200) == DesktopAction.NONE,
                "Chatting, hiding or crossing discards partial hover dwell");
        DesktopPointerBoundary drifting = new DesktopPointerBoundary(always());
        for (int tick = 0; tick < 80; tick++) check(drifting.advance(.1, 100, true, true, 60 + tick % 4 * 5, 96, 0, 0, 200) == DesktopAction.NONE,
                "A drifting pointer cannot build a stationary dwell");
    }

    private static void dodgeMotion() {
        for (int size : new int[]{192, 384, 512}) for (int side : new int[]{-1, 1}) {
            DesktopMotion motion = new DesktopMotion(DISPLAY, size, always());
            motion.moveTo(-300, 100);
            double start = motion.feetX();
            motion.dodge(side);
            motion.advance(.05, false, false, false, 0, 0);
            check(Math.abs(motion.feetX() - start) > 0 && Math.abs(motion.feetX() - start) < size * .28,
                    "The void step eases into a partial-body displacement");
            for (int tick = 0; tick < 5; tick++) motion.advance(.05, false, false, false, 0, 0);
            check(close(motion.feetX(), start + side * size * .28), "Dodge displacement scales with avatar size");
            motion.dodge(-side);
            motion.beginDrag();
            double x = motion.feetX();
            motion.advance(.05, false, true, false, 0, 0);
            check(close(motion.feetX(), x), "Pointer capture cancels a running void step");
        }
    }

    private static void poseAndMask() {
        var pointer = DesktopPose.IDLE.pointingAt(.31F, .53F).pointer();
        var copied = DesktopPose.IDLE.pointingAt(.31F, .53F).floating(true).sitting(1)
                .withLook(10, 5).action(new DesktopActionState(DesktopAction.FINGERTIP_MOTE, .4F)).fx(DesktopVisualFx.NONE);
        check(copied.pointer().equals(pointer), "Pose adapters preserve the pointer target for animation and rendering");
        var locked = copied.pointingAt(.8F, .5F, -1);
        check(locked.pointer().handSide() == -1, "A moving pointer cannot teleport the mote to the other hand");
        for (var action : List.of(DesktopAction.WINDOW_PEEK_LEFT, DesktopAction.WINDOW_PEEK_RIGHT)) {
            int[] pixels = new int[10_000];
            Arrays.fill(pixels, -1);
            var pose = DesktopPose.IDLE.action(new DesktopActionState(action, .4F));
            DesktopWindowMask.apply(pose, pixels, 100);
            long retained = Arrays.stream(pixels).filter(pixel -> pixel != 0).count();
            check(retained == 5600, "A peek exposes half the body and keeps the window-facing half transparent");
            int inside = action.peekSide() < 0 ? 80 : 20, outside = 100 - inside;
            check(pixels[50 * 100 + inside] == 0 && pixels[50 * 100 + outside] == -1, "The mask follows the correct side of the border");
            Arrays.fill(pixels, -1);
            DesktopWindowMask.apply(pose.action(new DesktopActionState(action, 0)), pixels, 100);
            check(Arrays.stream(pixels).allMatch(pixel -> pixel == -1), "Peek masking blends in from the unclipped frame");
        }
    }

    private static DesktopScene scene(DesktopScene.Window... windows) { return new DesktopScene(List.of(windows), List.of(DISPLAY)); }
    private static DesktopBehaviorContext context(DesktopMotion motion) {
        return new DesktopBehaviorContext(true, motion.standingOnWindow() ? motion.supportingWindow() : null, false, false, false, true, false);
    }
    private static Random always() {
        return new Random(0) {
            @Override public double nextDouble() { return 0; }
            @Override public int nextInt(int bound) { return 0; }
        };
    }
    private static boolean close(double a, double b) { return Math.abs(a - b) < 1e-6; }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
