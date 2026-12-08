package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy.Companionship;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext.Pose;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;

/** Only fresh, continuous metadata observations can create application topics. */
public final class DesktopForegroundTopic {
    private String seen = "", candidate = "", seatedApp = "";
    private long version = -1, lastTick = Long.MIN_VALUE, continuousSince, seatedSince, lastExit = Long.MIN_VALUE;
    private boolean dwellOffered, seatOffered;

    public DesktopDialogueEvent poll(DesktopAwarenessSnapshot snapshot, long now, boolean enabled, Companionship mode) {
        return observe(snapshot, null, now, enabled, mode, "").stream().findFirst().orElse(null);
    }

    public List<DesktopDialogueEvent> observe(DesktopAwarenessSnapshot snapshot, DesktopScene scene, long now,
                                              boolean enabled, Companionship mode, String relatedApp) {
        List<DesktopDialogueEvent> events = new ArrayList<>();
        boolean reset = version != snapshot.policyVersion() || lastTick == Long.MIN_VALUE || now < lastTick || now - lastTick > 5 * SECOND;
        version = snapshot.policyVersion();
        lastTick = now;
        var focus = snapshot.foregroundNow();
        boolean observed = enabled && fresh(focus, now);
        String key = observed ? focus.app().id() + ":" + focus.sinceNanos() : "";
        if (reset || !enabled) {
            seen = key; candidate = ""; continuousSince = now; dwellOffered = false;
            seatedApp = ""; seatOffered = false;
            return events;
        }
        if (!observed) {
            seen = candidate = ""; continuousSince = now; dwellOffered = false;
        } else if (!key.equals(seen)) {
            candidate = seen.isEmpty() ? "" : key;
            seen = key; continuousSince = now; dwellOffered = false;
        }
        long dwell = (mode == Companionship.OCCASIONAL ? 5 : 15) * SECOND;
        if (observed && !candidate.isEmpty() && focus.dwellNanos() >= dwell) {
            candidate = "";
            var kind = category(focus.app());
            if (kind != null) events.add(appEvent(kind, focus.app(), now, version));
        }
        if (observed && !dwellOffered && now - continuousSince >= 20 * MINUTE) {
            dwellOffered = true;
            events.add(appEvent(APP_DWELL, focus.app(), now, version));
        }
        var body = snapshot.presence().body();
        var support = snapshot.supportingApp();
        var location = DesktopDialogueLocation.capture(body, scene, now);
        String seatKey = body.pose() == Pose.SEATED && location != null && snapshot.supportingStatus() == Status.OBSERVED
                && support != null && body.supportingWindow() != null ? support.id() + ":" + location : "";
        if (!seatKey.equals(seatedApp)) { seatedApp = seatKey; seatedSince = now; seatOffered = false; }
        if (!seatedApp.isEmpty() && !seatOffered && now - seatedSince >= 20 * SECOND) {
            seatOffered = true;
            events.add(appEvent(APP_SEAT, support, now, version).withLocation(location));
        }
        var processes = snapshot.processes();
        if (!relatedApp.isEmpty() && processes.status() == Status.OBSERVED && !processes.truncated()
                && age(processes.observedNanos(), now, 10 * SECOND)) {
            for (var change : snapshot.changes()) {
                if (change.kind() == ChangeKind.EXITED && change.app().id().equals(relatedApp)
                        && age(change.observedNanos(), now, 30 * SECOND) && change.observedNanos() > lastExit
                        && processes.groups().stream().noneMatch(g -> g.app().id().equals(relatedApp))) {
                    lastExit = change.observedNanos();
                    events.add(appEvent(APP_EXIT, change.app(), now, version));
                }
            }
        }
        return events;
    }

    public static DesktopDialogueEvent opened(DesktopAwarenessSnapshot snapshot, long now) {
        if (snapshot == null) return null;
        var focus = snapshot.foregroundNow();
        if (!fresh(focus, now)) focus = snapshot.lastNonCompanionForeground();
        return fresh(focus, now) && focus.app().recognized() ? appEvent(CHAT_OPEN, focus.app(), now, snapshot.policyVersion()) : null;
    }

    public static DesktopDialogueEvent.Kind category(App app) {
        if (app == null || !app.recognized()) return null;
        String executable = app.executable().toLowerCase(java.util.Locale.ROOT);
        if (Set.of("idea64.exe", "code.exe", "devenv.exe", "pycharm64.exe", "rider64.exe").contains(executable)) return APP_EDITOR;
        if (Set.of("chrome.exe", "msedge.exe", "firefox.exe", "brave.exe").contains(executable)) return APP_BROWSER;
        if (Set.of("krita.exe", "photoshop.exe", "mspaint.exe", "gimp-2.10.exe", "gimp-3.exe", "inkscape.exe").contains(executable)) return APP_ART;
        return null;
    }

    public static boolean fresh(Focus focus, long now) {
        return focus.app() != null && focus.kind() == FocusKind.APPLICATION && focus.status() == Status.OBSERVED
                && age(focus.observedNanos(), now, 3 * SECOND);
    }
    private static boolean age(long sampled, long now, long max) { return sampled != Long.MIN_VALUE && now >= sampled && now - sampled <= max; }
    private static DesktopDialogueEvent appEvent(DesktopDialogueEvent.Kind kind, App app, long now, long version) {
        return new DesktopDialogueEvent(kind, now, app.id(), app.name(), "", null, version);
    }
}
