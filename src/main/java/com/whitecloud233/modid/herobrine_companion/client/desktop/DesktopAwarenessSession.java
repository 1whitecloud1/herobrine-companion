package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.*;

import java.util.function.Supplier;

public final class DesktopAwarenessSession implements AutoCloseable {
    private final DesktopAwarenessPolicy policy;
    private final DesktopAwarenessMonitor monitor;
    private final Supplier<DesktopPresenceContext.Body> body;
    private volatile DesktopPresenceContext.Phase phase = DesktopPresenceContext.Phase.PREPARING;
    private volatile long generation;
    private volatile boolean closed;

    public DesktopAwarenessSession(DesktopAwarenessPolicy policy, DesktopAwarenessSource source, DesktopPetWindow window) {
        this.policy = policy;
        this.body = window::presenceBody;
        this.monitor = new DesktopAwarenessMonitor(policy, source, window::awarenessScene);
    }

    public void phase(DesktopTravelSession.Phase value) {
        DesktopPresenceContext.Phase next = DesktopPresenceContext.Phase.valueOf(value.name());
        if (phase != next) { phase = next; generation++; }
    }

    public DesktopAwarenessSnapshot snapshot() {
        long now = System.nanoTime();
        return monitor.snapshot(now).withPresence(new DesktopPresenceContext(phase, body.get(), !closed), now);
    }

    public DesktopAwarenessLease capture(String question, boolean includeApplications) {
        var snapshot = includeApplications ? snapshot() : DesktopAwarenessSnapshot.empty(policy.snapshot().version(),
                DesktopAwarenessSnapshot.Status.DISABLED).withPresence(new DesktopPresenceContext(phase, body.get(), !closed), System.nanoTime());
        return new DesktopAwarenessLease(policy, DesktopContextSelector.select(snapshot, question), generation,
                () -> generation, System::nanoTime, includeApplications);
    }

    public boolean fullscreen() { return monitor.fullscreen(); }

    @Override public void close() {
        closed = true;
        phase = DesktopPresenceContext.Phase.UNAVAILABLE;
        generation++;
        monitor.close();
    }
}
