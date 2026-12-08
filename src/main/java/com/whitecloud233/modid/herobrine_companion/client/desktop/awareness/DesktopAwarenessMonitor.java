package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public final class DesktopAwarenessMonitor implements AutoCloseable {
    private final DesktopAwarenessPolicy policy;
    private final DesktopAwarenessSource source;
    private final Supplier<DesktopAwarenessSource.SceneInput> scene;
    private final DesktopAwarenessTracker tracker = new DesktopAwarenessTracker();
    private final ScheduledExecutorService worker;
    private final AutoCloseable subscription;
    private volatile boolean closed;
    private volatile long nextProcesses;
    private volatile boolean fullscreen = true;

    public DesktopAwarenessMonitor(DesktopAwarenessPolicy policy, DesktopAwarenessSource source,
                                    Supplier<DesktopAwarenessSource.SceneInput> scene) {
        this.policy = policy;
        this.source = source;
        this.scene = scene;
        tracker.reset(policy.snapshot());
        subscription = policy.onChange(() -> { tracker.reset(policy.snapshot()); nextProcesses = 0; fullscreen = true; });
        worker = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "Herobrine desktop awareness");
            thread.setDaemon(true);
            return thread;
        });
        worker.scheduleWithFixedDelay(this::poll, 0, 500, TimeUnit.MILLISECONDS);
    }

    private void poll() {
        var state = policy.snapshot();
        if (closed || !state.enabled()) return;
        long now = System.nanoTime();
        try {
            var input = scene.get();
            if (input.geometry() == null) return;
            if (now >= nextProcesses) {
                nextProcesses = now + 2_000_000_000L;
                var sample = source.processes(input, () -> !closed && policy.snapshot().version() == state.version());
                if (closed || policy.snapshot().version() != state.version()) return;
                policy.withVersion(state.version(), () -> {
                    if (!closed) tracker.acceptProcesses(sample, source.ownPid(), state);
                    return null;
                });
            }
            var focus = source.focus(scene.get());
            if (closed || policy.snapshot().version() != state.version()) return;
            policy.withVersion(state.version(), () -> {
                if (!closed) {
                    fullscreen = focus.fullscreen();
                    tracker.acceptFocus(focus, state);
                }
                return null;
            });
        } catch (java.util.concurrent.CancellationException ignored) {
        } catch (RuntimeException | LinkageError unavailable) {
            try {
                policy.withVersion(state.version(), () -> { if (!closed) tracker.reset(state); return null; });
            } catch (java.util.concurrent.CancellationException ignored) { }
            fullscreen = true;
        }
    }

    public boolean fullscreen() { return fullscreen; }
    public DesktopAwarenessSnapshot snapshot(long now) {
        var state = policy.snapshot();
        return closed ? DesktopAwarenessSnapshot.empty(state.version(), DesktopAwarenessSnapshot.Status.DISABLED)
                : tracker.snapshot(state, now);
    }

    @Override public void close() {
        closed = true;
        worker.shutdownNow();
        try { subscription.close(); } catch (Exception ignored) { }
        tracker.reset(new DesktopAwarenessPolicy.State(policy.snapshot().version(), DesktopAwarenessPolicy.Options.DEFAULT));
    }
}
