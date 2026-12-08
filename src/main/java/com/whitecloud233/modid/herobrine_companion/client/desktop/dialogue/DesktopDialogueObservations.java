package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext.Body;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext.Pose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import java.util.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;

/** Detects facts from completed actions and sampled body/time data. */
public final class DesktopDialogueObservations {
    private final EnumSet<DesktopDialogueEvent.Kind> milestones = EnumSet.noneOf(DesktopDialogueEvent.Kind.class);
    private long lastTick = Long.MIN_VALUE, activeNanos, seatedSince = Long.MIN_VALUE, lastDrag = Long.MIN_VALUE;
    private long nextAmbient = 3 * MINUTE, measuredNanos, displaySince, geometrySince;
    private DesktopScene.WindowId support;
    private DesktopDialogueLocation seat;
    private DesktopScene geometry;
    private int firstDisplay, stableDisplay, displayCount;
    private boolean supported, lostSupport;
    private boolean wasAwake;

    public List<DesktopDialogueEvent> observe(Body body, DesktopScene scene, long now, boolean awake, boolean countTime,
                                             boolean clockEnabled, int hour, int trust) {
        List<DesktopDialogueEvent> events = new ArrayList<>();
        long delta = lastTick == Long.MIN_VALUE ? 0 : now - lastTick;
        lastTick = now;
        if (delta < 0 || delta > 5 * SECOND || !awake || !wasAwake) {
            activeNanos = measuredNanos = 0;
            nextAmbient = 3 * MINUTE; seatedSince = Long.MIN_VALUE;
            support = null; seat = null; supported = lostSupport = false;
            firstDisplay = stableDisplay = 0;
            geometry = null;
            wasAwake = awake;
            return events;
        }
        wasAwake = true;
        boolean fresh = body.observedNanos() != Long.MIN_VALUE && now >= body.observedNanos() && now - body.observedNanos() <= 3 * SECOND;
        if (!fresh) { measuredNanos = 0; seatedSince = Long.MIN_VALUE; return events; }
        activeNanos += delta;
        measuredNanos = countTime ? measuredNanos + delta : 0;
        boolean stable = body.pose() == Pose.STANDING || body.pose() == Pose.SEATED;
        if (displayCount != body.displays()) { firstDisplay = stableDisplay = 0; displayCount = body.displays(); }
        if (!stable || stableDisplay != body.display()) { stableDisplay = stable ? body.display() : 0; displaySince = now; }
        if (stableDisplay > 0 && now - displaySince >= 2 * SECOND) {
            if (firstDisplay == 0) firstDisplay = stableDisplay;
            else if (stableDisplay != firstDisplay) once(events, DISPLAY, now);
        }
        if (body.supportingWindow() != null && stable) supported = true;
        if (support != null && body.supportingWindow() == null && body.pose() != Pose.DRAGGED
                && scene != null && scene.windows().stream().noneMatch(w -> w.id().equals(support))) lostSupport = true;
        if (stable && lostSupport) { events.add(new DesktopDialogueEvent(SUPPORT_LOST, now)); lostSupport = false; }
        var here = DesktopDialogueLocation.capture(body, scene, now);
        if (body.pose() == Pose.SEATED && body.supportingWindow() != null && here != null) {
            if (!Objects.equals(seat, here) || seatedSince == Long.MIN_VALUE) { seatedSince = now; seat = here; }
            if (now - seatedSince >= 20 * SECOND && milestones.add(SEATED)) events.add(new DesktopDialogueEvent(SEATED, now).withLocation(here));
        } else { seatedSince = Long.MIN_VALUE; seat = null; }
        support = body.supportingWindow();
        if (!Objects.equals(geometry, scene)) { geometry = scene; geometrySince = now; }
        if (activeNanos >= 2 * MINUTE && supported) once(events, EDGE, now);
        if (countTime && measuredNanos >= 15 * MINUTE) once(events, QUARTER_HOUR, now);
        if (countTime && measuredNanos >= 50 * MINUTE) once(events, BREAK, now);
        if (clockEnabled && activeNanos >= 3 * MINUTE && (hour >= 23 || hour < 5)) once(events, NIGHT, now);
        if (activeNanos >= nextAmbient) {
            nextAmbient = activeNanos + MINUTE;
            events.add(new DesktopDialogueEvent(MUSING, now));
            events.add(new DesktopDialogueEvent(PERSPECTIVE, now));
            events.add(new DesktopDialogueEvent(POSSIBILITIES, now));
            events.add(new DesktopDialogueEvent(WORDPLAY, now));
            events.add(new DesktopDialogueEvent(CURIOSITY, now));
            if (trust >= 100) events.add(new DesktopDialogueEvent(CHALLENGE, now));
            if (scene != null && !scene.windows().isEmpty() && now - geometrySince >= 15 * SECOND)
                events.add(new DesktopDialogueEvent(WINDOWS, now));
            if (trust >= 100 && seat != null && now - seatedSince >= 20 * SECOND)
                events.add(new DesktopDialogueEvent(NAME_PLACE, now).withLocation(seat));
        }
        return events;
    }
    private void once(List<DesktopDialogueEvent> events, DesktopDialogueEvent.Kind kind, long now) {
        if (milestones.add(kind)) events.add(new DesktopDialogueEvent(kind, now));
    }
    public DesktopDialogueEvent dragCompleted(long now) {
        boolean repeated = lastDrag != Long.MIN_VALUE && now >= lastDrag && now - lastDrag < 15 * SECOND;
        lastDrag = now;
        return new DesktopDialogueEvent(repeated ? DRAG_AGAIN : DRAG, now);
    }
    public static DesktopDialogueEvent completed(DesktopAction action, long now) {
        var kind = switch (action) {
            case GAME_WINDOW_PEEK -> GAME_PEEK;
            case CLOCK_GAZE -> CLOCK_GAZE;
            case HEAD_PAT -> PAT;
            case PAT_SHY -> PAT_SHY;
            case PAT_GUARDED -> PAT_GUARDED;
            case CONJURE_CHAIR -> CHAIR;
            case POCKET_CUBE -> CUBE;
            case KNOCK -> KNOCK;
            case RIFT -> RIFT;
            case VOID_CATCH -> CATCH;
            case FINGERTIP_MOTE -> POINTER;
            default -> null;
        };
        return kind == null ? null : new DesktopDialogueEvent(kind, now);
    }
}
