package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.ArrayDeque;
import java.util.List;

/** Memory-only transcript of acknowledged presentations, owned by one bound desktop visit. */
public final class DesktopActiveTopic {
    public record Scope(String conversation, String hero, long crossing) { }
    public record Entry(String text, String topic, long shownNanos, long policyVersion, boolean application,
                        String variantId, DesktopDialogueEvent.Source source, Scope scope) {
        public Entry(String text, String topic, long shownNanos, long policyVersion, boolean application) {
            this(text, topic, shownNanos, policyVersion, application, "", DesktopDialogueEvent.Source.DESKTOP_FACT, null);
        }
    }
    private final ArrayDeque<Entry> entries = new ArrayDeque<>();
    private final Scope scope;

    public DesktopActiveTopic() { this(null); }
    public DesktopActiveTopic(Scope scope) { this.scope = scope; }

    public void displayed(String text, String topic, long now, long policyVersion, boolean application) {
        add(new Entry(text, topic, now, policyVersion, application, "", DesktopDialogueEvent.Source.DESKTOP_FACT, scope));
    }
    public void displayed(String text, DesktopDialogueSelector.Selection selection, long now, long policyVersion) {
        var event = selection.event();
        add(new Entry(text, event.topicId(), now, policyVersion, event.kind().application(), selection.key(), event.kind().source(), scope));
    }
    private void add(Entry entry) {
        if (entry.text() == null || entry.text().isBlank()) return;
        while (entries.size() >= 3) entries.removeFirst();
        entries.addLast(entry);
    }
    public List<Entry> snapshot(long now, long policyVersion) {
        entries.removeIf(e -> now < e.shownNanos() || now - e.shownNanos() >= 20 * 60_000_000_000L
                || e.application() && e.policyVersion() != policyVersion);
        return List.copyOf(entries);
    }
    public void clear() { entries.clear(); }
}
