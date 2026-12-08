package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.UUID;

public interface DesktopPetActions {
    enum SoundCue {
        CROSSING,
        KNOCK,
        RIFT,
        JOURNAL_WRITE,
        WORLD_ALERT
    }

    void chat(UUID requestId, String text);
    void cancelChat();
    void closePet();
    void failed(Throwable failure);
    default void companionSettings() { }
    default void pauseAwareness() { }
    default void resize(int size) { }
    default void toggleClickThrough(boolean enabled) { }
    default void toggleSound(boolean enabled) { }
    default void playSound(SoundCue cue) { }
    default void dialogueEvent(com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent event) { }
    default void dragCompleted(long now) { }
    default void dialogueInteraction(long now) { }
    default void dialogueChatOpened(long now) { }
    default void dialogueControl(String command) { }
}
