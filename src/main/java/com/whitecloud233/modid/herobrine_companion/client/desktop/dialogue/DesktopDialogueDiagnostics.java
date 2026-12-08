package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/** Opt-in aggregate counters. The API cannot accept text, application identities or observation timestamps. */
public final class DesktopDialogueDiagnostics {
    public enum Reason {
        CANDIDATE, SELECTED, DISPLAYED, LOCAL_REPLY, AI_REQUEST, AI_FALLBACK, AI_QUOTA,
        UNAVAILABLE, SUSPENDED, CONVERSATION_BUSY, GAME_SCREEN, SPEECH_BUSY, INTERRUPTED,
        EXPIRED, FACT_CHANGED, TOPIC_DISABLED, COALESCED, QUEUE_FULL, MILESTONE_SEEN,
        NO_RECEIPT, NOT_SELECTED, FEEDBACK_COOLDOWN, STATUS_COOLDOWN, PENDING,
        QUIET_MODE, MANUAL_PAUSE, LOW_DISTURBANCE, RECENT_CHAT, INTERVAL, DISPLAY_QUOTA, QUESTION_LIMIT,
        SKIPPED, MEMORY_USED, TOPIC_COOLDOWN, RUN_MILESTONE, REMINDER_COOLDOWN, APP_COOLDOWN, NO_VARIANT
    }
    public record Counter(DesktopDialogueEvent.Kind kind, Reason reason) { }
    public record Snapshot(boolean enabled, Map<Counter, Long> counts, DesktopCompanionshipSchedule.Budget budget) {
        public Snapshot { counts = Map.copyOf(counts); }
    }

    private boolean enabled;
    private final Map<Counter, Long> counts = new HashMap<>();

    public synchronized void enable(boolean value) {
        if (enabled != value || !value) counts.clear();
        enabled = value;
    }
    public synchronized void clear() { counts.clear(); }
    public synchronized void record(DesktopDialogueEvent.Kind kind, Reason reason) {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(reason);
        if (enabled) counts.merge(new Counter(kind, reason), 1L, (previous, amount) -> previous == Long.MAX_VALUE ? previous : previous + amount);
    }
    public synchronized Snapshot snapshot(DesktopCompanionshipSchedule.Budget budget) {
        return new Snapshot(enabled, counts, budget);
    }

    public static Reason reason(DesktopCompanionshipSchedule.Suppression suppression) {
        return switch (suppression) {
            case NONE -> throw new IllegalArgumentException("Not suppressed");
            case QUIET_MODE -> Reason.QUIET_MODE;
            case MANUAL_PAUSE -> Reason.MANUAL_PAUSE;
            case LOW_DISTURBANCE -> Reason.LOW_DISTURBANCE;
            case PENDING -> Reason.PENDING;
            case RECENT_CHAT -> Reason.RECENT_CHAT;
            case INTERVAL -> Reason.INTERVAL;
            case DISPLAY_QUOTA -> Reason.DISPLAY_QUOTA;
            case QUESTION_LIMIT -> Reason.QUESTION_LIMIT;
        };
    }
    public static Reason reason(DesktopDialogueSelector.Suppression suppression) {
        return switch (suppression) {
            case NONE -> throw new IllegalArgumentException("Not suppressed");
            case SKIPPED -> Reason.SKIPPED;
            case MEMORY_USED -> Reason.MEMORY_USED;
            case TOPIC_COOLDOWN -> Reason.TOPIC_COOLDOWN;
            case RUN_MILESTONE -> Reason.RUN_MILESTONE;
            case REMINDER_COOLDOWN -> Reason.REMINDER_COOLDOWN;
            case APP_COOLDOWN -> Reason.APP_COOLDOWN;
        };
    }
}
