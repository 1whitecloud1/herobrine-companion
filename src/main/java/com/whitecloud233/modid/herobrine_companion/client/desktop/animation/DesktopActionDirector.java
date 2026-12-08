package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPropLayout;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.random.RandomGenerator;

public final class DesktopActionDirector {
    private static final List<DesktopAction> IDLE_ACTIONS = List.of(DesktopAction.THINK, DesktopAction.THINK,
            DesktopAction.LOOK_AROUND, DesktopAction.LOOK_AROUND, DesktopAction.STRETCH, DesktopAction.POCKET_CUBE);
    private static final List<DesktopAction> QUIET_ACTIONS = List.of(DesktopAction.THINK, DesktopAction.LOOK_AROUND);
    private static final List<DesktopAction> ANOMALIES = List.of(DesktopAction.CONJURE_CHAIR, DesktopAction.RIFT, DesktopAction.KNOCK);
    private final RandomGenerator random;
    private DesktopAction action = DesktopAction.NONE;
    private DesktopAction completed = DesktopAction.NONE;
    private DesktopAction previousIdle = DesktopAction.NONE, previousAnomaly = DesktopAction.NONE;
    private DesktopAction touch = DesktopAction.NONE;
    private DesktopAction reaction = DesktopAction.NONE;
    private DesktopScene.WindowId support;
    private float elapsed;
    private double clock, nextChoice, nextPat, nextAnomaly, nextSeat, seatUntil;
    private double quietSeconds, stableSeconds, supportedSeconds, nextSceneReaction;
    private double nextGamePeek, nextClockGaze;
    private double sceneReactionAt = Double.POSITIVE_INFINITY;
    private boolean suspended = true;
    private boolean sitting, chatting, thinking, fullscreen;

    public DesktopActionDirector() { this(new Random()); }
    public DesktopActionDirector(RandomGenerator random) { this.random = random; }

    public boolean holdingPosition() { return sitting || action != DesktopAction.NONE || touch != DesktopAction.NONE || reaction != DesktopAction.NONE; }
    public boolean sitting() { return sitting; }
    public double quietSeconds() { return quietSeconds; }
    public DesktopAction consumeCompleted() {
        DesktopAction result = completed;
        completed = DesktopAction.NONE;
        return result;
    }

    /** Triggers a calm parchment-and-rift animation when an in-world note/diary entry is recorded. */
    public void reactToJournalWrite() {
        if (reaction == DesktopAction.NONE) reaction = DesktopAction.JOURNAL_WRITE;
    }

    /** Triggers an urgent cross-world alert animation; takes precedence over non-touch idle actions. */
    public void reactToWorldAlert() {
        reaction = DesktopAction.WORLD_ALERT;
    }

    /** Triggers a brief hand-sweep dismissal when a floating desktop hologram finishes. */
    public void reactToHologramDismiss() {
        if (reaction == DesktopAction.NONE) reaction = DesktopAction.HOLOGRAM_DISMISS;
    }

    public boolean reactToPointer(DesktopAction next) {
        if (suspended || fullscreen || chatting || thinking || reaction != DesktopAction.NONE || action == DesktopAction.WORLD_ALERT)
            return false;
        if (next.dodgeSide() != 0) {
            reaction = next;
            touch = DesktopAction.NONE;
            return true;
        }
        if ((next == DesktopAction.FINGERTIP_MOTE || next == DesktopAction.CURSOR_NUDGE) && action == DesktopAction.NONE && touch == DesktopAction.NONE) {
            reaction = next;
            return true;
        }
        return false;
    }

    public boolean reactToClick(DesktopAction gesture) {
        if (suspended || fullscreen || action == DesktopAction.WORLD_ALERT || reaction == DesktopAction.WORLD_ALERT) return false;
        if (gesture != DesktopAction.NOD && gesture != DesktopAction.KNOCK_REPLY && gesture != DesktopAction.EYE_FLINCH
                && gesture != DesktopAction.SHOULDER_TURN && gesture != DesktopAction.HAND_TAP && gesture != DesktopAction.FOOT_STEP
                && gesture != DesktopAction.FOOT_TUCK && gesture != DesktopAction.HOLOGRAM_DISMISS && gesture.dodgeSide() == 0) return false;
        touch = gesture;
        reaction = DesktopAction.NONE;
        return true;
    }

    private boolean propInterrupted;

    public boolean interruptProp(DesktopAction prop) {
        if (action != prop || propInterrupted) return false;
        if (prop == DesktopAction.POCKET_CUBE && elapsed < DesktopPropLayout.CUBE_CRUSH)
            elapsed = DesktopPropLayout.CUBE_BURST;
        else if (prop == DesktopAction.RIFT) elapsed = Math.max(elapsed, prop.duration() - .24F);
        else return false;
        propInterrupted = true;
        return true;
    }

    public void cancelCursorNudge() {
        if (reaction == DesktopAction.CURSOR_NUDGE) reaction = DesktopAction.NONE;
        if (action == DesktopAction.CURSOR_NUDGE) cancel();
    }

    /** Contact can be ignored, and never interrupts something he has already chosen to do. */
    public DesktopAction headPat(int trust) {
        if (suspended || chatting || thinking || action != DesktopAction.NONE || touch != DesktopAction.NONE || reaction != DesktopAction.NONE || clock < nextPat)
            return DesktopAction.NONE;
        nextPat = clock + between(10, 22);
        if (random.nextDouble() >= (trust < 50 ? .55 : trust < 100 ? .65 : .8)) return DesktopAction.NONE;
        touch = trust < 50 ? DesktopAction.PAT_GUARDED : trust < 100 ? DesktopAction.PAT_SHY : DesktopAction.HEAD_PAT;
        return touch;
    }

    public DesktopPose advance(double deltaSeconds, DesktopPose pose, DesktopBehaviorContext context) {
        double dt = Double.isFinite(deltaSeconds) ? Math.max(0, Math.min(.1, deltaSeconds)) : 0;
        fullscreen = context.fullscreen();
        if (context.enabled()) clock += dt;
        if (!context.enabled() || pose.dragging() || pose.crossing() != null || pose.eating()) {
            cancel();
            suspended = true;
            touch = DesktopAction.NONE;
            reaction = DesktopAction.NONE;
            sitting = false;
            support = null;
            chatting = thinking = false;
            quietSeconds = stableSeconds = supportedSeconds = 0;
            sceneReactionAt = Double.POSITIVE_INFINITY;
            return pose.action(DesktopActionState.NONE);
        }
        if (suspended) {
            suspended = false;
            nextChoice = clock + between(8, 18);
            nextAnomaly = clock + between(90, 170);
            nextSeat = clock + between(3, 6);
            nextSceneReaction = clock + 2;
            nextGamePeek = clock + between(18, 35);
            nextClockGaze = clock + between(25, 45);
        }
        if (context.thinking() && !thinking) nextChoice = Math.min(nextChoice, clock + between(2, 5));
        chatting = context.chatting();
        thinking = context.thinking();
        quietSeconds = chatting || thinking || context.cursorActive() || context.sceneChanged() ? 0 : quietSeconds + dt;
        stableSeconds = context.sceneChanged() ? 0 : stableSeconds + dt;
        boolean supportChanged = !Objects.equals(support, context.support());
        if (supportChanged) {
            support = context.support();
            sitting = false;
            supportedSeconds = 0;
            nextSeat = clock + between(3, 6);
            if (support != null && touch == DesktopAction.NONE) begin(DesktopAction.LAND);
            else if (support == null) cancel();
        } else if (support != null) supportedSeconds += dt;
        if (pose.action().active()) {
            cancel();
            sitting = false;
            touch = DesktopAction.NONE;
            supportedSeconds = 0;
            return pose;
        }
        boolean gameEdge = support != null && context.onGameWindow() && context.allowsAnomalies();
        if (action == DesktopAction.CLOCK_GAZE && !context.nearTaskbarClock()) cancel();
        if (action == DesktopAction.GAME_WINDOW_PEEK && !gameEdge) cancel();
        if (!context.allowsAnomalies()) {
            if (ANOMALIES.contains(action)) cancel();
            nextAnomaly = clock + 90;
        }
        if (fullscreen) {
            if (!allowedDuringFullscreen(action)) cancel();
            if (!allowedDuringFullscreen(reaction)) reaction = DesktopAction.NONE;
            sitting = false;
            sceneReactionAt = Double.POSITIVE_INFINITY;
            nextChoice = clock + between(8, 18);
        }
        if (!fullscreen && context.sceneChanged() && clock >= nextSceneReaction && !Double.isFinite(sceneReactionAt)) {
            sceneReactionAt = clock + between(1.5, 4);
            nextSceneReaction = clock + between(25, 45);
        }
        if ((pose.walking() && action != DesktopAction.LAND) || ((chatting || thinking) && ANOMALIES.contains(action))) cancel();
        if (reaction.dodgeSide() != 0 || reaction == DesktopAction.FINGERTIP_MOTE || reaction == DesktopAction.CURSOR_NUDGE) {
            if (reaction.dodgeSide() != 0) sitting = false;
            begin(reaction);
            reaction = DesktopAction.NONE;
        } else if (touch != DesktopAction.NONE) {
            begin(touch);
            touch = DesktopAction.NONE;
        } else if (reaction == DesktopAction.WORLD_ALERT && action != DesktopAction.WORLD_ALERT) {
            begin(DesktopAction.WORLD_ALERT);
            reaction = DesktopAction.NONE;
        } else if (reaction == DesktopAction.JOURNAL_WRITE && action == DesktopAction.NONE) {
            begin(DesktopAction.JOURNAL_WRITE);
            reaction = DesktopAction.NONE;
        } else if (reaction == DesktopAction.HOLOGRAM_DISMISS && (action == DesktopAction.NONE
                || action == DesktopAction.THINK || action == DesktopAction.LOOK_AROUND)) {
            begin(DesktopAction.HOLOGRAM_DISMISS);
            reaction = DesktopAction.NONE;
        }
        if (action != DesktopAction.NONE) {
            elapsed += (float) dt;
            if (elapsed >= action.duration()) { if (!propInterrupted) completed = action; cancel(); }
        }
        if (!fullscreen) chooseSeat(context);
        if (!fullscreen && action == DesktopAction.NONE && !pose.walking()) {
            if (gameEdge && !chatting && !thinking && !context.cursorNear() && supportedSeconds >= 4
                    && stableSeconds >= 2 && clock >= nextGamePeek) {
                begin(DesktopAction.GAME_WINDOW_PEEK);
                nextGamePeek = clock + action.duration() + between(90, 160);
            } else if (context.nearTaskbarClock() && !chatting && !thinking && !context.cursorNear()
                    && stableSeconds >= 2.5 && clock >= nextClockGaze) {
                begin(DesktopAction.CLOCK_GAZE);
                nextClockGaze = clock + action.duration() + between(180, 300);
            } else if (clock >= sceneReactionAt && stableSeconds >= .6 && !chatting && !thinking) {
                sceneReactionAt = Double.POSITIVE_INFINITY;
                previousIdle = DesktopAction.LOOK_AROUND;
                begin(previousIdle);
            } else if (context.allowsAnomalies() && !chatting && !thinking && !context.cursorNear() && quietSeconds >= 35
                    && clock >= nextAnomaly && !sitting && pose.sitting() == 0) {
                List<DesktopAction> choices = ANOMALIES.stream().filter(next -> next != previousAnomaly
                        && (support == null || next != DesktopAction.CONJURE_CHAIR)).toList();
                previousAnomaly = choices.get(random.nextInt(choices.size()));
                begin(previousAnomaly);
            } else if (clock >= nextChoice) {
                nextChoice = clock + between(12, 30);
                double chance = chatting && !thinking ? .3 : context.cursorNear() ? .45 : .7;
                if (random.nextDouble() < chance) {
                    List<DesktopAction> pool = sitting || pose.sitting() > 0 || chatting || thinking || context.cursorNear()
                            || context.occupancy() == DesktopScene.Occupancy.MAXIMIZED ? QUIET_ACTIONS : IDLE_ACTIONS;
                    List<DesktopAction> choices = pool.stream().filter(next -> next != previousIdle).toList();
                    previousIdle = choices.get(random.nextInt(choices.size()));
                    begin(previousIdle);
                }
            }
        }
        return pose.action(state());
    }

    private void chooseSeat(DesktopBehaviorContext context) {
        if (sitting && clock >= seatUntil && !chatting && !thinking && action == DesktopAction.NONE) {
            sitting = false;
            nextSeat = clock + between(35, 70);
        } else if (!sitting && support != null && supportedSeconds >= 2 && stableSeconds >= 2 && clock >= nextSeat
                && !chatting && !thinking && !context.cursorNear() && action == DesktopAction.NONE) {
            nextSeat = clock + between(25, 55);
            if (random.nextDouble() < .65) {
                sitting = true;
                seatUntil = clock + between(25, 60);
            }
        }
    }

    public DesktopActionState state() {
        return action == DesktopAction.NONE ? DesktopActionState.NONE : new DesktopActionState(action, elapsed / action.duration());
    }

    private void begin(DesktopAction next) {
        action = next;
        propInterrupted = false;
        elapsed = 0;
        nextChoice = clock + next.duration() + between(12, 30);
        if (ANOMALIES.contains(next)) nextAnomaly = clock + next.duration() + between(100, 200);
    }

    private void cancel() {
        if (action != DesktopAction.NONE) nextChoice = clock + between(10, 24);
        action = DesktopAction.NONE;
        elapsed = 0;
    }

    private static boolean allowedDuringFullscreen(DesktopAction action) {
        return action == DesktopAction.NONE || action == DesktopAction.WORLD_ALERT || action == DesktopAction.HEAD_PAT
                || action == DesktopAction.PAT_SHY || action == DesktopAction.PAT_GUARDED;
    }

    private double between(double minimum, double maximum) { return minimum + random.nextDouble() * (maximum - minimum); }
}
