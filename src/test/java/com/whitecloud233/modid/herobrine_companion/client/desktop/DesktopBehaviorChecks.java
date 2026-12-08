package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.*;

import java.util.EnumSet;
import java.util.List;
import java.util.Random;

public final class DesktopBehaviorChecks {
    private static int checks;
    private static final DesktopScene.WindowId WINDOW = new DesktopScene.WindowId(123, 1);
    private static final DesktopBehaviorContext QUIET = context(null, false, false, false, false, false);
    private static final EnumSet<DesktopAction> ANOMALIES = EnumSet.of(DesktopAction.CONJURE_CHAIR, DesktopAction.RIFT, DesktopAction.KNOCK);

    public static void main(String[] args) {
        observations();
        contextualChoices();
        quietAndActiveDesktops();
        autonomousSeats();
        gameWindowPeek();
        clockGaze();
        contactAndInterruptions();
        reactions();
        movement();
        System.out.println("DesktopBehaviorChecks: " + checks + " checks passed across scene-driven choices, seats and contact");
    }

    private static void observations() {
        var display = new DesktopMotion.Area(-1600, 0, 1600, 1000);
        var scene = new DesktopScene(List.of(new DesktopScene.Window(WINDOW, 100, 450, 1000, 900, true)), List.of(display));
        DesktopSceneActivity activity = new DesktopSceneActivity();
        var first = activity.observe(scene, -100, 500);
        check(!first.cursorActive() && !first.sceneChanged(), "First observations establish a baseline");
        var equal = activity.observe(new DesktopScene(scene.windows(), scene.displays()), -99, 501);
        check(!equal.cursorActive() && !equal.sceneChanged(), "Equivalent native polls and pointer jitter are quiet");
        check(activity.observe(scene, -96, 500).cursorActive(), "Accumulated pointer movement is activity across displays");
        var moved = new DesktopScene(List.of(new DesktopScene.Window(WINDOW, 150, 500, 1050, 950, true)), List.of(display));
        check(activity.observe(moved, -96, 500).sceneChanged(), "Moving or resizing a window changes the scene");
        check(activity.observe(new DesktopScene(List.of(), List.of(display)), -96, 500).sceneChanged(), "Closing a window changes the scene");
    }

    private static void contextualChoices() {
        DesktopActionDirector director = new DesktopActionDirector(fixed(0));
        var near = context(null, false, false, true, false, false);
        for (int i = 0; i < 25; i++)
            require(!step(director, near).action().active(), "Appearing or hovering the pointer cannot command a greeting");
        check(true, "There is no obligatory entrance or cursor greeting");
        DesktopPose changed = step(director, context(null, false, false, false, false, true));
        check(!changed.action().active(), "A changed desktop is observed before any reaction");
        boolean looked = false;
        for (int i = 0; i < 35; i++) looked |= step(director, QUIET).action().action() == DesktopAction.LOOK_AROUND;
        check(looked, "A stable window change can prompt a delayed glance");
        for (int i = 0; i < 3000; i++) {
            DesktopAction action = step(director, near).action().action();
            require(action != DesktopAction.WAVE && !ANOMALIES.contains(action), "Nearby cursor is attention, not an animation command");
        }
        check(true, "A nearby pointer never summons a greeting or anomaly");
        DesktopActionDirector waiting = new DesktopActionDirector(fixed(0));
        var conversation = context(null, true, true, false, false, false);
        check(!step(waiting, conversation).action().active(), "Opening chat does not force a nod or thinking pose");
        EnumSet<DesktopAction> seen = EnumSet.noneOf(DesktopAction.class);
        for (int i = 0; i < 600; i++) {
            DesktopAction action = step(waiting, conversation).action().action();
            seen.add(action);
            require(action == DesktopAction.NONE || action == DesktopAction.THINK || action == DesktopAction.LOOK_AROUND,
                    "Conversation permits only calm contextual gestures");
        }
        check(seen.contains(DesktopAction.THINK), "A longer reply wait can lead to a chosen thinking pose");
        check(step(waiting, QUIET).action().action() != DesktopAction.NOD, "Receiving a reply does not mechanically nod");
    }

    private static void quietAndActiveDesktops() {
        EnumSet<DesktopAction> seen = EnumSet.noneOf(DesktopAction.class);
        for (int seed = 0; seed < 8; seed++) {
            DesktopActionDirector director = new DesktopActionDirector(new Random(seed));
            DesktopAction previous = DesktopAction.NONE;
            int anomalies = 0;
            for (int i = 0; i < 12000; i++) {
                DesktopAction action = step(director, QUIET).action().action();
                seen.add(action);
                require(action != DesktopAction.WAVE && action != DesktopAction.CLAP && action != DesktopAction.DANCE,
                        "Autonomous behavior never becomes a commanded performance");
                if (ANOMALIES.contains(action) && action != previous) anomalies++;
                previous = action;
            }
            check(anomalies > 0 && anomalies < 12, "Anomalies are rare across twenty minutes of quiet desktop time");
        }
        check(seen.containsAll(EnumSet.of(DesktopAction.THINK, DesktopAction.LOOK_AROUND, DesktopAction.STRETCH)),
                "Quiet desktop behavior varies rather than repeating one gesture");
        check(seen.containsAll(ANOMALIES), "All three anomalies remain reachable without an action command");
        for (DesktopBehaviorContext active : List.of(context(null, false, false, false, true, false),
                context(null, false, false, false, false, true), context(null, true, false, false, false, false))) {
            DesktopActionDirector director = new DesktopActionDirector(fixed(0));
            for (int i = 0; i < 4000; i++)
                require(!ANOMALIES.contains(step(director, active).action().action()), "Activity suppresses intrusive anomalies");
            check(true, "Cursor activity, changing windows and conversation suppress anomalies");
        }
    }

    private static void autonomousSeats() {
        DesktopActionDirector director = new DesktopActionDirector(fixed(0));
        var edge = context(WINDOW, false, false, false, false, false);
        check(step(director, edge).action().action() == DesktopAction.LAND, "Landing retains its physical settling motion");
        boolean seated = false;
        for (int i = 0; i < 80; i++) {
            step(director, edge);
            if (director.sitting()) { seated = true; break; }
        }
        check(seated && director.holdingPosition(), "Remaining on an exposed edge can lead to a self-chosen seat");
        step(director, context(WINDOW, false, false, false, false, true));
        check(director.sitting(), "Moving the same support window preserves the seat");
        boolean stood = false;
        for (int i = 0; i < 700; i++) {
            step(director, edge);
            if (!director.sitting()) { stood = true; break; }
        }
        check(stood, "A seat eventually ends without a stand-up command");
        for (int i = 0; i < 700 && !director.sitting(); i++) step(director, edge);
        check(director.sitting(), "A later quiet visit can produce another seat");
        step(director, QUIET);
        check(!director.sitting(), "Losing the supporting window releases the seat");
        for (DesktopBehaviorContext unsuitable : List.of(QUIET, context(WINDOW, true, false, false, false, false),
                context(WINDOW, false, false, false, false, true), context(WINDOW, false, false, true, false, false))) {
            DesktopActionDirector other = new DesktopActionDirector(fixed(0));
            for (int i = 0; i < 150; i++) {
                step(other, unsuitable);
                require(!other.sitting(), "A seat requires a stable support and an undisturbed moment");
            }
            check(true, "Unsuitable contexts never summon a seat");
        }
        DesktopActionDirector guarded = new DesktopActionDirector(fixed(0));
        for (int i = 0; i < 40; i++) step(guarded, edge);
        check(guarded.sitting(), "Seat fixture reaches the chosen pose");
        step(guarded, context(new DesktopScene.WindowId(124, 1), false, false, false, false, false));
        check(!guarded.sitting(), "Switching supporting windows starts a new observation period");
    }

    private static void clockGaze() {
        var primary = new DesktopMotion.Area(0, 0, 1920, 1080);
        var work = new DesktopMotion.Area(0, 0, 1920, 1040);
        var secondary = new DesktopMotion.Area(-1600, 0, 0, 1080);
        var scene = new DesktopScene(List.of(), List.of(secondary, primary), List.of(secondary, work));
        var open = DesktopScene.Occupancy.OPEN;
        check(DesktopTaskbarClock.near(scene, 1800, 1030, 384, open), "Primary bottom-right band contains the clock");
        for (int x : new int[]{-20, 50, 960})
            check(!DesktopTaskbarClock.near(scene, x, 1040, 384, open), "Other corners and displays have no clock interest");
        check(!DesktopTaskbarClock.near(new DesktopScene(List.of(), List.of(primary)), 1800, 1060, 384, open)
                && !DesktopTaskbarClock.near(scene, 1800, 1030, 384, DesktopScene.Occupancy.FULLSCREEN),
                "Hidden taskbar and fullscreen suppress clock interest");
        var context = new DesktopBehaviorContext(true, null, false, false, false, false, false, open, false, true);
        var director = new DesktopActionDirector(fixed(0));
        boolean finished = false;
        for (int i = 0; i < 550; i++) {
            step(director, context);
            finished |= director.consumeCompleted() == DesktopAction.CLOCK_GAZE;
        }
        check(finished, "Waiting by the clock produces a completed gaze");
    }

    private static void gameWindowPeek() {
        var game = new DesktopBehaviorContext(true, WINDOW, false, false, false, false, false,
                DesktopScene.Occupancy.WINDOWED, true, false);
        var ordinary = context(WINDOW, false, false, false, false, false);
        var other = new DesktopActionDirector(fixed(0));
        for (int i = 0; i < 2000; i++)
            require(step(other, ordinary).action().action() != DesktopAction.GAME_WINDOW_PEEK, "Ordinary windows never trigger a game peek");
        for (int interruption = 0; interruption < 5; interruption++) {
            var director = new DesktopActionDirector(fixed(0));
            for (int i = 0; i < 600 && director.state().action() != DesktopAction.GAME_WINDOW_PEEK; i++) step(director, game);
            check(director.state().action() == DesktopAction.GAME_WINDOW_PEEK, "A stable game window triggers a peek");
            director.consumeCompleted();
            switch (interruption) {
                case 1 -> step(director, QUIET);
                case 2 -> director.advance(.1, new DesktopPose(1, 0, false, 0, 0, 0, true), game);
                case 3 -> { director.reactToWorldAlert(); step(director, game); }
                case 4 -> step(director, new DesktopBehaviorContext(true, WINDOW, false, false, false, false, false,
                        DesktopScene.Occupancy.FULLSCREEN, true, false));
            }
            if (interruption == 0) {
                for (int i = 0; i < 65 && director.state().action() == DesktopAction.GAME_WINDOW_PEEK; i++) step(director, game);
            }
            check((director.consumeCompleted() == DesktopAction.GAME_WINDOW_PEEK) == (interruption == 0)
                    && director.state().action() != DesktopAction.GAME_WINDOW_PEEK, "Only a naturally finished peek reports completion");
        }
    }

    private static void contactAndInterruptions() {
        DesktopActionDirector ignoring = new DesktopActionDirector(fixed(.99));
        step(ignoring, QUIET);
        check(ignoring.headPat(1000) == DesktopAction.NONE && !ignoring.holdingPosition(), "Even trusted contact can be ignored");
        DesktopActionDirector busy = new DesktopActionDirector(fixed(0));
        DesktopPose pose = DesktopPose.IDLE;
        for (int i = 0; i < 90; i++) pose = step(busy, QUIET);
        check(pose.action().active() && busy.headPat(1000) == DesktopAction.NONE, "Touch cannot interrupt a chosen gesture");
        DesktopAction current = pose.action().action();
        check(step(busy, QUIET).action().action() == current, "Ignored contact preserves the existing action");
        DesktopActionDirector touch = new DesktopActionDirector(fixed(0));
        step(touch, QUIET);
        check(touch.headPat(1000) == DesktopAction.HEAD_PAT, "Contact can be accepted in a quiet moment");
        DesktopBehaviorContext hidden = new DesktopBehaviorContext(false, null, false, false, false, false, false);
        check(!step(touch, hidden).action().active() && !touch.holdingPosition(), "Hiding clears pending contact and mobility holds");
        for (int i = 0; i < 50; i++) require(!step(touch, QUIET).action().active(), "Returning does not replay queued contact");
        check(true, "Resuming observes a fresh quiet interval");
        for (DesktopPose interrupted : List.of(new DesktopPose(1, 0, false, 0, 0, 0, true),
                DesktopPose.IDLE.crossing(new DesktopCrossing(.4F, false)), DesktopPose.IDLE.eating(true))) {
            DesktopActionDirector director = new DesktopActionDirector(fixed(0));
            for (int i = 0; i < 40; i++) step(director, context(WINDOW, false, false, false, false, false));
            pose = director.advance(.1, interrupted, QUIET);
            check(!pose.action().active() && !director.sitting() && !director.holdingPosition(),
                    "Dragging, crossing and food override autonomous actions and seats");
        }
    }

    private static void movement() {
        DesktopMotion motion = new DesktopMotion(new DesktopMotion.Area(0, 0, 1600, 1000), 384, new Random(3));
        DesktopActionDirector director = new DesktopActionDirector(fixed(0));
        step(director, QUIET);
        director.headPat(200);
        double x = motion.feetX(), y = motion.feetY();
        for (int i = 0; i < 20; i++) {
            DesktopPose pose = motion.advance(.05, !director.holdingPosition(), false, false, 0, 0);
            director.advance(.05, pose, QUIET);
        }
        check(motion.feetX() == x && motion.feetY() == y, "A chosen reaction cannot slide along a roaming path");
        for (int i = 0; i < 140; i++) {
            DesktopPose pose = motion.advance(.05, !director.holdingPosition(), false, false, 0, 0);
            director.advance(.05, pose, QUIET);
        }
        check(motion.feetX() != x || motion.feetY() != y, "Roaming resumes after the chosen reaction ends");
    }

    private static void reactions() {
        DesktopActionDirector director = new DesktopActionDirector(fixed(0));
        step(director, QUIET);
        director.reactToJournalWrite();
        check(step(director, QUIET).action().action() == DesktopAction.JOURNAL_WRITE,
                "Journal write notification triggers quiet note-writing animation");
        director.reactToWorldAlert();
        check(step(director, QUIET).action().action() == DesktopAction.WORLD_ALERT,
                "World alert takes immediate priority over ongoing gesture");
        check(!ANOMALIES.contains(DesktopAction.WORLD_ALERT) && !ANOMALIES.contains(DesktopAction.JOURNAL_WRITE),
                "Linked world reactions never pollute random autonomous anomaly pool");
    }

    private static DesktopPose step(DesktopActionDirector director, DesktopBehaviorContext context) {
        return director.advance(.1, DesktopPose.IDLE.sitting(director.sitting() ? 1 : 0), context);
    }

    private static DesktopBehaviorContext context(DesktopScene.WindowId support, boolean chatting, boolean thinking,
                                                  boolean near, boolean active, boolean changed) {
        return new DesktopBehaviorContext(true, support, chatting, thinking, near, active, changed);
    }

    private static Random fixed(double value) {
        return new Random(0) {
            @Override public double nextDouble() { return value; }
            @Override public int nextInt(int bound) { return 0; }
        };
    }

    private static void check(boolean value, String message) { require(value, message); checks++; }
    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
