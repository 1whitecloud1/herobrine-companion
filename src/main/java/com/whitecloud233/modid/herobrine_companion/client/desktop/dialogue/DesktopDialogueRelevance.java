package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot.*;

public final class DesktopDialogueRelevance {
    private DesktopDialogueRelevance() { }

    public static boolean test(DesktopDialogueEvent event, DesktopAwarenessSnapshot snapshot, DesktopScene scene,
                               DesktopAwarenessPolicy.State policy, long now) {
        if (!event.fresh(now) || snapshot == null || snapshot.presence().phase() != DesktopPresenceContext.Phase.AWAY
                || !snapshot.presence().gameRunning()) return false;
        var body = snapshot.presence().body();
        if (event.location() != null && !event.location().matches(body, scene, now)) return false;
        if (event.kind() == DesktopDialogueEvent.Kind.SEATED || event.kind() == DesktopDialogueEvent.Kind.NAME_PLACE)
            return body.pose() == DesktopPresenceContext.Pose.SEATED && body.supportingWindow() != null;
        if (event.kind() == DesktopDialogueEvent.Kind.WINDOWS) return scene != null && !scene.windows().isEmpty();
        if (!event.kind().application()) return true;
        if (!policy.enabled() || snapshot.policyVersion() != policy.version()
                || event.policyVersion() >= 0 && event.policyVersion() != policy.version()
                || policy.excludes(new App(event.appId(), event.appName(), event.appId(), true))) return false;
        if (event.kind() == DesktopDialogueEvent.Kind.APP_EXIT) {
            var processes = snapshot.processes();
            return processes.status() == Status.OBSERVED && !processes.truncated() && age(processes.observedNanos(), now, 10 * SECOND)
                    && processes.groups().stream().noneMatch(g -> g.app().id().equals(event.appId()))
                    && snapshot.changes().stream().anyMatch(c -> c.kind() == ChangeKind.EXITED
                    && c.app().id().equals(event.appId()) && age(c.observedNanos(), now, 30 * SECOND));
        }
        if (event.kind() == DesktopDialogueEvent.Kind.APP_SEAT)
            return body.pose() == DesktopPresenceContext.Pose.SEATED && snapshot.supportingStatus() == Status.OBSERVED
                    && snapshot.supportingApp() != null && snapshot.supportingApp().id().equals(event.appId())
                    && age(snapshot.processes().observedNanos(), now, 10 * SECOND);
        var focus = event.kind() == DesktopDialogueEvent.Kind.CHAT_OPEN
                && snapshot.foregroundNow().kind() == FocusKind.COMPANION_CHAT ? snapshot.lastNonCompanionForeground() : snapshot.foregroundNow();
        return DesktopForegroundTopic.fresh(focus, now) && focus.app().id().equals(event.appId());
    }
    private static boolean age(long sampled, long now, long max) { return sampled != Long.MIN_VALUE && now >= sampled && now - sampled <= max; }
}
