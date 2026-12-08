package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.concurrent.CompletableFuture;

public interface DesktopPetWindow extends AutoCloseable {
    void start();
    boolean isRunning();
    DesktopPose pose();
    default int size() { return DesktopPetOptions.DEFAULT.size(); }
    void openChat();
    void updateChat(DesktopChatUpdate update);
    default void offerDialogue(com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueDelivery delivery) { delivery.discard(); }
    default boolean dialogueSuspended() { return false; }
    /** Direct requests may bypass notification quiet mode, but still require a visible desktop pet. */
    default boolean requestedDialogueSuspended() { return dialogueSuspended(); }
    default void visible(boolean value) { }
    default void placement(DesktopWindowPlacement placement) { }
    default void recoverPosition() { }
    default void notifyWorldAlert(DesktopWorldAlert alert) { }
    default void notifyJournalWritten(String message) { }
    default void notifyExternalObservationCompleted() { }
    default void syncClickThrough(boolean enabled) { }
    default void syncAllowCursorNudge(boolean enabled) { }
    default void syncSoundEnabled(boolean enabled) { }
    default void syncGameWindow(long handle, boolean fullscreen) { }
    default com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext.Body presenceBody() {
        return com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext.Body.UNKNOWN;
    }
    default com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSource.SceneInput awarenessScene() {
        return com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSource.SceneInput.EMPTY;
    }
    default void updateAwareness(com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessView view) { }
    default boolean conversationBusy() { return false; }
    default DesktopCrossingEdge returnEdge(long gameWindow) { return DesktopCrossingEdge.RIGHT; }
    CompletableFuture<Void> terminated();
    @Override void close();
}
