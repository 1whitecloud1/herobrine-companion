package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot.*;

public final class DesktopAwarenessTracker {
    private final DesktopAppResolver resolver = new DesktopAppResolver();
    private long version = -1;
    private long sequence;
    private Processes processes = Processes.empty(Status.DISABLED);
    private Focus foreground = Focus.empty(Status.DISABLED);
    private Focus previousForeground = Focus.empty(Status.DISABLED);
    private String focusKey = "";
    private String stableFocusKey = "";
    private long focusSince;
    private Map<String, Group> baseline;
    private final java.util.Set<DesktopAwarenessSnapshot.Process> excludedProcesses = new java.util.HashSet<>();
    private final Map<String, Integer> missing = new HashMap<>();
    private final List<Change> changes = new ArrayList<>();

    public synchronized void reset(DesktopAwarenessPolicy.State policy) {
        if (policy.version() < version) return;
        version = policy.version();
        Status status = policy.enabled() ? Status.UNAVAILABLE : Status.DISABLED;
        processes = Processes.empty(status);
        foreground = previousForeground = Focus.empty(status);
        focusKey = stableFocusKey = "";
        baseline = null;
        excludedProcesses.clear();
        missing.clear();
        changes.clear();
        sequence++;
    }

    public synchronized void acceptProcesses(DesktopAwarenessSource.ProcessSample sample, long ownPid,
                                              DesktopAwarenessPolicy.State policy) {
        if (policy.version() < version) return;
        if (version != policy.version()) reset(policy);
        if (!policy.enabled()) return;
        processes = resolver.group(sample, ownPid, policy);
        excludedProcesses.clear();
        for (var process : sample.processes()) if (policy.excludes(resolver.resolve(process.pid(), process.executable(), ownPid)))
            excludedProcesses.add(new DesktopAwarenessSnapshot.Process(process.pid(), process.createdAt()));
        Map<String, Group> current = new LinkedHashMap<>();
        processes.groups().forEach(group -> current.put(group.app().id(), group));
        if (baseline != null && sample.status() == Status.OBSERVED && !sample.truncated()) {
            for (var entry : current.entrySet()) {
                if (!baseline.containsKey(entry.getKey())) addChange(ChangeKind.STARTED, entry.getValue().app(), sample.observedNanos());
                missing.remove(entry.getKey());
            }
            Map<String, Group> next = new LinkedHashMap<>(current);
            for (var entry : baseline.entrySet()) if (!current.containsKey(entry.getKey())) {
                if (missing.merge(entry.getKey(), 1, Integer::sum) >= 2) {
                    addChange(ChangeKind.EXITED, entry.getValue().app(), sample.observedNanos());
                    missing.remove(entry.getKey());
                } else next.put(entry.getKey(), entry.getValue());
            }
            baseline = next;
        } else {
            baseline = sample.status() == Status.OBSERVED && !sample.truncated() ? current : null;
            missing.clear();
        }
        sequence++;
    }

    public synchronized void acceptFocus(DesktopAwarenessSource.FocusSample sample, DesktopAwarenessPolicy.State policy) {
        if (policy.version() < version) return;
        if (version != policy.version()) reset(policy);
        if (!policy.enabled()) return;
        App app = null;
        Status status = sample.status();
        FocusKind kind = sample.kind();
        if (kind == FocusKind.APPLICATION && sample.createdAt() != 0
                && excludedProcesses.contains(new DesktopAwarenessSnapshot.Process(sample.pid(), sample.createdAt())))
            kind = FocusKind.FILTERED;
        if (kind == FocusKind.APPLICATION) {
            for (Group group : processes.groups()) for (var process : group.processes()) {
                if (process.pid() == sample.pid() && sample.createdAt() != 0 && process.createdAt() == sample.createdAt()) app = group.app();
            }
            if (app == null || DesktopAwarenessText.ageMillis(sample.observedNanos(), processes.observedNanos()) > 10_000) {
                status = Status.UNAVAILABLE;
                kind = FocusKind.UNKNOWN;
                app = null;
            }
        }
        if (policy.excludes(app)) { kind = FocusKind.FILTERED; app = null; }
        String key = sample.handle() + ":" + sample.pid() + ":" + sample.createdAt() + ":" + kind;
        if (!key.equals(focusKey)) {
            focusKey = key;
            focusSince = sample.observedNanos();
        }
        foreground = new Focus(status, kind, app, sample.observedNanos(), focusSince,
                Math.max(0, sample.observedNanos() - focusSince));
        if (kind != FocusKind.COMPANION_CHAT && kind != FocusKind.COMPANION_UI && sample.status() == Status.OBSERVED && sample.handle() != 0)
            previousForeground = foreground;
        if (app != null && foreground.dwellNanos() >= 1_000_000_000L && !stableFocusKey.equals(key)) {
            if (!stableFocusKey.isEmpty()) addChange(ChangeKind.FOREGROUND_CHANGED, app, sample.observedNanos());
            stableFocusKey = key;
        }
        sequence++;
    }

    private void addChange(ChangeKind kind, App app, long now) {
        changes.add(new Change(kind, app, now));
        while (changes.size() > 16) changes.remove(0);
    }

    public synchronized DesktopAwarenessSnapshot snapshot(DesktopAwarenessPolicy.State policy, long now) {
        if (policy.version() < version) return DesktopAwarenessSnapshot.empty(version, Status.UNAVAILABLE);
        if (version != policy.version()) reset(policy);
        changes.removeIf(change -> now - change.observedNanos() > 600_000_000_000L);
        return new DesktopAwarenessSnapshot(sequence, version,
                new DesktopPresenceContext(DesktopPresenceContext.Phase.GAME, null, true), foreground,
                previousForeground, policy.enabled() ? Status.UNAVAILABLE : Status.DISABLED, null, processes, changes);
    }
}
