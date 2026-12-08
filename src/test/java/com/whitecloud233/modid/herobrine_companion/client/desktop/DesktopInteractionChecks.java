package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.*;

import java.util.List;
import java.util.Random;

public final class DesktopInteractionChecks {
    private static int checks;

    public static void main(String[] args) {
        pointerSequences();
        trustAndCancellation();
        windowSeating();
        seatedGestures();
        System.out.println("DesktopInteractionChecks: " + checks + " checks passed");
    }

    private static void pointerSequences() {
        for (int size : new int[]{192, 384, 512}) {
            DesktopPointerGesture pointer = new DesktopPointerGesture();
            check(!pointer.press(size / 2, size / 5, size), "A head press waits before dragging");
            check(pointer.release(), "A head tap triggers a pat");
            check(!pointer.release(), "One tap cannot trigger two pats");
            pointer.press(size / 2, size / 5, size);
            check(!pointer.move(size / 12, 0), "A gentle horizontal stroke remains a pat");
            int pats = 0;
            for (int i = 0; i < 40; i++) if (pointer.advance(.1)) pats++;
            check(pats >= 1 && pats <= 2, "Holding a head touch is rate limited");
            check(!pointer.release(), "Releasing a held pat does not duplicate its reaction");
            pointer.press(size / 2, size / 5, size);
            check(pointer.move(size / 4, 0), "Pulling a head press farther becomes a drag");
            check(!pointer.advance(.1) && !pointer.release(), "Dragging cannot also pat the head");
            check(pointer.press(size / 2, size * 2 / 3, size), "Body dragging still starts immediately");
            pointer.cancel();
            check(!pointer.pressed() && !pointer.release(), "Capture loss drops a pending interaction");
        }
    }

    private static void trustAndCancellation() {
        int[] trust = {0, 49, 50, 99, 100, 1000};
        DesktopAction[] expected = {DesktopAction.PAT_GUARDED, DesktopAction.PAT_GUARDED, DesktopAction.PAT_SHY,
                DesktopAction.PAT_SHY, DesktopAction.HEAD_PAT, DesktopAction.HEAD_PAT};
        for (int i = 0; i < trust.length; i++) {
            DesktopActionDirector director = new DesktopActionDirector(new Random() {
                @Override public double nextDouble() { return 0; }
                @Override public int nextInt(int bound) { return 0; }
            });
            var context = new DesktopBehaviorContext(true, null, false, false, false, false, false);
            director.advance(.1, DesktopPose.IDLE, context);
            check(director.headPat(trust[i]) == expected[i], "Trust selects the appropriate head-touch reaction");
            check(director.holdingPosition(), "A pending pat immediately pauses roaming");
            DesktopPose pose = director.advance(.1, DesktopPose.IDLE, context);
            check(pose.action().action() == expected[i], "The selected reaction reaches the animation");
            check(director.headPat(trust[i]) == DesktopAction.NONE, "Rapid clicks cannot restart the reaction");
            pose = director.advance(.1, new DesktopPose(1, 0, false, 0, 0, 0, true), context);
            check(!pose.action().active() && !director.holdingPosition(), "Dragging immediately cancels affection");
            DesktopPose walking = new DesktopPose(1, .1F, true, 0, 0, 0, false);
            for (int tick = 0; tick < 240; tick++) director.advance(.1, walking, context);
            check(director.headPat(trust[i]) == expected[i], "Head touching becomes available after its cooldown");
            director.advance(.1, DesktopPose.IDLE, new DesktopBehaviorContext(false, null, false, false, false, false, false));
            pose = director.advance(.1, DesktopPose.IDLE, context);
            check(pose.action().action() != expected[i], "A hidden window never replays a stale touch");
        }
    }

    private static void windowSeating() {
        var display = new DesktopMotion.Area(0, 0, 1600, 1000);
        var id = new DesktopScene.WindowId(123, 1);
        DesktopMotion motion = new DesktopMotion(display, 384, new Random(1));
        motion.setScene(new DesktopScene(List.of(new DesktopScene.Window(id, 100, 450, 1000, 900, true)), List.of(display)));
        check(motion.standNear(500, 450), "A seat requires a visible window edge");
        DesktopSeating seating = new DesktopSeating();
        float blend = 0;
        double x = motion.feetX();
        for (int i = 0; i < 30; i++) {
            motion.advance(.05, !seating.holdingPosition(), false, false, 0, 0);
            blend = seating.advance(.05, true, motion.standingOnWindow(), false);
        }
        check(blend == 1 && motion.feetX() == x && motion.standingOnWindow(), "Sitting holds its window attachment while roaming is enabled");
        check(DesktopSeating.windowOffset(384, blend) == 108, "The hip pivot is lowered to the window edge");
        motion.setScene(new DesktopScene(List.of(new DesktopScene.Window(id, 200, 500, 1100, 950, true)), List.of(display)));
        motion.advance(.05, false, false, false, 0, 0);
        seating.advance(.05, true, motion.standingOnWindow(), false);
        check(Math.abs(motion.feetX() - x - 100) < .01 && motion.feetY() == 500, "A seated companion follows a moved window");
        motion.resize(512);
        check(motion.standingOnWindow() && DesktopSeating.windowOffset(512, blend) == 144, "Seated resizing preserves support and scales the anchor");
        float previous = blend;
        for (int i = 0; i < 10; i++) {
            blend = seating.advance(.05, false, true, false);
            check(blend <= previous, "Standing up blends smoothly out of sitting");
            previous = blend;
        }
        check(!seating.holdingPosition(), "Standing up releases autonomous movement");
        seating.advance(.1, true, true, false);
        motion.setScene(new DesktopScene(List.of(), List.of(display)));
        DesktopPose floating = motion.advance(.05, false, false, false, 0, 0);
        check(seating.advance(.05, true, motion.standingOnWindow(), false) == 0 && floating.floating()
                && !seating.holdingPosition(), "Closing or hiding the supporting window restores hovering");
        check(seating.advance(.1, true, true, true) == 0 && !seating.holdingPosition(), "Dragging or crossing cancels a seat immediately");
    }

    private static void seatedGestures() {
        DesktopAnimationSampler sampler = new DesktopAnimationSampler();
        float[] channels = new float[DesktopAnimationSampler.CHANNELS];
        for (DesktopAction action : List.of(DesktopAction.HEAD_PAT, DesktopAction.PAT_SHY, DesktopAction.PAT_GUARDED,
                DesktopAction.WAVE, DesktopAction.GAME_WINDOW_PEEK, DesktopAction.KNOCK)) {
            DesktopPose pose = DesktopPose.IDLE.sitting(1).action(new DesktopActionState(action, .5F));
            sampler.sample(pose, channels);
            check(channels[18] == -90 && channels[21] == -90 && channels[DesktopAnimationSampler.OFFSET_Y] == 0,
                    "Upper-body gestures preserve a seated hip and leg pose");
            check(pose.floating(false).eating(false).sitting() == 1, "Pose copies preserve sitting");
            check(pose.crossing(new DesktopCrossing(.5F, false)).sitting() == 0, "Crossing cannot retain a sitting pose");
        }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        checks++;
    }
}
