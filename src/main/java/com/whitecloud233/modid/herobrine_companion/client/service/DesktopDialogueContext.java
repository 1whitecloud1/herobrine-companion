package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopActiveTopic;
import com.whitecloud233.modid.herobrine_companion.client.llm.LlmChatMessage;
import java.util.List;

/** Adapts acknowledged desktop speech to temporary assistant messages, never user input or storage. */
final class DesktopDialogueContext {
    private DesktopDialogueContext() { }
    static List<DesktopActiveTopic.Entry> select(List<DesktopActiveTopic.Entry> entries, long now, long policyVersion) {
        return entries.stream().filter(e -> now >= e.shownNanos() && now - e.shownNanos() < 20 * 60_000_000_000L
                && (!e.application() || e.policyVersion() == policyVersion)).toList();
    }
    static String append(List<LlmChatMessage> messages, List<DesktopActiveTopic.Entry> entries) {
        return append(messages, entries, false);
    }
    static String append(List<LlmChatMessage> messages, List<DesktopActiveTopic.Entry> entries, boolean playerReturned) {
        String cue = playerReturned ? "\n[USER RETURN]: In this desktop visit the player explicitly said they were stepping away, "
                + "and has now actively sent another message. You may briefly acknowledge the return, then address their actual message. "
                + "Do not infer where they went or what they did.\n" : "";
        if (entries.isEmpty()) return cue;
        for (var spoken : entries) messages.add(new LlmChatMessage("assistant", spoken.text()));
        return cue + "\n[RECENT DESKTOP SPEECH]: The final assistant messages were actually displayed during this desktop visit. "
                + "Use them to understand short follow-ups. They describe past speech, not fresh desktop observations.\n";
    }
}
