package com.whitecloud233.modid.herobrine_companion.client.service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public final class DesktopConversationChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        queue();
        proactiveContext();
        generatedText();
        storage();
        System.out.println("DesktopConversationChecks: " + checks + " checks passed");
    }

    private static void queue() throws Exception {
        ArrayDeque<Runnable> tasks = new ArrayDeque<>();
        ChatTurnCoordinator<String> coordinator = new ChatTurnCoordinator<>(tasks::add, 2);
        List<String> starts = new ArrayList<>();
        CompletableFuture<String> network = new CompletableFuture<>();
        UUID id = UUID.randomUUID();
        var first = coordinator.submit("a", id, "one", ticket -> { starts.add("one"); return network; });
        check(coordinator.submit("a", id, "one", ticket -> { throw new AssertionError(); }) == first, "Duplicate ID shares the same result");
        check(coordinator.submit("a", id, "different", ticket -> network).isCompletedExceptionally(), "Conflicting request rejected");
        var second = coordinator.submit("a", UUID.randomUUID(), "two", ticket -> {
            starts.add("two"); return CompletableFuture.completedFuture("second");
        });
        check(coordinator.submit("a", UUID.randomUUID(), "overflow", ticket -> network).isCompletedExceptionally(), "Queue capacity is enforced");
        drain(tasks);
        check(starts.equals(List.of("one")), "Only one turn begins per conversation");
        network.complete("first");
        drain(tasks);
        check(starts.equals(List.of("one", "two")) && first.join().equals("first") && second.join().equals("second"), "Second turn starts after first completion");
        ChatTurnCoordinator.Ticket cancelled = new ChatTurnCoordinator.Ticket();
        check(cancelled.cancel(false), "Cancellation wins before commit");
        try { cancelled.commit(() -> { throw new AssertionError("Cancelled commit executed"); }); throw new AssertionError(); }
        catch (java.util.concurrent.CancellationException expected) { checks++; }
        ChatTurnCoordinator.Ticket committed = new ChatTurnCoordinator.Ticket();
        committed.commit(() -> { });
        check(!committed.cancel(false), "Cancellation cannot revoke an accepted commit");
        var queued = coordinator.submit("b", UUID.randomUUID(), "stop", ticket -> { throw new AssertionError("Cleared request executed"); });
        coordinator.clear();
        drain(tasks);
        check(queued.isCancelled(), "Clearing pending requests prevents dispatch");
        var allowed = new java.util.concurrent.atomic.AtomicBoolean(true);
        CompletableFuture<String> lateReply = new CompletableFuture<>();
        var late = coordinator.submit("c", UUID.randomUUID(), "late", ticket -> {
            ticket.guardDelivery(() -> { if (!allowed.get()) throw new java.util.concurrent.CancellationException("REVOKED"); });
            return lateReply;
        });
        drain(tasks);
        lateReply.complete("old reply");
        allowed.set(false);
        drain(tasks);
        check(late.isCompletedExceptionally(), "Permission revoked after generation cannot deliver a queued old reply");
        CompletableFuture<String> slow = new CompletableFuture<>();
        var automatic = coordinator.submit("priority", UUID.randomUUID(), "automatic", ticket -> slow);
        drain(tasks);
        var playerTurn = coordinator.submit("priority", UUID.randomUUID(), "player", ticket -> CompletableFuture.completedFuture("player reply"));
        automatic.cancel(false);
        drain(tasks);
        check(slow.isCancelled() && playerTurn.join().equals("player reply"), "Cancelled automatic work releases the queue immediately for the player");
    }

    private static void proactiveContext() {
        var topic = new com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopActiveTopic();
        topic.displayed("A story about a door", "story", 0, 1, false);
        topic.displayed("Chrome is in front", "app", 1, 1, true);
        var selected = DesktopDialogueContext.select(topic.snapshot(2, 1), 2, 2);
        var messages = new java.util.ArrayList<com.whitecloud233.modid.herobrine_companion.client.llm.LlmChatMessage>();
        messages.add(new com.whitecloud233.modid.herobrine_companion.client.llm.LlmChatMessage("user", "earlier"));
        String rules = DesktopDialogueContext.append(messages, selected);
        messages.add(new com.whitecloud233.modid.herobrine_companion.client.llm.LlmChatMessage("user", "Then what?"));
        check(messages.size() == 3 && messages.get(1).role().equals("assistant") && messages.get(1).content().equals("A story about a door"),
                "Shown opener precedes short user follow-up as assistant speech, never fake user input");
        check(rules.contains("past speech") && !messages.toString().contains("Chrome"), "Revoked observation is absent and context describes historical speech");
        check(DesktopDialogueContext.select(selected, 21 * 60_000_000_000L, 2).isEmpty(), "Queued turn cannot attach an expired topic");
        check(DesktopDialogueContext.select(selected, 20 * 60_000_000_000L, 2).isEmpty(), "Topic expiry has the same boundary in storage and queued turns");
        topic.clear();
        check(topic.snapshot(3, 2).isEmpty(), "Successful normal conversation retires the temporary topic");
        var noSpeech = new ArrayList<com.whitecloud233.modid.herobrine_companion.client.llm.LlmChatMessage>();
        String returned = DesktopDialogueContext.append(noSpeech, List.of(), true);
        check(noSpeech.isEmpty() && returned.contains("explicitly said") && returned.contains("actual message"),
                "A return cue is context, not a fabricated assistant message or a replacement for the user's question");
        check(DesktopDialogueContext.append(noSpeech, List.of(), false).isEmpty(), "No unobserved departure or return is inferred");
    }

    private static void generatedText() {
        var guard = new DesktopDialogueText();
        var event = new com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent(
                com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.MUSING, 0);
        check(!guard.accept("世界的边界，倒是比想象中整齐。", event).isEmpty(), "A short grounded statement may vary the local line");
        check(guard.accept("我刚刚打开了你的文件。", event).isEmpty(), "Unperformed actions cannot become generated facts");
        check(guard.accept("你正在写新的代码。", event).isEmpty(), "App presence cannot establish the player's activity");
        check(guard.accept("I can read your messages.", event).isEmpty(), "Private content claims are rejected");
        check(guard.accept("Chrome is right beside me.", event).isEmpty(), "Non-app themes cannot invent an app");
        check(guard.accept("你准备去哪里？", event).isEmpty(), "Statement budget cannot be bypassed by a generated question");
        guard.displayed("世界的边界，倒是比想象中整齐。");
        check(guard.accept("世界的边界，倒是比想象中整齐。", event).isEmpty(), "Actually displayed generation is deduplicated");
    }

    private static void storage() throws Exception {
        Path directory = Files.createTempDirectory("hc-desktop-conversation-");
        Environment environment = new Environment(directory);
        UUID player = UUID.randomUUID();
        try {
            ConversationStore store = new ConversationStore(environment);
            store.loadForCurrentSession();
            var target = store.captureTarget(player);
            check(target != null && store.isCurrent(target), "Capture a stable conversation target");
            UUID request = UUID.randomUUID();
            check(store.commitExchange(target, request, "question", "reply"), "Atomically save both messages");
            check(!store.commitExchange(target, request, "question", "reply") && store.messages(target).size() == 2, "Persisted request deduplication");
            var summary = store.summaryInput(target);
            store.commitExchange(target, UUID.randomUUID(), "next", "next reply");
            check(store.commitSummary(summary, "first two messages"), "Summary can cover a stable earlier prefix");
            check(store.summaryInput(target).covered() == 2, "Summary must not claim later messages were included");
            check(!store.commitSummary(summary, "duplicate old summary"), "Outdated summary cannot overwrite newer baseline");
            store.commitExchange(target, UUID.randomUUID(), "What is running?", "Chrome and IDEA are open", true);
            check(store.messages(target).get(5).content().contains("Chrome"), "Ordinary spoken app names remain in local chat history");
            check(store.summaryInput(target).messages().get(4).content().isEmpty()
                    && store.summaryInput(target).messages().get(5).content().isEmpty(), "Observed app exchanges are not fed to automatic summaries");
            store.createConversation(player);
            check(!store.isCurrent(target), "Switch invalidates an in-flight target");
            store.setActiveConversation(player, target.conversationId());
            check(!store.isCurrent(target), "Switching back does not resurrect stale work");
            var refreshed = store.captureTarget(player);
            store.clearActiveConversation(player);
            check(!store.isCurrent(refreshed), "Clearing history invalidates target version");
            refreshed = store.captureTarget(player);
            var clearTarget = refreshed;
            Path file = environment.sessionFile(environment.session);
            Files.delete(file);
            Files.createDirectories(file);
            Files.writeString(file.resolve("keep"), "keep");
            try { store.commitExchange(clearTarget, UUID.randomUUID(), "unsaved", "unsaved"); throw new AssertionError("Write should fail"); }
            catch (java.io.IOException expected) { checks++; }
            check(store.messages(clearTarget).isEmpty(), "Failed transaction leaves no partial messages");
            check(Files.readString(file.resolve("keep")).equals("keep"), "Failed transaction preserves existing destination");
            Files.delete(file.resolve("keep"));
            Files.delete(file);
            store.saveAndClearSession();
            environment.session = "world_b";
            store.loadForCurrentSession();
            check(!store.isCurrent(clearTarget), "World changes invalidate all old targets");
            check(store.messages(store.captureTarget(player)).isEmpty(), "Old replies never leak into another world");
        } finally {
            try (var files = Files.walk(directory)) {
                for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
            }
        }
    }

    private static void drain(ArrayDeque<Runnable> tasks) {
        int budget = 100;
        while (!tasks.isEmpty() && budget-- > 0) tasks.removeFirst().run();
        check(tasks.isEmpty(), "Coordinator tasks terminate");
    }

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }

    private static final class Environment implements ConversationEnvironment {
        private final Path root;
        private String session = "world_a";
        private Environment(Path root) { this.root = root; }
        @Override public String sessionKey() { return session; }
        @Override public Path sessionFile(String sessionKey) { return root.resolve(sessionKey + ".json"); }
        @Override public Path exportDirectory() { return root.resolve("exports"); }
        @Override public String defaultTitle() { return "Conversation"; }
        @Override public void reportStorageEvent(ConversationStorageEvent event) {
            check(event.kind() == ConversationStorageEvent.Kind.SAVE_FAILED, "Only the intentional write failure is reported");
        }
    }
}
