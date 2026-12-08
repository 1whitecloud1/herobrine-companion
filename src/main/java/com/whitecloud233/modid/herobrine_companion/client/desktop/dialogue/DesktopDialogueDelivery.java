package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

/** A cancellable presentation ticket. Completion text must be the text actually placed on screen. */
public final class DesktopDialogueDelivery {
    private final String text;
    private final BooleanSupplier valid;
    private final boolean requested;
    private final CompletableFuture<String> result = new CompletableFuture<>();
    private final boolean duringDrag;
    public DesktopDialogueDelivery(String text, boolean requested, BooleanSupplier valid) {
        this(text, requested, false, valid);
    }
    public DesktopDialogueDelivery(String text, boolean requested, boolean duringDrag, BooleanSupplier valid) {
        this.text = text; this.requested = requested; this.duringDrag = duringDrag; this.valid = valid;
    }
    boolean duringDrag() { return duringDrag; }
    public String text() { return text; }
    public boolean requested() { return requested; }
    public boolean valid() { return !result.isDone() && valid.getAsBoolean(); }
    public CompletableFuture<String> result() { return result; }
    public String complete(String displayed) {
        String accepted = valid() && displayed != null ? displayed : "";
        return result.complete(accepted) ? accepted : "";
    }
    public void discard() { result.complete(""); }
}
