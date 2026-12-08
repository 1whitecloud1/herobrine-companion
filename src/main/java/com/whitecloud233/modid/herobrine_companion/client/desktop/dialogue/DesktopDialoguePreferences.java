package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.EnumSet;
import java.util.Set;

public record DesktopDialoguePreferences(Set<Category> topics, boolean speech) {
    public enum Category { DISCOVERY, CHARACTER, MEMORIES, STORIES, TIME }
    public static final DesktopDialoguePreferences DEFAULT = new DesktopDialoguePreferences(
            EnumSet.of(Category.DISCOVERY, Category.CHARACTER, Category.MEMORIES, Category.TIME), false);

    public DesktopDialoguePreferences {
        topics = topics == null ? Set.of() : Set.copyOf(topics);
    }

    public boolean allows(DesktopDialogueEvent.Kind kind) {
        return !kind.ordinary || topics.contains(kind.category());
    }

    public DesktopDialoguePreferences toggle(Category category) {
        var next = EnumSet.noneOf(Category.class);
        next.addAll(topics);
        if (!next.remove(category)) next.add(category);
        return new DesktopDialoguePreferences(next, speech);
    }

    public DesktopDialoguePreferences withSpeech(boolean enabled) {
        return new DesktopDialoguePreferences(topics, enabled);
    }
}
