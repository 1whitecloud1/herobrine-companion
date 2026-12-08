package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionState;
import java.util.Random;

public final class DesktopMicroInteractionChecks {
    private static int checks;
    private static final DesktopMotion.Area WORK = new DesktopMotion.Area(-600, -100, -200, 300);
    private static final DesktopScene.Occupancy OPEN = DesktopScene.Occupancy.OPEN;

    public static void main(String[] args) {
        crackWipe();
        cursorNudge();
        System.out.println("DesktopMicroInteractionChecks: " + checks + " checks passed");
    }

    private static void crackWipe() {
        var wipe = new DesktopCrackWipe();
        for (int x = 0; x < 160; x += 5)
            check(!wipe.advance(.25F, true, x, 76, 0, 0, 200), "A straight pass never wipes");
        boolean wiped = false;
        for (int x : new int[]{45, 75, 105, 75, 45})
            wiped |= wipe.advance(.25F, true, x, 76, 0, 0, 200);
        check(wiped, "A reversal over the impact point wipes the crack");

        var fx = new DesktopFxDirector(new Random(12), () -> 12);
        var knock = DesktopPose.IDLE.action(new DesktopActionState(DesktopAction.KNOCK, .5F));
        var impact = fx.apply(.05, knock, 0, 0, 0, false, false).fx();
        fx.triggerActionSeedBump();
        var healing = fx.apply(.05, DesktopPose.IDLE, 0, 0, 0, false, false).fx();
        check(healing.crackLife() > impact.crackLife() && healing.hasOverlayVfx()
                && healing.crackSeed() == impact.crackSeed(), "Knock ends with the same independently healing pattern");
        check(healing.withRift(1, 0, 0, 1, 0, 0, 0, 0).crackLife() == healing.crackLife(), "Pose copies preserve the crack");
        check(fx.wipeCracks() && !fx.wipeCracks(), "A single wipe starts the weld");
        float life = healing.crackLife();
        for (int i = 0; i < 5; i++) {
            healing = fx.apply(.1, DesktopPose.IDLE, 0, 0, 0, false, false).fx();
            check(healing.crackLife() > life && healing.crackPulse() > 0, "Welding advances smoothly with feedback");
            life = healing.crackLife();
        }
        check(fx.apply(.1, DesktopPose.IDLE, 0, 0, 0, false, false).fx().crackLife() == 0, "Welding finishes within .6 seconds");
        fx.apply(.05, knock, 0, 0, 0, false, false);
        check(fx.quiet(knock).fx().crackLife() == 0 && !fx.wipeCracks(), "Fullscreen clears residual cracks");
        fx.apply(.05, knock, 0, 0, 0, false, false);
        var drag = new DesktopPose(1, 0, false, 0, 0, 0, true);
        check(fx.apply(.05, drag, 0, 0, 0, false, false).fx().crackLife() == 0, "Drag clears residual cracks");
        fx.apply(.05, knock, 0, 0, 0, false, false);
        for (int i = 0; i < 102; i++) healing = fx.apply(.1, DesktopPose.IDLE, 0, 0, 0, false, false).fx();
        check(healing.crackLife() == 0, "Untouched glass heals on its own");
    }

    private static void cursorNudge() {
        var nudge = new DesktopCursorNudge(new Random(12));
        for (int scenario = 0; scenario < 5; scenario++) {
            var occupancy = scenario == 1 ? DesktopScene.Occupancy.FULLSCREEN
                    : scenario == 2 ? DesktopScene.Occupancy.MAXIMIZED : OPEN;
            boolean announced = false;
            for (int i = 0; i < 100; i++) announced |= nudge.advance(.05, scenario != 0, true, occupancy, scenario == 3,
                    scenario == 4, DesktopAction.NONE, -400, 100, -500, 60, 200, WORK).announce();
            check(!announced, "Disabled, occupied, busy or pressed input prevents nudging");
        }
        for (int scenario = 0; scenario < 4; scenario++) {
            nudge = new DesktopCursorNudge(new Random(12));
            boolean announced = false;
            for (int i = 0; i < 52; i++) {
                var update = tick(nudge, DesktopAction.NONE, -400, 100, false);
                if (i < 50) check(!update.announce(), "A brief hover is insufficient");
                if (update.announce()) { announced = true; break; }
            }
            check(announced, "Dwell starts a warning");
            for (int i = 0; i < 8; i++)
                check(tick(nudge, DesktopAction.CURSOR_NUDGE, -400, 100, false).nextCursorPos() == null,
                        "The warning never moves the pointer");
            if (scenario == 0) {
                var cancel = tick(nudge, DesktopAction.CURSOR_NUDGE, -330, 100, false);
                check(cancel.cancelled() && cancel.nextCursorPos() == null, "Leaving during warning cancels");
                continue;
            }
            int x = -400, y = 100, moves = 0;
            for (int i = 0; i < 15; i++) {
                var update = tick(nudge, DesktopAction.CURSOR_NUDGE, x, y, false);
                var point = update.nextCursorPos();
                if (point == null) continue;
                x = point.x();
                y = point.y();
                moves++;
                check(x >= WORK.left() + 16 && x <= WORK.right() - 16 && Math.abs(y - 100) <= 10, "Every step stays on the same monitor");
                nudge.moved(update);
                if (scenario == 1 || scenario == 2) {
                    var cancel = tick(nudge, DesktopAction.CURSOR_NUDGE, scenario == 1 ? x - 15 : x, y, scenario == 2);
                    check(cancel.cancelled() && cancel.nextCursorPos() == null, "User movement or a button overrides the next step");
                    break;
                }
                if (update.last()) break;
            }
            if (scenario == 3) {
                check(moves == 5 && Math.abs(x + 400) == 68, "Five accepted steps complete the bounded push");
                boolean repeated = false;
                for (int i = 0; i < 899; i++) repeated |= tick(nudge, DesktopAction.NONE, -400, 100, false).announce();
                check(!repeated, "Cooldown prevents another warning for at least 45 seconds");
            }
        }
    }

    private static DesktopCursorNudge.Update tick(DesktopCursorNudge nudge, DesktopAction action, int x, int y, boolean down) {
        return nudge.advance(.05, true, true, OPEN, false, down, action, x, y, -500, 60, 200, WORK);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
