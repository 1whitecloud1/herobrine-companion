package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.*;
import java.util.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy.Companionship.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;

final class DesktopDialogueSceneChecks {
    private static int checks;
    private static final App BROWSER = new App("chrome.exe", "Chrome", "chrome.exe", true);
    private static final App EDITOR = new App("idea64.exe", "IDEA", "idea64.exe", true);
    private static final DesktopScene.WindowId WINDOW = new DesktopScene.WindowId(3, 4);
    private static final DesktopScene SCENE = new DesktopScene(List.of(new DesktopScene.Window(WINDOW, 0, 100, 500, 500, true)),
            List.of(new DesktopMotion.Area(0, 0, 1000, 1000)));

    static int run() { applications(); relevant(); places(); return checks; }

    private static void applications() {
        check(DesktopForegroundTopic.category(EDITOR) == APP_EDITOR && DesktopForegroundTopic.category(BROWSER) == APP_BROWSER,
                "Known metadata selects editor and browser topics");
        check(DesktopForegroundTopic.category(new App("krita.exe", "Krita", "krita.exe", true)) == APP_ART, "Known art tools get art topics");
        check(DesktopForegroundTopic.category(new App("unknown", "Editor", "unknown.exe", false)) == null,
                "A display name alone does not prove an application category");
        var observer = new DesktopForegroundTopic();
        List<DesktopDialogueEvent> events = new ArrayList<>();
        for (int sec = 0; sec <= 20 * 60; sec++) events.addAll(observer.observe(snapshot(sec * SECOND, BROWSER, 0), SCENE,
                sec * SECOND, true, NATURAL, ""));
        check(events.stream().filter(e -> e.kind() == APP_DWELL).count() == 1, "Twenty continuous minutes create one dwell candidate");
        check(events.stream().noneMatch(e -> e.kind() == APP_BROWSER), "First observed focus is only a baseline");
        check(observer.observe(snapshot(HOUR, EDITOR, HOUR), SCENE, HOUR, true, NATURAL, "").isEmpty(), "Sleep restarts the focus baseline");

        var supportObserver = new DesktopForegroundTopic();
        events.clear();
        for (int sec = 0; sec <= 22; sec++) events.addAll(supportObserver.observe(seated(sec * SECOND), SCENE,
                sec * SECOND, true, NATURAL, ""));
        check(events.stream().filter(e -> e.kind() == APP_SEAT).count() == 1, "A supported seat is observable even with no foreground app");
        var exit = exited(23 * SECOND, false, List.of());
        check(supportObserver.observe(exit, SCENE, 23 * SECOND, true, NATURAL, BROWSER.id()).stream().anyMatch(e -> e.kind() == APP_EXIT),
                "Complete process disappearance can close a related topic even while desktop has focus");
        var partial = new DesktopForegroundTopic();
        partial.observe(seated(0), SCENE, 0, true, NATURAL, BROWSER.id());
        check(partial.observe(exited(SECOND, true, List.of()), SCENE, SECOND, true, NATURAL, BROWSER.id()).isEmpty(),
                "A truncated process scan cannot prove application exit");
        check(DesktopForegroundTopic.opened(snapshot(SECOND, BROWSER, 0), SECOND).kind() == CHAT_OPEN,
                "A real chat opening may use fresh previous foreground metadata");
        check(DesktopForegroundTopic.opened(snapshot(SECOND, BROWSER, 0), 5 * SECOND) == null, "Chat greeting does not reuse stale app metadata");
    }

    private static void relevant() {
        var policy = new DesktopAwarenessPolicy();
        policy.update(DesktopAwarenessPolicy.Options.DEFAULT.withEnabled(true));
        var event = new DesktopDialogueEvent(APP_BROWSER, 0, BROWSER.id(), BROWSER.name(), "", null, policy.snapshot().version());
        check(DesktopDialogueRelevance.test(event, snapshot(SECOND, BROWSER, 0), SCENE, policy.snapshot(), SECOND), "Fresh app fact is eligible");
        check(!DesktopDialogueRelevance.test(event, snapshot(SECOND, EDITOR, 0), SCENE, policy.snapshot(), SECOND), "App switch invalidates an in-flight claim");
        check(!DesktopDialogueRelevance.test(event, snapshot(0, BROWSER, 0), SCENE, policy.snapshot(), 4 * SECOND), "Expired metadata cannot be delivered");
        var exit = new DesktopDialogueEvent(APP_EXIT, SECOND, BROWSER.id(), BROWSER.name(), "", null, 1);
        check(DesktopDialogueRelevance.test(exit, exited(SECOND, false, List.of()), SCENE, policy.snapshot(), SECOND), "Confirmed whole-app exit is eligible");
        var remaining = new Group(BROWSER, List.of(new DesktopAwarenessSnapshot.Process(99, 100)), WindowState.NO_VISIBLE_WINDOW, List.of());
        check(!DesktopDialogueRelevance.test(exit, exited(SECOND, false, List.of(remaining)), SCENE, policy.snapshot(), SECOND),
                "Closing a window or one process does not imply the app exited");
        policy.update(policy.snapshot().options().withExclusions(Set.of(BROWSER.id())));
        check(!DesktopDialogueRelevance.test(event, snapshot(SECOND, BROWSER, 0), SCENE, policy.snapshot(), SECOND), "Policy revocation rejects queued app speech");
        policy.update(policy.snapshot().options().withEnabled(false));
        check(DesktopDialogueRelevance.test(new DesktopDialogueEvent(MUSING, 0), snapshot(SECOND, null, 0), SCENE, policy.snapshot(), SECOND),
                "Non-application topics remain available with application awareness off");
        var base = snapshot(SECOND, null, 0);
        var game = base.withPresence(new DesktopPresenceContext(DesktopPresenceContext.Phase.GAME, null, true), SECOND);
        check(!DesktopDialogueRelevance.test(new DesktopDialogueEvent(MUSING, 0), game, SCENE, policy.snapshot(), SECOND), "Game return revokes desktop facts");
    }

    private static void places() {
        var location = DesktopDialogueLocation.capture(seated(0).presence().body(), SCENE, 0);
        check(location != null && location.matches(seated(SECOND).presence().body(), SCENE, SECOND), "Same support and geometry identify the visit-local place");
        var reused = new DesktopScene(List.of(new DesktopScene.Window(WINDOW, 500, 100, 900, 500, true)), SCENE.displays());
        check(!location.exists(reused) && !location.matches(seated(SECOND).presence().body(), reused, SECOND),
                "Reused native handles with different geometry are not old places");
        check(DesktopDialogueLocation.capture(seated(0).presence().body(), SCENE, 4 * SECOND) == null, "Stale body cannot name a place");
        var named = new DesktopDialogueEvent(NAME_PLACE, 0).withLocation(location);
        var policy = new DesktopAwarenessPolicy();
        check(!DesktopDialogueRelevance.test(named, snapshot(SECOND, null, 0), SCENE, policy.snapshot(), SECOND),
                "Standing elsewhere invalidates a seated naming proposal");
    }

    private static DesktopAwarenessSnapshot snapshot(long now, App app, long since) {
        var body = new DesktopPresenceContext.Body(DesktopPresenceContext.Pose.STANDING, 1, 1, "right", "bottom", null, now);
        var focus = app == null ? Focus.empty(Status.OBSERVED) : new Focus(Status.OBSERVED, FocusKind.APPLICATION, app, now, since, now - since);
        return new DesktopAwarenessSnapshot(1, 1, new DesktopPresenceContext(DesktopPresenceContext.Phase.AWAY, body, true), focus,
                Focus.empty(Status.OBSERVED), Status.UNAVAILABLE, null, new Processes(Status.OBSERVED, now, false, List.of()), List.of());
    }
    private static DesktopAwarenessSnapshot seated(long now) {
        var base = snapshot(now, null, 0);
        var body = new DesktopPresenceContext.Body(DesktopPresenceContext.Pose.SEATED, 1, 1, "right", "bottom", WINDOW, now);
        return new DesktopAwarenessSnapshot(1, 1, new DesktopPresenceContext(DesktopPresenceContext.Phase.AWAY, body, true), base.foregroundNow(),
                base.lastNonCompanionForeground(), Status.OBSERVED, BROWSER, base.processes(), List.of());
    }
    private static DesktopAwarenessSnapshot exited(long now, boolean truncated, List<Group> groups) {
        var base = snapshot(now, null, 0);
        return new DesktopAwarenessSnapshot(1, 1, base.presence(), base.foregroundNow(), base.lastNonCompanionForeground(),
                Status.UNAVAILABLE, null, new Processes(Status.OBSERVED, now, truncated, groups), List.of(new Change(ChangeKind.EXITED, BROWSER, now)));
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
