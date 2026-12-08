package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import java.util.concurrent.CancellationException;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class DesktopAwarenessLease {
    private final DesktopAwarenessPolicy policy;
    private final DesktopContextSelector.Selection selection;
    private final long generation;
    private final LongSupplier currentGeneration;
    private final LongSupplier clock;
    private final boolean checkPolicy;

    public DesktopAwarenessLease(DesktopAwarenessPolicy policy, DesktopAwarenessSnapshot snapshot, String question,
                                 long generation, LongSupplier currentGeneration, LongSupplier clock) {
        this(policy, DesktopContextSelector.select(snapshot, question), generation, currentGeneration, clock);
    }

    public DesktopAwarenessLease(DesktopAwarenessPolicy policy, DesktopContextSelector.Selection selection,
                                 long generation, LongSupplier currentGeneration, LongSupplier clock) {
        this(policy, selection, generation, currentGeneration, clock, true);
    }

    public DesktopAwarenessLease(DesktopAwarenessPolicy policy, DesktopContextSelector.Selection selection,
                                 long generation, LongSupplier currentGeneration, LongSupplier clock, boolean checkPolicy) {
        this.policy = policy;
        this.selection = selection;
        this.generation = generation;
        this.currentGeneration = currentGeneration;
        this.clock = clock;
        this.checkPolicy = checkPolicy;
    }

    public DesktopPresenceContext presence() { return selection.snapshot().presence(); }
    public boolean hasObservations() { return selection.snapshot().processes().status() != DesktopAwarenessSnapshot.Status.DISABLED; }
    public String format() { checkActive(); return DesktopContextFormatter.format(selection, clock.getAsLong()); }

    public void checkActive() {
        if (currentGeneration.getAsLong() != generation) throw new CancellationException("DESKTOP_PRESENCE_CHANGED");
        if (checkPolicy) policy.withVersion(selection.snapshot().policyVersion(), () -> null);
    }

    public <T> T dispatch(Supplier<T> send) {
        if (!checkPolicy) { checkActive(); return send.get(); }
        return policy.withVersion(selection.snapshot().policyVersion(), () -> {
            checkActive();
            return send.get();
        });
    }
}
