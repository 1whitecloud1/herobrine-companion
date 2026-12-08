package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy.Companionship.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueDiagnostics.Reason.*;

final class DesktopDialogueDiagnosticsChecks {
    private static int checks;
    private static final Random FIRST = new Random(1) {
        @Override public double nextDouble() { return 0; }
        @Override public int nextInt(int bound) { return 0; }
    };

    static int run(Path root) throws Exception {
        counters(); schedule(); candidates(); receipts(); architecture(root);
        return checks;
    }

    private static void counters() throws Exception {
        var diagnostics = new DesktopDialogueDiagnostics();
        var schedule = new DesktopCompanionshipSchedule();
        diagnostics.record(APP_EDITOR, CANDIDATE);
        check(!diagnostics.snapshot(schedule.snapshot(0, ACTIVE)).enabled() && diagnostics.snapshot(null).counts().isEmpty(), "Diagnostics start disabled");
        diagnostics.enable(true);
        for (int i = 0; i < 100_000; i++) diagnostics.record(APP_EDITOR, CANDIDATE);
        var first = diagnostics.snapshot(schedule.snapshot(0, ACTIVE));
        check(first.counts().size() == 1 && count(diagnostics, APP_EDITOR, CANDIDATE) == 100_000, "Repeated app events aggregate without retaining a timeline");
        diagnostics.record(PAT, DISPLAYED);
        check(first.counts().size() == 1, "Snapshots are immutable copies");
        try { first.counts().clear(); throw new AssertionError("Mutable diagnostic snapshot"); } catch (UnsupportedOperationException expected) { checks++; }
        diagnostics.enable(false);
        check(diagnostics.snapshot(null).counts().isEmpty(), "Disabling erases collected counters");
        diagnostics.enable(true);
        var threads = new java.util.ArrayList<Thread>();
        for (int i = 0; i < 4; i++) {
            var thread = new Thread(() -> { for (int j = 0; j < 2_000; j++) diagnostics.record(MUSING, AI_REQUEST); });
            threads.add(thread); thread.start();
        }
        for (var thread : threads) thread.join();
        check(count(diagnostics, MUSING, AI_REQUEST) == 8_000, "Native/client/request threads do not lose counters");
        diagnostics.clear();
        check(diagnostics.snapshot(null).enabled() && diagnostics.snapshot(null).counts().isEmpty(), "Clear preserves only the opt-in state");
        for (var kind : DesktopDialogueEvent.Kind.values()) for (var reason : DesktopDialogueDiagnostics.Reason.values()) diagnostics.record(kind, reason);
        check(diagnostics.snapshot(null).counts().size() == DesktopDialogueEvent.Kind.values().length * DesktopDialogueDiagnostics.Reason.values().length,
                "Maximum diagnostic cardinality is bounded by fixed enums");
        for (var method : DesktopDialogueDiagnostics.class.getDeclaredMethods()) if (Modifier.isPublic(method.getModifiers()))
            for (var parameter : method.getParameterTypes()) check(parameter != String.class && parameter != DesktopDialogueEvent.class,
                    "Public counter APIs cannot accept conversation text, application identity or event objects");
        for (var component : DesktopDialogueDiagnostics.Counter.class.getRecordComponents()) check(component.getType().isEnum(), "Counter keys contain fixed enums only");
    }

    private static void schedule() {
        var s = new DesktopCompanionshipSchedule();
        check(s.suppression(0, QUIET, false) == DesktopCompanionshipSchedule.Suppression.QUIET_MODE, "Quiet mode has an explicit reason");
        check(s.suppression(0, ACTIVE, true) == DesktopCompanionshipSchedule.Suppression.QUESTION_LIMIT, "Question share has an explicit reason");
        s.pause(0, 30 * MINUTE);
        check(s.suppression(0, ACTIVE, false) == DesktopCompanionshipSchedule.Suppression.MANUAL_PAUSE, "Manual quiet has an explicit reason");
        var budget = s.snapshot(SECOND, ACTIVE);
        check(budget.pauseSeconds() == 1799 && budget.lines() == 0 && budget.requestLimit() == 6, "Snapshot contains remaining relative time and real limits");
        s.resume(SECOND);
        check(s.suppression(SECOND, ACTIVE, false) == DesktopCompanionshipSchedule.Suppression.RECENT_CHAT, "Chat quiet is not confused with mode interval");
        check(!s.deliveryAllowed(MINUTE, ACTIVE, false), "A pending receipt cannot bypass the post-chat gap");
        s.reserve(3 * MINUTE, ACTIVE, false);
        check(s.suppression(3 * MINUTE, ACTIVE, false) == DesktopCompanionshipSchedule.Suppression.PENDING, "Shared reservation is visible");
        s.request(3 * MINUTE, ACTIVE);
        budget = s.snapshot(3 * MINUTE, ACTIVE);
        check(budget.reserved() && budget.lines() == 0 && budget.requests() == 1, "An outgoing AI request is separate from an unconfirmed display");
        s.failed(3 * MINUTE);
        budget = s.snapshot(3 * MINUTE, ACTIVE);
        check(!budget.reserved() && budget.requests() == 1 && budget.lines() == 0 && budget.cooldownSeconds() == 30,
                "Failure preserves actual AI charges and applies bounded retry backoff");
        check(s.suppression(3 * MINUTE, ACTIVE, false) == DesktopCompanionshipSchedule.Suppression.INTERVAL, "Backoff has an interval reason");
        check(s.snapshot(HOUR + 3 * MINUTE, ACTIVE).requests() == 0, "Snapshots expire the rolling request window");
        var quiet = new DesktopCompanionshipSchedule();
        quiet.delivered(0, ACTIVE, false, FIRST); quiet.advance(2 * MINUTE);
        quiet.delivered(3 * MINUTE, ACTIVE, false, FIRST); quiet.advance(5 * MINUTE);
        check(quiet.suppression(5 * MINUTE, ACTIVE, false) == DesktopCompanionshipSchedule.Suppression.LOW_DISTURBANCE
                && quiet.snapshot(5 * MINUTE, ACTIVE).lowDisturbanceSeconds() == 1800, "No-response quiet is distinguished from manual quiet");
        for (var reason : DesktopCompanionshipSchedule.Suppression.values()) if (reason != DesktopCompanionshipSchedule.Suppression.NONE)
            check(DesktopDialogueDiagnostics.reason(reason).name().equals(reason.name()), "All schedule suppression reasons have fixed diagnostic codes");
        for (var reason : DesktopDialogueSelector.Suppression.values()) if (reason != DesktopDialogueSelector.Suppression.NONE)
            check(DesktopDialogueDiagnostics.reason(reason).name().equals(reason.name()), "All selector suppression reasons have fixed diagnostic codes");
    }

    private static void candidates() {
        var s = new DesktopCompanionshipSchedule();
        var selector = new DesktopDialogueSelector();
        var diagnostics = new DesktopDialogueDiagnostics(); diagnostics.enable(true);
        var candidates = new DesktopDialogueCandidates(s, selector, diagnostics);
        candidates.offer(new DesktopDialogueEvent(DRAG, 0));
        candidates.offer(new DesktopDialogueEvent(PAT, 0));
        candidates.offer(new DesktopDialogueEvent(PAT_SHY, 0));
        check(count(diagnostics, DRAG, COALESCED) == 1 && count(diagnostics, PAT, COALESCED) == 1, "Repeated gestures collapse to the latest feedback");
        var selected = choose(candidates, 0);
        check(selected.event().kind() == PAT_SHY && !s.snapshot(0, ACTIVE).reserved(), "Feedback is selected without consuming ordinary quota");
        check(choose(candidates, 0) == null, "Selection consumes the entire candidate batch");
        candidates.offer(new DesktopDialogueEvent(MUSING, 0));
        check(choose(candidates, MINUTE) == null && count(diagnostics, MUSING, EXPIRED) == 1, "Expired ordinary events are counted and discarded");
        candidates.offer(new DesktopDialogueEvent(MUSING, MINUTE));
        candidates.discard(SUSPENDED);
        check(choose(candidates, MINUTE) == null && count(diagnostics, MUSING, SUSPENDED) == 1, "Suppression never queues a recovery burst");
        candidates.offer(new DesktopDialogueEvent(MUSING, MINUTE));
        check(candidates.select(MINUTE, QUIET, FIRST, kind -> true, event -> true, (event, key) -> true) == null
                && count(diagnostics, MUSING, QUIET_MODE) == 1, "Queue reports ordinary quiet mode");
        candidates.offer(new DesktopDialogueEvent(MUSING, MINUTE));
        check(candidates.select(MINUTE, ACTIVE, FIRST, kind -> false, event -> true, (event, key) -> true) == null
                && count(diagnostics, MUSING, TOPIC_DISABLED) == 1, "Disabled topics do not enter balance selection");
        candidates.offer(new DesktopDialogueEvent(APP_EDITOR, MINUTE, "sensitive.exe", "Private Application").withDetail("private text"));
        check(candidates.select(MINUTE, ACTIVE, FIRST, kind -> true, event -> false, (event, key) -> true) == null
                && count(diagnostics, APP_EDITOR, FACT_CHANGED) == 1, "Revoked application facts are discarded");
        check(!diagnostics.snapshot(null).toString().contains("sensitive") && !diagnostics.snapshot(null).toString().contains("private"), "Actual event text and app identifiers cannot enter snapshots");
        candidates.offer(new DesktopDialogueEvent(MUSING, MINUTE));
        check(candidates.select(MINUTE, ACTIVE, FIRST, kind -> true, event -> true, (event, key) -> false) == null
                && count(diagnostics, MUSING, NO_VARIANT) == 1, "Rejected text does not consume display budget");
        candidates.offer(new DesktopDialogueEvent(MUSING, MINUTE));
        selected = choose(candidates, MINUTE);
        check(selected != null && s.snapshot(MINUTE, ACTIVE).reserved() && s.snapshot(MINUTE, ACTIVE).lines() == 0,
                "Selected ordinary content reserves once, not a successful display");
        s.abandon();
        selector.skip("musing");
        candidates.offer(new DesktopDialogueEvent(MUSING, MINUTE));
        check(choose(candidates, MINUTE) == null && count(diagnostics, MUSING, SKIPPED) == 1, "Explicit topic skip is diagnosed");

        var full = new DesktopDialogueCandidates(new DesktopCompanionshipSchedule(), new DesktopDialogueSelector(), diagnostics);
        full.offer(new DesktopDialogueEvent(ARRIVAL, 0));
        full.offer(new DesktopDialogueEvent(SHARED_MEMORY, 0));
        for (var kind : List.of(MUSING, CURIOSITY, CHALLENGE, PERSPECTIVE, POSSIBILITIES, WORDPLAY, STORY, WINDOWS, PERIODIC)) full.offer(new DesktopDialogueEvent(kind, 0));
        var kept = choose(full, 0);
        check(kept != null && kept.event().kind() == ARRIVAL, "Ambient traffic cannot evict crossing feedback from the eight-slot queue");
        long overflow = diagnostics.snapshot(null).counts().entrySet().stream().filter(entry -> entry.getKey().reason() == QUEUE_FULL).mapToLong(java.util.Map.Entry::getValue).sum();
        check(overflow == 3, "Exactly three candidates overflow an eleven-event batch");
    }

    private static void receipts() {
        var now = new AtomicLong();
        var s = new DesktopCompanionshipSchedule();
        var selector = new DesktopDialogueSelector();
        var diagnostics = new DesktopDialogueDiagnostics(); diagnostics.enable(true);
        var candidates = new DesktopDialogueCandidates(s, selector, diagnostics);
        var topics = new DesktopActiveTopic();
        candidates.offer(new DesktopDialogueEvent(PERSPECTIVE, 0));
        var selection = choose(candidates, 0);
        var delivery = new DesktopDialogueDelivery("A map leaves room for another turn.", false,
                () -> selection.event().fresh(now.get()) && s.deliveryAllowed(now.get(), ACTIVE, false));
        check(s.snapshot(0, ACTIVE).lines() == 0 && topics.snapshot(0, 0).isEmpty(), "Preparing text has no successful-display side effects");
        var shown = delivery.complete(delivery.text());
        if (!shown.isBlank()) {
            s.delivered(now.get(), ACTIVE, false, FIRST); selector.delivered(selection, now.get());
            diagnostics.record(selection.event().kind(), DISPLAYED); topics.displayed(shown, selection, now.get(), 0);
        }
        check(s.snapshot(0, ACTIVE).lines() == 1 && count(diagnostics, PERSPECTIVE, DISPLAYED) == 1
                && topics.snapshot(0, 0).get(0).text().equals(shown), "One successful receipt commits quota, diagnostics and exact context together");
        check(delivery.complete("duplicate").isEmpty(), "Duplicate native receipt has no second commit");
        now.set(4 * MINUTE); s.userResponded(now.get());
        candidates.offer(new DesktopDialogueEvent(WORDPLAY, now.get()));
        check(choose(candidates, now.get()) == null, "Post-chat hold is applied at candidate admission");
        now.set(7 * MINUTE); candidates.offer(new DesktopDialogueEvent(WORDPLAY, now.get()));
        var next = choose(candidates, now.get());
        var late = new DesktopDialogueDelivery("Unused text", false, () -> next.event().fresh(now.get()) && s.deliveryAllowed(now.get(), ACTIVE, false));
        s.pause(now.get(), 30 * MINUTE);
        check(late.complete("Unused text").isEmpty(), "A manual pause between selection and native receipt prevents commit");
        s.failed(now.get());
        check(s.snapshot(now.get(), ACTIVE).lines() == 1, "Unshown text never spends ordinary quota");
    }

    private static void architecture(Path root) throws Exception {
        var base = root.resolve("src/main/java/com/whitecloud233/modid/herobrine_companion/client/desktop");
        for (String name : List.of("DesktopDialogueDiagnostics", "DesktopDialogueBalance", "DesktopDialogueCandidates")) {
            String source = Files.readString(base.resolve("dialogue/" + name + ".java"));
            for (String forbidden : List.of("net.minecraft.", "com.sun.jna", "HttpClient", "Files.", "Logger", "System.nanoTime", "ConversationStore"))
                check(!source.contains(forbidden), "Pure dialogue logic has no platform, clock, storage or model dependency: " + name + " / " + forbidden);
        }
        String commands = Files.readString(base.resolve("DesktopDialogueDebugCommands.java"));
        check(!commands.contains("sendChat") && !commands.contains("sendToServer") && !commands.contains("Files.") && !commands.contains("LogUtils"),
                "Debug commands neither send reports to the server nor persist them directly");
        String coordinator = Files.readString(base.resolve("DesktopCompanionship.java"));
        check(coordinator.contains("events.select(") && !coordinator.contains("events.removeIf"), "Coordinator delegates bounded admission");
        check(coordinator.contains("diagnostics.enable(false)") && coordinator.contains("policyListener.close()"), "Closing clears diagnostics with the session listener");
        String settings = Files.readString(base.resolve("DesktopDialogueSettings.java"));
        check(!settings.contains("Diagnostics") && !settings.contains("DesktopDialogueEvent"), "Preferences persistence never includes diagnostic or observation history");
    }

    private static DesktopDialogueSelector.Selection choose(DesktopDialogueCandidates candidates, long now) {
        return candidates.select(now, ACTIVE, FIRST, kind -> true, event -> true, (event, key) -> true);
    }
    private static long count(DesktopDialogueDiagnostics diagnostics, DesktopDialogueEvent.Kind kind, DesktopDialogueDiagnostics.Reason reason) {
        return diagnostics.snapshot(null).counts().getOrDefault(new DesktopDialogueDiagnostics.Counter(kind, reason), 0L);
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
