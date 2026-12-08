package com.whitecloud233.modid.herobrine_companion.client.desktop;

public record DesktopLabels(String title, String chat, String close, String recover,
                            String topmost, String walking, String send, String cancel,
                            String you, String thinking, String cancelled, String hint, String companionSettings,
                            String smaller, String larger, String supportReturn, String soundEffects,
                            String dialoguePause, String dialogueResume, String dialogueMore, DialogueButtons dialogueButtons,
                            String clickThrough, String trayTooltip) {
    public DesktopLabels(String title, String chat, String close, String recover, String topmost, String walking,
                         String send, String cancel, String you, String thinking, String cancelled, String hint,
                         String companionSettings, String smaller, String larger, String supportReturn, String soundEffects,
                         String dialoguePause, String dialogueResume, String dialogueMore, DialogueButtons dialogueButtons) {
        this(title, chat, close, recover, topmost, walking, send, cancel, you, thinking, cancelled, hint, companionSettings,
                smaller, larger, supportReturn, soundEffects, dialoguePause, dialogueResume, dialogueMore, dialogueButtons,
                "Click-through", "Herobrine · Desktop online");
    }

    public record DialogueButtons(String chat, String more, String quiet) {
        public static final DialogueButtons DEFAULT = new DialogueButtons("Continue", "New topic", "Quiet");
    }
    public DesktopLabels(String title, String chat, String close, String recover, String topmost, String walking,
                         String send, String cancel, String you, String thinking, String cancelled, String hint,
                         String companionSettings, String smaller, String larger, String supportReturn, String soundEffects,
                         String dialoguePause, String dialogueResume, String dialogueMore) {
        this(title, chat, close, recover, topmost, walking, send, cancel, you, thinking, cancelled, hint, companionSettings,
                smaller, larger, supportReturn, soundEffects, dialoguePause, dialogueResume, dialogueMore, DialogueButtons.DEFAULT);
    }
    public DesktopLabels(String title, String chat, String close, String recover, String topmost, String walking,
                         String send, String cancel, String you, String thinking, String cancelled, String hint,
                         String companionSettings, String smaller, String larger, String supportReturn, String soundEffects) {
        this(title, chat, close, recover, topmost, walking, send, cancel, you, thinking, cancelled, hint,
                companionSettings, smaller, larger, supportReturn, soundEffects, "Quiet for 30 minutes", "Resume auto chat", "Say something");
    }
    public DesktopLabels(String title, String chat, String close, String recover, String topmost, String walking,
                         String send, String cancel, String you, String thinking, String cancelled, String hint,
                         String companionSettings, String smaller, String larger) {
        this(title, chat, close, recover, topmost, walking, send, cancel, you, thinking, cancelled, hint,
                companionSettings, smaller, larger, "Return now to assist", "Sound effects");
    }
    public DesktopLabels(String title, String chat, String close, String recover, String topmost, String walking,
                         String send, String cancel, String you, String thinking, String cancelled, String hint, String companionSettings) {
        this(title, chat, close, recover, topmost, walking, send, cancel, you, thinking, cancelled, hint, companionSettings,
                "Smaller", "Larger");
    }
    public DesktopLabels(String title, String chat, String close, String recover, String topmost, String walking,
                         String send, String cancel, String you, String thinking, String cancelled, String hint) {
        this(title, chat, close, recover, topmost, walking, send, cancel, you, thinking, cancelled, hint, "Companion settings");
    }
}
