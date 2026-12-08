package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule;

import java.util.*;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/** Bounded candidate admission; settings, live facts and localized text remain with the caller. */
public final class DesktopDialogueCandidates {
    private final ArrayDeque<DesktopDialogueEvent> events = new ArrayDeque<>();
    private final DesktopCompanionshipSchedule schedule;
    private final DesktopDialogueSelector selector;
    private final DesktopDialogueDiagnostics diagnostics;

    public DesktopDialogueCandidates(DesktopCompanionshipSchedule schedule, DesktopDialogueSelector selector, DesktopDialogueDiagnostics diagnostics) {
        this.schedule = schedule; this.selector = selector; this.diagnostics = diagnostics;
    }

    public void offer(DesktopDialogueEvent event) {
        if (event == null) return;
        record(event, DesktopDialogueDiagnostics.Reason.CANDIDATE);
        events.removeIf(previous -> {
            boolean same = previous.kind() == event.kind() || previous.kind().topic.equals("touch") && event.kind().topic.equals("touch");
            if (same) record(previous, DesktopDialogueDiagnostics.Reason.COALESCED);
            return same;
        });
        if (events.size() == 8) {
            var lowest = events.stream().min(Comparator.comparingInt(e -> e.kind().priority())).orElseThrow();
            if (lowest.kind().priority() > event.kind().priority()) { record(event, DesktopDialogueDiagnostics.Reason.QUEUE_FULL); return; }
            events.remove(lowest);
            record(lowest, DesktopDialogueDiagnostics.Reason.QUEUE_FULL);
        }
        events.addLast(event);
    }

    public void discard(DesktopDialogueDiagnostics.Reason reason) {
        for (var event : events) record(event, reason);
        events.clear();
    }

    public DesktopDialogueSelector.Selection select(long now, DesktopAwarenessPolicy.Companionship mode, RandomGenerator random,
                                                     Predicate<DesktopDialogueEvent.Kind> allowed, Predicate<DesktopDialogueEvent> relevant,
                                                     BiPredicate<DesktopDialogueEvent, String> acceptable) {
        var candidates = List.copyOf(events);
        events.clear();
        var selections = new HashMap<DesktopDialogueEvent, DesktopDialogueSelector.Selection>();
        for (var event : candidates) {
            if (!event.fresh(now)) { record(event, DesktopDialogueDiagnostics.Reason.EXPIRED); continue; }
            if (!allowed.test(event.kind())) { record(event, DesktopDialogueDiagnostics.Reason.TOPIC_DISABLED); continue; }
            if (!relevant.test(event)) { record(event, DesktopDialogueDiagnostics.Reason.FACT_CHANGED); continue; }
            if (event.kind().ordinary) {
                var suppression = schedule.suppression(now, mode, event.kind().question());
                if (suppression != DesktopCompanionshipSchedule.Suppression.NONE) {
                    record(event, DesktopDialogueDiagnostics.reason(suppression)); continue;
                }
            } else {
                boolean status = event.kind() == DesktopDialogueEvent.Kind.ARRIVAL || event.kind() == DesktopDialogueEvent.Kind.REVISIT;
                if (status ? !schedule.statusReady(now) : !schedule.feedbackReady(now)) {
                    record(event, status ? DesktopDialogueDiagnostics.Reason.STATUS_COOLDOWN : DesktopDialogueDiagnostics.Reason.FEEDBACK_COOLDOWN);
                    continue;
                }
            }
            var suppression = selector.suppression(event, now, false);
            if (suppression != DesktopDialogueSelector.Suppression.NONE) { record(event, DesktopDialogueDiagnostics.reason(suppression)); continue; }
            var selection = selector.select(event, now, random, false, key -> acceptable.test(event, key));
            if (selection == null) record(event, DesktopDialogueDiagnostics.Reason.NO_VARIANT);
            else selections.put(event, selection);
        }
        for (var event : selector.rank(candidates, now, random, selections::containsKey)) {
            if (event.kind().ordinary && !schedule.reserve(now, mode, event.kind().question())) {
                var suppression = schedule.suppression(now, mode, event.kind().question());
                record(event, suppression == DesktopCompanionshipSchedule.Suppression.NONE
                        ? DesktopDialogueDiagnostics.Reason.PENDING : DesktopDialogueDiagnostics.reason(suppression));
                continue;
            }
            record(event, DesktopDialogueDiagnostics.Reason.SELECTED);
            for (var other : selections.keySet()) if (!other.equals(event)) record(other, DesktopDialogueDiagnostics.Reason.NOT_SELECTED);
            return selections.get(event);
        }
        return null;
    }

    private void record(DesktopDialogueEvent event, DesktopDialogueDiagnostics.Reason reason) { diagnostics.record(event.kind(), reason); }
}
