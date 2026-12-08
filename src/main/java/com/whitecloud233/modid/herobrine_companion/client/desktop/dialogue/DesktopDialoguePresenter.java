package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.concurrent.atomic.AtomicReference;

/** Single-slot handoff from the client to the native presentation thread. */
public final class DesktopDialoguePresenter implements AutoCloseable {
    private final AtomicReference<DesktopDialogueDelivery> pending = new AtomicReference<>();
    public void offer(DesktopDialogueDelivery delivery) {
        var previous = pending.getAndSet(delivery);
        if (previous != null) previous.discard();
    }
    public DesktopDialogueDelivery take(boolean ordinaryAllowed, boolean requestedAllowed) {
        return take(ordinaryAllowed, requestedAllowed, false);
    }
    public DesktopDialogueDelivery take(boolean ordinaryAllowed, boolean requestedAllowed, boolean dragging) {
        var delivery = pending.getAndSet(null);
        if (delivery == null) return null;
        if (!delivery.valid() || dragging && !delivery.duringDrag() || !(delivery.requested() ? requestedAllowed : ordinaryAllowed)) { delivery.discard(); return null; }
        return delivery;
    }
    @Override public void close() { var delivery = pending.getAndSet(null); if (delivery != null) delivery.discard(); }
}
