package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.google.gson.JsonParser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy.Companionship.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;

public final class DesktopDialogueChecks {
    private static int checks;
    private static final Random FIRST = new Random(1) { @Override public double nextDouble() { return 0; } @Override public int nextInt(int bound) { return 0; } };
    public static void main(String[] args) throws Exception {
        budgets(); silence(); selection(); delivery(); observations(); actions(); controls(); resources(Path.of(args[0]));
        spatialDialogue();
        checks += DesktopDialogueSceneChecks.run() + DesktopDialogueStoryChecks.run();
        System.out.println("DesktopDialogueChecks: " + checks + " checks passed");
    }
    static final List<DesktopDialogueEvent.Kind> CLICK_KINDS = List.of(EYE_POKE, SHOULDER_TAP, HAND_TAP, FOOT_POKE,
            POKE_ESCALATE, POKE_EVADE, KNOCK_ECHO, CUBE_POKE_SHATTER, RIFT_CLICK_CLOSE, HOLOGRAM_POKE, PEEK_CAUGHT,
            MIDDLE_CLICK_CALL, DRAG_HOLD_COMPLAINT);
    private static void spatialDialogue() {
        for (var kind : CLICK_KINDS) {
            check(!kind.ordinary && kind.source() == DesktopDialogueEvent.Source.COMPLETED_ACTION && !DesktopDialoguePrompt.variable(kind)
                    && DesktopDialogueSelector.variants(kind) == 3, "Click feedback is local, non-ordinary and has three variants: " + kind);
        }
        var selectorForDrag = new DesktopDialogueSelector();
        for (String detail : List.of("held", "drop")) {
            var event = new DesktopDialogueEvent(DRAG_HOLD_COMPLAINT, 0).withDetail(detail);
            check(selectorForDrag.select(event, 0, FIRST, false).key().endsWith(detail.equals("drop") ? ".2" : ".0"), "Drag wording matches actual height or hold");
        }
        var presenter = new DesktopDialoguePresenter();
        var normal = new DesktopDialogueDelivery("Ordinary line", false, () -> true); presenter.offer(normal);
        check(presenter.take(true, true, true) == null && normal.result().join().isEmpty(), "Dragging still blocks ordinary delivery");
        var held = new DesktopDialogueDelivery("Put me down", false, true, () -> true); presenter.offer(held);
        check(presenter.take(true, true, true) == held, "Only hold feedback can use an otherwise available slot during drag");
        presenter.offer(held);
        check(presenter.take(false, true, true) == null, "Hold feedback does not bypass focus or foreground quiet policy");
        var peek = DesktopDialogueObservations.completed(DesktopAction.GAME_WINDOW_PEEK, 0);
        var clock = DesktopDialogueObservations.completed(DesktopAction.CLOCK_GAZE, 0);
        check(peek.kind() == GAME_PEEK && GAME_PEEK.priority() == 2 && GAME_PEEK.ordinary
                && DesktopDialogueBalance.group(GAME_PEEK) == DesktopDialogueBalance.Group.DISCOVERY,
                "Completed game-window peeks enter the shared discovery quota");
        check(clock.kind() == CLOCK_GAZE && CLOCK_GAZE.ordinary && !DesktopDialoguePrompt.variable(CLOCK_GAZE),
                "Clock geometry has only local, hour-independent dialogue");
        var selector = new DesktopDialogueSelector();
        selector.delivered(selector.select(peek, 0, FIRST, false), 0);
        check(selector.select(peek, 45 * MINUTE - 1, FIRST, false) == null
                && selector.select(peek, 45 * MINUTE, FIRST, false) != null, "Game peek topic cools down for 45 minutes");
        check(!CRACK_WIPED.ordinary && !CURSOR_NUDGED.ordinary
                && DesktopDialogueObservations.completed(DesktopAction.CURSOR_NUDGE, 0) == null,
                "Physical micro-interactions route through feedback only after their effects succeed");
    }

    private static void budgets() {
        for (var mode : DesktopAwarenessPolicy.Companionship.values()) {
            var s = new DesktopCompanionshipSchedule();
            check(s.ready(0, mode, false) == (mode != QUIET), "Quiet mode blocks ordinary speech only");
            if (mode == QUIET) { check(s.feedbackReady(0), "Quiet still permits interaction feedback"); continue; }
            for (int i = 0; i < mode.hourlyLines; i++) {
                long now = i * mode.minMinutes * MINUTE;
                check(s.reserve(now, mode, false), "Global quota admits eligible line " + mode);
                check(!s.reserve(now, mode, false), "Other sources cannot reserve the same slot");
                s.delivered(now, mode, false, FIRST);
                check(!s.ready(now + mode.minMinutes * MINUTE - 1, mode, false), "Every source shares cooldown");
                s.userResponded(now + SECOND);
            }
            check(!s.ready(59 * MINUTE, mode, false), "Hourly cap applies across all sources");
            check(s.ready(HOUR + 2 * MINUTE, mode, false), "Rolling quota expires");
            for (int i = 0; i < mode.hourlyRequests; i++) check(s.request(0, mode), "AI budget admits attempt");
            s.failed(0);
            check(!s.request(0, mode), "Failure does not refund AI attempts");
            check(s.request(HOUR, mode), "AI quota expires independently");
        }
        var s = new DesktopCompanionshipSchedule();
        s.reserve(0, ACTIVE, false); s.failed(0);
        check(!s.ready(29 * SECOND, ACTIVE, false) && s.ready(30 * SECOND, ACTIVE, false), "Failed delivery releases slot with backoff");
        check(!s.ready(30 * SECOND, ACTIVE, true), "Do not open with repeated questions");
        for (int i = 0; i < 2; i++) { s.delivered((i + 1) * 3 * MINUTE, ACTIVE, false, FIRST); s.userResponded((i + 1) * 3 * MINUTE + SECOND); }
        check(s.ready(9 * MINUTE, ACTIVE, true), "One question after two statements");
        s.delivered(9 * MINUTE, ACTIVE, true, FIRST); s.userResponded(9 * MINUTE + SECOND);
        check(!s.ready(12 * MINUTE, ACTIVE, true), "No consecutive ordinary questions");
        s.feedbackDelivered(0);
        check(!s.feedbackReady(8 * SECOND - 1) && s.feedbackReady(8 * SECOND), "Touch feedback has its own eight-second cooldown");
    }
    private static void silence() {
        var s = new DesktopCompanionshipSchedule();
        s.delivered(0, ACTIVE, false, FIRST); s.advance(2 * MINUTE);
        check(!s.lowDisturbance(2 * MINUTE), "One unanswered line does not reduce frequency");
        s.delivered(3 * MINUTE, ACTIVE, false, FIRST); s.advance(5 * MINUTE);
        check(s.lowDisturbance(6 * MINUTE) && !s.ready(6 * MINUTE, ACTIVE, false), "Two unanswered lines start quiet period");
        check(s.ready(35 * MINUTE, ACTIVE, false), "Low-disturbance period lasts thirty minutes");
        s.userResponded(36 * MINUTE);
        check(!s.ready(37 * MINUTE, ACTIVE, false) && s.ready(38 * MINUTE, ACTIVE, false), "User reply resets inactivity and leaves two-minute gap");
        s.pause(40 * MINUTE, 30 * MINUTE); s.userResponded(41 * MINUTE);
        check(s.paused(69 * MINUTE), "Ordinary reply does not cancel explicit quiet request");
        s.resume(42 * MINUTE);
        check(!s.paused(42 * MINUTE), "Explicit resume cancels manual quiet");
    }
    private static void selection() {
        var selector = new DesktopDialogueSelector();
        var event = new DesktopDialogueEvent(MUSING, 0);
        var first = selector.select(event, 0, FIRST, false);
        selector.delivered(first, 0);
        check(selector.select(event, 44 * MINUTE, FIRST, false) == null, "Topic cooldown applies across variants");
        var second = selector.select(event, 45 * MINUTE, FIRST, false);
        check(second != null && !second.key().equals(first.key()), "After cooldown select unused variant");
        selector.delivered(second, 45 * MINUTE);
        for (int i = 2; i < DesktopDialogueSelector.variants(MUSING); i++) {
            var next = selector.select(event, (46 + i) * MINUTE, FIRST, true);
            check(next != null, "Remaining local variants can be requested");
            selector.delivered(next, (46 + i) * MINUTE);
        }
        check(selector.select(event, 2 * HOUR, FIRST, true) == null, "Exhausted pool remains silent");
        selector.skip("story");
        check(selector.select(new DesktopDialogueEvent(STORY, 0), 0, FIRST, false) == null, "Skip suppresses the topic for this visit");
        selector.newVisit();
        check(selector.select(new DesktopDialogueEvent(STORY, 0), 0, FIRST, false) != null, "Next visit clears topic skips");
        check(selector.select(event, 3 * HOUR, FIRST, true) == null, "Returning does not repeat used lines");
        var filtered = new DesktopDialogueSelector();
        var next = filtered.select(event, 0, FIRST, true, key -> !key.endsWith(".0"));
        check(next != null && next.key().endsWith(".1"), "A rejected or duplicate wording falls through to a fresh local variant");
        filtered.skip("musing");
        check(filtered.skipped(event), "Generic new-topic requests can respect explicit topic skips");
        var diverse = new DesktopDialogueSelector();
        var oldMemory = new DesktopDialogueEvent(SHARED_MEMORY, 0).withDetail("An explicit shared trip");
        diverse.delivered(diverse.select(oldMemory, 0, FIRST, false), 0);
        var anotherMemory = new DesktopDialogueEvent(PREFERENCE, MINUTE).withDetail("I like short stories");
        var musing = new DesktopDialogueEvent(MUSING, MINUTE);
        check(diverse.rank(List.of(anotherMemory, musing), MINUTE, FIRST).get(0) == musing,
                "Different memory tags do not crowd out every other content category");
    }
    private static void delivery() {
        var topics = new DesktopActiveTopic();
        var allowed = new AtomicBoolean(true);
        var presenter = new DesktopDialoguePresenter();
        var first = new DesktopDialogueDelivery("A story opener", false, allowed::get);
        presenter.offer(first);
        check(topics.snapshot(0, 1).isEmpty(), "Generated but unshown speech is not context");
        check(presenter.take(false, true) == null && first.result().join().isEmpty(), "Ordinary delivery cannot interrupt input");
        var second = new DesktopDialogueDelivery("A story opener", true, allowed::get); presenter.offer(second);
        var shown = presenter.take(false, true);
        check(shown == second, "Requested line may appear in opened chat");
        shown.complete("A story opener");
        topics.displayed(shown.result().join(), "story", 0, 1, false);
        check(topics.snapshot(SECOND, 1).get(0).text().equals("A story opener"), "Use acknowledged text verbatim");
        var cancelled = new DesktopDialogueDelivery("Old app", false, allowed::get); presenter.offer(cancelled); allowed.set(false);
        check(presenter.take(true, true) == null && cancelled.result().join().isEmpty(), "Revocation before presentation discards reply");
        allowed.set(true);
        var late = new DesktopDialogueDelivery("Old app", false, allowed::get); presenter.offer(late); presenter.take(true, true); allowed.set(false); late.complete("Old app");
        check(late.result().join().isEmpty(), "Revocation after handoff also rejects acknowledgement");
        allowed.set(true);
        var once = new DesktopDialogueDelivery("One receipt", false, allowed::get);
        check(once.complete("Visible text").equals("Visible text") && once.complete("Second receipt").isEmpty(),
                "A successful presentation is acknowledged only once with its visible text");
        topics.displayed("App", "app", SECOND, 1, true);
        check(topics.snapshot(2 * SECOND, 2).size() == 1, "Policy change removes app topic but keeps local story");
        for (int i = 0; i < 5; i++) topics.displayed("Line " + i, "musing", 3 * SECOND, 2, false);
        check(topics.snapshot(4 * SECOND, 2).size() == 3, "Topic memory is bounded");
        check(topics.snapshot(21 * MINUTE, 2).isEmpty(), "Twenty-minute expiry");
        var closing = new DesktopDialogueDelivery("Closing", false, () -> true); presenter.offer(closing); presenter.close();
        check(closing.result().join().isEmpty(), "Native shutdown acknowledges no presentation");
    }
    private static DesktopPresenceContext.Body body(DesktopPresenceContext.Pose pose, DesktopScene.WindowId support, long now) {
        return new DesktopPresenceContext.Body(pose, 1, 1, "right", "bottom", support, now);
    }
    private static void observations() {
        var id = new DesktopScene.WindowId(1, 2);
        var scene = new DesktopScene(List.of(new DesktopScene.Window(id, 0, 100, 500, 500, true)), List.of(new DesktopMotion.Area(0, 0, 1000, 1000)));
        var obs = new DesktopDialogueObservations();
        List<DesktopDialogueEvent> events = new ArrayList<>();
        for (int sec = 0; sec <= 200; sec++) events.addAll(obs.observe(body(DesktopPresenceContext.Pose.SEATED, id, sec * SECOND), scene,
                sec * SECOND, true, false, false, 23, 0));
        check(events.stream().filter(e -> e.kind() == SEATED).count() == 1, "Stable seat creates one milestone");
        check(events.stream().anyMatch(e -> e.kind() == MUSING), "Ambient speech works without time tracking or app awareness");
        check(events.stream().noneMatch(e -> e.kind() == NIGHT || e.kind() == CHALLENGE), "Clock and relationship gates apply");
        check(obs.observe(body(DesktopPresenceContext.Pose.STANDING, null, 201 * SECOND), scene, 201 * SECOND, true, false, false, 12, 0)
                .stream().noneMatch(e -> e.kind() == SUPPORT_LOST), "Stepping off a still-existing window is not a vanished support");
        obs.observe(body(DesktopPresenceContext.Pose.SEATED, id, 202 * SECOND), scene, 202 * SECOND, true, false, false, 12, 0);
        var empty = new DesktopScene(List.of(), scene.displays());
        check(obs.observe(body(DesktopPresenceContext.Pose.STANDING, null, 203 * SECOND), empty, 203 * SECOND, true, false, false, 12, 0)
                .stream().anyMatch(e -> e.kind() == SUPPORT_LOST), "Actually missing support may be described after settling");
        check(obs.observe(body(DesktopPresenceContext.Pose.STANDING, null, HOUR), empty, HOUR, true, true, true, 12, 100).isEmpty(), "Sleep gap does not replay time or ambient milestones");
        var timed = new DesktopDialogueObservations(); events.clear();
        for (int sec = 0; sec <= 15 * 60; sec++) events.addAll(timed.observe(body(DesktopPresenceContext.Pose.STANDING, null, sec * SECOND), empty,
                sec * SECOND, true, true, false, 12, 0));
        check(events.stream().filter(e -> e.kind() == QUARTER_HOUR).count() == 1, "Measured quarter-hour emits once");
    }
    private static void actions() {
        var director = new DesktopActionDirector(FIRST);
        var context = new DesktopBehaviorContext(true, null, false, false, false, false, false);
        director.advance(.1, DesktopPose.IDLE, context); director.headPat(100);
        director.advance(.1, DesktopPose.IDLE, context);
        check(director.consumeCompleted() == DesktopAction.NONE, "Starting a pat is not completion");
        director.advance(.1, new DesktopPose(0, 0, false, 0, 0, 0, true), context);
        check(director.consumeCompleted() == DesktopAction.NONE, "Interrupted action does not claim completion");
        var natural = new DesktopActionDirector(FIRST); natural.advance(.1, DesktopPose.IDLE, context); natural.headPat(0);
        for (int i = 0; i < 30; i++) natural.advance(.1, DesktopPose.IDLE, context);
        var complete = natural.consumeCompleted();
        check(complete == DesktopAction.PAT_GUARDED, "Completed action preserves relationship variant");
        check(DesktopDialogueObservations.completed(complete, 0).kind() == PAT_GUARDED, "Guarded gesture maps to guarded line");
        check(natural.consumeCompleted() == DesktopAction.NONE, "Completion pulse consumed once");
    }
    private static void controls() {
        check(DesktopDialogueControl.parse("安静半小时！") == DesktopDialogueControl.PAUSE, "Exact local pause phrase");
        check(DesktopDialogueControl.parse("你刚说安静半小时是什么意思") == DesktopDialogueControl.NONE, "Discussing controls does not execute them");
        check(DesktopDialogueControl.parse("tell me a short story") == DesktopDialogueControl.STORY, "Explicit story opt-in");
        var event = new DesktopDialogueEvent(DRAG, 0);
        check(event.fresh(3 * SECOND) && !event.fresh(3 * SECOND + 1), "Delayed gestures expire");
    }
    private static void resources(Path root) throws Exception {
        for (String lang : List.of("zh_cn", "en_us")) {
            var json = JsonParser.parseString(Files.readString(root.resolve("src/main/resources/assets/herobrine_companion/lang/" + lang + ".json"))).getAsJsonObject();
            for (var kind : DesktopDialogueEvent.Kind.values()) for (int i = 0; i < DesktopDialogueSelector.variants(kind); i++) {
                String key = "gui.herobrine_companion.desktop.dialogue.line." + kind.key() + "." + i;
                check(json.has(key) && !json.get(key).getAsString().isBlank(), "Every reachable line is localized: " + key);
            }
            for (String branch : DesktopDialogueScript.resourceKeys()) {
                String key = "gui.herobrine_companion.desktop.dialogue.script." + branch;
                check(json.has(key) && !json.get(key).getAsString().isBlank(), "Every script branch is localized: " + key);
            }
            for (var category : DesktopDialoguePreferences.Category.values()) check(json.has("gui.herobrine_companion.desktop.dialogue.topic."
                    + category.name().toLowerCase(Locale.ROOT)), "Topic setting is localized: " + category);
            for (var control : DesktopDialogueControl.values()) if (control != DesktopDialogueControl.NONE) check(json.has(
                    "gui.herobrine_companion.desktop.dialogue.control." + control.name().toLowerCase(Locale.ROOT)), "Control acknowledgement is localized: " + control);
        }
        try (var files = Files.list(root.resolve("src/main/java/com/whitecloud233/modid/herobrine_companion/client/desktop/dialogue"))) {
            for (Path file : files.toList()) {
                String source = Files.readString(file);
                check(!source.contains("net.minecraft.") && !source.contains("com.sun.jna") && !source.contains("client.service.")
                        && !source.contains("HttpClient"), "Dialogue rules stay independent of platform, game and AI: " + file.getFileName());
            }
        }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
