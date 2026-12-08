package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;

import java.util.List;

public record DesktopAwarenessSnapshot(long snapshotId, long policyVersion, DesktopPresenceContext presence,
                                       Focus foregroundNow, Focus lastNonCompanionForeground,
                                       Status supportingStatus, App supportingApp, Processes processes,
                                       List<Change> changes) {
    public enum Status { OBSERVED, PARTIAL, UNAVAILABLE, DISABLED }
    public enum FocusKind { APPLICATION, COMPANION_CHAT, COMPANION_UI, FILTERED, UNKNOWN }
    public enum WindowState { VISIBLE, MINIMIZED, NO_VISIBLE_WINDOW, UNKNOWN }
    public enum ChangeKind { STARTED, EXITED, FOREGROUND_CHANGED }

    public record App(String id, String name, String executable, boolean recognized) {
        public App {
            id = DesktopAwarenessText.clean(id, 80);
            name = DesktopAwarenessText.clean(name, 80);
            executable = DesktopAwarenessText.clean(executable, 80);
        }
    }
    public record Process(long pid, long createdAt) { public boolean instanceKnown() { return createdAt != 0; } }
    public record Group(App app, List<Process> processes, WindowState windowState, List<DesktopScene.WindowId> windows) {
        public Group { processes = List.copyOf(processes); windows = List.copyOf(windows); }
        public int count() { return processes.size(); }
    }
    public record Processes(Status status, long observedNanos, boolean truncated, List<Group> groups) {
        public Processes { groups = List.copyOf(groups); }
        public static Processes empty(Status status) { return new Processes(status, Long.MIN_VALUE, false, List.of()); }
    }
    public record Focus(Status status, FocusKind kind, App app, long observedNanos, long sinceNanos, long dwellNanos) {
        public static Focus empty(Status status) { return new Focus(status, FocusKind.UNKNOWN, null, Long.MIN_VALUE, Long.MIN_VALUE, 0); }
    }
    public record Change(ChangeKind kind, App app, long observedNanos) { }

    public DesktopAwarenessSnapshot { changes = List.copyOf(changes); }

    public DesktopAwarenessSnapshot withPresence(DesktopPresenceContext next, long now) {
        App supporting = null;
        Status support = processes.status() == Status.DISABLED ? Status.DISABLED : Status.UNAVAILABLE;
        var window = next.body().supportingWindow();
        if (window != null && DesktopAwarenessText.ageMillis(now, next.body().observedNanos()) >= 0
                && DesktopAwarenessText.ageMillis(now, next.body().observedNanos()) <= 3000
                && DesktopAwarenessText.ageMillis(now, processes.observedNanos()) >= 0
                && DesktopAwarenessText.ageMillis(now, processes.observedNanos()) <= 10_000) {
            for (Group group : processes.groups()) if (group.windows().contains(window)) {
                supporting = group.app();
                support = Status.OBSERVED;
                break;
            }
        }
        return new DesktopAwarenessSnapshot(snapshotId, policyVersion, next, foregroundNow,
                lastNonCompanionForeground, support, supporting, processes, changes);
    }

    public static DesktopAwarenessSnapshot empty(long version, Status status) {
        return new DesktopAwarenessSnapshot(0, version,
                new DesktopPresenceContext(DesktopPresenceContext.Phase.GAME, null, true),
                Focus.empty(status), Focus.empty(status), status, null, Processes.empty(status), List.of());
    }
}
