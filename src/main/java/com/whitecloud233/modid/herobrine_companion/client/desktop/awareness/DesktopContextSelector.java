package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import java.util.List;
import java.util.Locale;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot.*;

public final class DesktopContextSelector {
    public record Selection(DesktopAwarenessSnapshot snapshot, List<Group> groups, boolean processDetails,
                            boolean truncated, int maxBytes) {
        public Selection { groups = List.copyOf(groups); }
    }

    private DesktopContextSelector() { }

    public static Selection select(DesktopAwarenessSnapshot snapshot, String question) {
        String text = question == null ? "" : question.toLowerCase(Locale.ROOT);
        boolean details = text.contains("进程") || text.matches("(?s).*\\b(?:process(?:es)?|pids?)\\b.*") || text.contains(".exe");
        var ordered = snapshot.processes().groups().stream().sorted(java.util.Comparator
                .comparingInt((Group group) -> priority(group, snapshot, text))
                .thenComparing(group -> group.app().id())).toList();
        int limit = details ? 64 : 12;
        var selected = ordered.stream().limit(limit).toList();
        return new Selection(snapshot, selected, details,
                snapshot.processes().truncated() || ordered.size() > selected.size(), details ? 7200 : 3600);
    }

    private static int priority(Group group, DesktopAwarenessSnapshot snapshot, String text) {
        App app = group.app();
        if (!app.name().isBlank() && text.contains(app.name().toLowerCase(Locale.ROOT))
                || !app.executable().isBlank() && text.contains(app.executable())) return 0;
        if (app.equals(snapshot.foregroundNow().app()) || app.equals(snapshot.lastNonCompanionForeground().app())
                || app.equals(snapshot.supportingApp())) return 1;
        if (app.id().equals("minecraft")) return 2;
        return group.windowState() == WindowState.VISIBLE ? 3 : group.windowState() == WindowState.MINIMIZED ? 4 : 5;
    }
}
