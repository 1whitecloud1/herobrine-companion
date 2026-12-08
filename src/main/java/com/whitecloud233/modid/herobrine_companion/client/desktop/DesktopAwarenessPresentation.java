package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.*;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class DesktopAwarenessPresentation {
    private static final String PREFIX = "gui.herobrine_companion.desktop.awareness.";
    private DesktopAwarenessPresentation() { }

    public static DesktopAwarenessView describe(DesktopAwarenessSnapshot snapshot) {
        long now = System.nanoTime();
        boolean enabled = snapshot.processes().status() != DesktopAwarenessSnapshot.Status.DISABLED;
        String detail = text("foreground", focus(snapshot.foregroundNow(), now)) + "\r\n"
                + text("previous", focus(snapshot.lastNonCompanionForeground(), now)) + "\r\n"
                + text("support", snapshot.supportingApp() == null ? text("status." + snapshot.supportingStatus().name().toLowerCase(java.util.Locale.ROOT)) : snapshot.supportingApp().name()) + "\r\n"
                + text("process_age", age(snapshot.processes().observedNanos(), now)) + "\r\n"
                + text("status." + snapshot.processes().status().name().toLowerCase(java.util.Locale.ROOT))
                + (snapshot.processes().truncated() ? " · " + text("truncated") : "") + "\r\n"
                + text("source") + "\r\n" + text("phase." + snapshot.presence().phase().name().toLowerCase(java.util.Locale.ROOT))
                + " · " + text("pose." + snapshot.presence().body().pose().name().toLowerCase(java.util.Locale.ROOT))
                + " · " + text("display", snapshot.presence().body().display(), snapshot.presence().body().displays());
        List<DesktopAwarenessView.AppDetail> apps = snapshot.processes().groups().stream()
                .sorted(java.util.Comparator.comparing(group -> group.app().name(), String.CASE_INSENSITIVE_ORDER))
                .map(group -> {
                    String name = group.app().name(), executable = group.app().executable();
                    String label = name + " · " + group.count();
                    String identity = name.equalsIgnoreCase(executable) ? label : label + "\r\n" + executable;
                    String state = text("windows." + group.windowState().name().toLowerCase(java.util.Locale.ROOT));
                    String pids = String.join(", ", group.processes().stream().map(p -> Long.toString(p.pid())).toList());
                    return new DesktopAwarenessView.AppDetail(group.app().id(), label, identity + "\r\n" + state + "\r\n\r\nPID: " + pids);
                }).toList();
        if (apps.isEmpty()) detail += "\r\n\r\n" + text("no_apps");
        return new DesktopAwarenessView(text("phase." + snapshot.presence().phase().name().toLowerCase(java.util.Locale.ROOT)),
                text(enabled ? "enabled" : "disabled"), text(enabled ? "pause" : "resume"), text("details"),
                text("back_to_chat"), text("apps"), text("overview"), detail, apps, snapshot.policyVersion());
    }

    private static String focus(DesktopAwarenessSnapshot.Focus focus, long now) {
        String label = focus.app() != null ? focus.app().name()
                : text("focus." + focus.kind().name().toLowerCase(java.util.Locale.ROOT));
        if (focus.status() == DesktopAwarenessSnapshot.Status.DISABLED) return text("status.disabled");
        return label + " · " + age(focus.observedNanos(), now);
    }

    private static String age(long observed, long now) {
        long millis = DesktopAwarenessText.ageMillis(now, observed);
        return millis < 0 ? text("unknown") : text("age", millis / 1000);
    }

    private static String text(String key, Object... args) { return Component.translatable(PREFIX + key, args).getString(); }
}
