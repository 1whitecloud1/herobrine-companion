package com.whitecloud233.desktoptest;

import com.google.gson.*;
import com.sun.net.httpserver.HttpServer;
import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.*;
import com.whitecloud233.modid.herobrine_companion.client.event.ClientHooks;
import com.whitecloud233.modid.herobrine_companion.client.service.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Real world, crossing, chat queue and storage; the only model endpoint is a loopback fixture. */
final class DesktopDialogueIntegrationSmoke {
    private static HttpServer server;
    private static DesktopChatGateway chat;
    private static final AtomicReference<Throwable> failure = new AtomicReference<>();
    private static final AtomicReference<DesktopChatUpdate> update = new AtomicReference<>();
    private static final AtomicInteger requests = new AtomicInteger(), charged = new AtomicInteger(), queuedCharges = new AtomicInteger();
    private static final CountDownLatch releaseSlow = new CountDownLatch(1);
    private static CompletableFuture<String> first, queued;
    private static DesktopCompanionship companionship;
    private static DesktopCompanionshipSchedule schedule;
    private static DesktopPetWindow nativeWindow;
    private static DesktopDialogueSelector.Selection nativeSelection;
    private static String nativeText;
    private static long nativeBefore, nativeDeadline;
    private static boolean phase3;
    private static int stage, checks;

    static boolean tick(Minecraft mc, DesktopPetController pet) throws Exception {
        if (failure.get() != null) throw new AssertionError("Dialogue HTTP fixture failed", failure.get());
        var store = ConversationStore.getInstance();
        UUID player = mc.player.getUUID();
        if (stage == 0) {
            startServer();
            LLMConfig.setLocalModel("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/chat/completions", "dialogue-fixture", "");
            ClientHooks.setApiEnabled(false);
            var field = DesktopPetController.class.getDeclaredField("companionship"); field.setAccessible(true);
            companionship = (DesktopCompanionship) field.get(pet);
            require(companionship != null && pet.away(), "Real departure has a bound dialogue coordinator");
            phase3 = Boolean.getBoolean("desktop.pet.smoke.dialogueExperience");
            if (phase3) {
                companionship.diagnosticsEnabled(true);
                require(companionship.diagnostics().enabled(), "Runtime local diagnostics can be enabled independently of preferences");
                var scheduleField = DesktopPetController.class.getDeclaredField("dialogueSchedule"); scheduleField.setAccessible(true);
                schedule = (DesktopCompanionshipSchedule) scheduleField.get(pet);
                var windowField = DesktopPetController.class.getDeclaredField("window"); windowField.setAccessible(true);
                nativeWindow = (DesktopPetWindow) windowField.get(pet);
            }
            chat = new DesktopChatGateway(player, pet::away, update::set,
                    () -> DesktopAwarenessSettings.policy().snapshot().version(), companionship::localReply);
            first = line("success", player, () -> true, charged);
            stage = 1;
        } else if (stage == 1 && first.isDone()) {
            require(first.join().equals("A boundary can leave room for another view."), "One-shot model reply returns through the production pipeline");
            require(requests.get() == 1 && charged.get() == 1, "Actual dispatch consumes one request");
            require(store.getActiveConversationMessages(player).isEmpty(), "Automatic prompt and reply never become persistent user turns");
            first = line("failure", player, () -> true, charged);
            stage = 2;
        } else if (stage == 2 && first.isDone()) {
            require(first.isCompletedExceptionally() && requests.get() == 2 && charged.get() == 2, "Provider failure does not retry or refund its request");
            first = line("slow", player, () -> true, charged);
            var valid = new AtomicBoolean(true);
            queued = line("revoked before dispatch", player, valid::get, queuedCharges);
            valid.set(false);
            stage = 3;
        } else if (stage == 3 && requests.get() == 3) {
            first.cancel(false);
            releaseSlow.countDown();
            stage = 4;
        } else if (stage == 4 && queued.isDone()) {
            require(first.isCancelled() && queued.isCompletedExceptionally(), "Cancellation releases the real shared chat queue");
            require(queuedCharges.get() == 0 && requests.get() == 3, "A revoked queued turn sends nothing and consumes no AI budget");
            submit("讲个小故事"); stage = 5;
        } else if (stage == 5 && finished()) {
            require(!update.get().failed() && !update.get().text().isBlank(), "Explicit story request produces a committed local opener");
            submit("然后呢"); stage = 6;
        } else if (stage == 6 && finished()) {
            require(!update.get().failed() && !update.get().text().isBlank(), "Short input continues the opener through the real gateway");
            submit("你在说谁"); stage = 7;
        } else if (stage == 7 && finished()) {
            require(!update.get().failed() && update.get().text().equals(Component.translatable("gui.herobrine_companion.desktop.dialogue.script.story.fiction").getString()),
                    "Third script branch retains its state across asynchronous commits");
            var history = store.getActiveConversationMessages(player);
            require(history.size() == 6 && history.get(0).content().equals("讲个小故事") && history.get(2).content().equals("然后呢")
                    && history.get(4).content().equals("你在说谁"), "Only the three real user inputs and their replies are persisted");
            require(requests.get() == 3, "All script branches are local and generate no model request");
            if (phase3) {
                require(counter(DesktopDialogueEvent.Kind.STORY, DesktopDialogueDiagnostics.Reason.LOCAL_REPLY) == 1,
                        "A committed local story has one diagnostic count and no automatic AI charge");
                require(requests.get() == charged.get(), "The original HTTP checks still count only actual dispatch");
                companionship.clearDiagnostics();
                require(companionship.diagnostics().counts().isEmpty() && companionship.diagnostics().enabled(), "Runtime reset clears counters without disabling diagnostics");
                nativeDeadline = System.nanoTime() + 20 * DesktopCompanionshipSchedule.SECOND;
                stage = 9;
            } else switchSession(player, store);
        } else if (stage == 9) {
            requireBeforeDeadline();
            if (!nativeWindow.dialogueSuspended() && !nativeWindow.conversationBusy()) {
                var policy = DesktopAwarenessSettings.policy().snapshot();
                DesktopAwarenessSettings.save(policy.options().withEnabled(false).withCompanionship(DesktopAwarenessPolicy.Companionship.ACTIVE));
                stage = 10;
            }
        } else if (stage == 10) {
            requireBeforeDeadline();
            if (!nativeWindow.dialogueSuspended() && !nativeWindow.conversationBusy()) {
                require(!DesktopAwarenessSettings.policy().snapshot().enabled(), "Native statement test uses no application awareness");
                verifyDebugCommands(mc);
                var event = new DesktopDialogueEvent(DesktopDialogueEvent.Kind.PERSPECTIVE, System.nanoTime());
                nativeSelection = new DesktopDialogueSelector.Selection(event, "gui.herobrine_companion.desktop.dialogue.line.perspective.0");
                nativeText = Component.translatable(nativeSelection.key()).getString();
                nativeBefore = counter(event.kind(), DesktopDialogueDiagnostics.Reason.DISPLAYED);
                var method = DesktopCompanionship.class.getDeclaredMethod("speak", DesktopDialogueSelector.Selection.class, boolean.class); method.setAccessible(true);
                method.invoke(companionship, nativeSelection, true);
                nativeDeadline = System.nanoTime() + 10 * DesktopCompanionshipSchedule.SECOND;
                stage = 11;
            }
        } else if (stage == 11) {
            requireBeforeDeadline();
            if (counter(DesktopDialogueEvent.Kind.PERSPECTIVE, DesktopDialogueDiagnostics.Reason.DISPLAYED) > nativeBefore) {
                require(counter(DesktopDialogueEvent.Kind.PERSPECTIVE, DesktopDialogueDiagnostics.Reason.DISPLAYED) == nativeBefore + 1,
                        "A real native bubble has exactly one successful display count");
                require(companionship.context().get(companionship.context().size() - 1).text().equals(nativeText),
                        "Native receipt preserves the exact new statement as temporary assistant context");
                require(companionship.diagnostics().budget().lines() == 0, "Explicit content uses feedback, not ordinary display quota");
                nativeDeadline = System.nanoTime() + 20 * DesktopCompanionshipSchedule.SECOND;
                stage = 12;
            }
        } else if (stage == 12) {
            requireBeforeDeadline();
            if (!nativeWindow.dialogueSuspended() && !nativeWindow.conversationBusy()) {
                long now = System.nanoTime();
                var event = new DesktopDialogueEvent(DesktopDialogueEvent.Kind.WORDPLAY, now);
                nativeSelection = new DesktopDialogueSelector.Selection(event, "gui.herobrine_companion.desktop.dialogue.line.wordplay.0");
                var nextAllowed = DesktopCompanionshipSchedule.class.getDeclaredField("nextAllowed"); nextAllowed.setAccessible(true);
                var chatAfter = DesktopCompanionshipSchedule.class.getDeclaredField("chatAfter"); chatAfter.setAccessible(true);
                synchronized (schedule) { nextAllowed.setLong(schedule, Long.MIN_VALUE); chatAfter.setLong(schedule, Long.MIN_VALUE); }
                require(schedule.reserve(now, DesktopAwarenessPolicy.Companionship.ACTIVE, false), "Test reserves one ordinary line in the production schedule");
                int before = companionship.diagnostics().budget().lines();
                nativeBefore = before;
                var method = DesktopCompanionship.class.getDeclaredMethod("speak", DesktopDialogueSelector.Selection.class, boolean.class); method.setAccessible(true);
                method.invoke(companionship, nativeSelection, false);
                stage = 13;
            }
        } else if (stage == 13) {
            requireBeforeDeadline();
            if (counter(DesktopDialogueEvent.Kind.WORDPLAY, DesktopDialogueDiagnostics.Reason.DISPLAYED) == 1) {
                require(companionship.diagnostics().budget().lines() == nativeBefore + 1, "Actual ordinary receipt commits exactly one shared quota slot");
                require(!companionship.diagnostics().budget().reserved(), "Native completion releases the reserved slot");
                require(requests.get() == charged.get(), "Local native chatter does not invoke a model");
                mc.setScreen(new PauseScreen(true));
                nativeBefore = displayedCount();
                require("".equals(companionship.control("say something")), "The menu command queues an explicit reply with the game paused");
                companionship.tick(pet);
                nativeDeadline = System.nanoTime() + 5 * DesktopCompanionshipSchedule.SECOND;
                stage = 14;
            }
        } else if (stage == 14) {
            requireBeforeDeadline();
            if (displayedCount() > nativeBefore) {
                require(mc.screen instanceof PauseScreen, "The reply is acknowledged while Minecraft still shows its pause menu");
                require(displayedCount() == nativeBefore + 1 && !companionship.context().isEmpty(),
                        "A menu request survives the coordinator tick and displays exactly one reply over the previous bubble");
                require(companionship.control("say something").equals(Component.translatable("gui.herobrine_companion.desktop.dialogue.wait").getString()),
                        "A rapid repeat receives visible cooldown feedback instead of silence");
                require(requests.get() == charged.get() && store.getActiveConversationMessages(player).size() == 6,
                        "Menu replies stay local and do not create synthetic user messages");
                mc.setScreen(null);
                companionship.diagnosticsEnabled(false);
                require(!companionship.diagnostics().enabled() && companionship.diagnostics().counts().isEmpty(), "Runtime opt-out clears all local counters");
                Files.writeString(Path.of(System.getProperty("desktop.pet.smoke.output"), "dialogue-experience-integration.txt"),
                        "passed: native local statements, exact context, explicit vs ordinary quota, pause-menu requests and cooldown feedback, local diagnostics opt-in/reset/opt-out, no application awareness");
                switchSession(player, store);
            }
        } else if (stage == 8 && first.isDone()) {
            require(first.isCompletedExceptionally(), "Changing the active conversation rejects the old generation");
            require(store.getActiveConversationMessages(player).isEmpty(), "No old reply leaks into the new conversation");
            Files.writeString(Path.of(System.getProperty("desktop.pet.smoke.output"), "dialogue-integration.txt"),
                    "passed: " + checks + " checks; HTTP requests=" + requests.get() + "; charged=" + charged.get() + "; queued revoked charges=" + queuedCharges.get());
            close(); return true;
        }
        return false;
    }

    private static void verifyDebugCommands(Minecraft mc) throws Exception {
        var type = Class.forName("com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopDialogueDebugCommands");
        var builder = type.getDeclaredMethod("commands"); builder.setAccessible(true);
        @SuppressWarnings("unchecked")
        var commands = (com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack>) builder.invoke(null);
        var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        dispatcher.register(com.mojang.brigadier.builder.LiteralArgumentBuilder.<net.minecraft.commands.CommandSourceStack>literal("hc_desktop").then(commands));
        var source = mc.player.createCommandSourceStack();
        require(dispatcher.execute("hc_desktop dialogue on", source) == 1, "Local debug command enables counters on the client");
        require(dispatcher.execute("hc_desktop dialogue status", source) == 1, "Local status command reports real schedule quota");
        require(dispatcher.execute("hc_desktop dialogue clear", source) == 1 && companionship.diagnostics().counts().isEmpty(), "Local clear command leaves no event history");
        require(dispatcher.execute("hc_desktop dialogue off", source) == 1 && !companionship.diagnostics().enabled(), "Local off command erases its opt-in session");
        require(dispatcher.execute("hc_desktop dialogue on", source) == 1 && companionship.diagnostics().enabled(), "Debug opt-in is reversible without changing preferences");
    }
    private static void switchSession(UUID player, ConversationStore store) {
        first = line("session switch", player, () -> true, charged);
        store.createConversation(player);
        stage = 8;
    }
    private static long counter(DesktopDialogueEvent.Kind kind, DesktopDialogueDiagnostics.Reason reason) {
        return companionship.diagnostics().counts().getOrDefault(new DesktopDialogueDiagnostics.Counter(kind, reason), 0L);
    }
    private static long displayedCount() {
        return companionship.diagnostics().counts().entrySet().stream()
                .filter(entry -> entry.getKey().reason() == DesktopDialogueDiagnostics.Reason.DISPLAYED)
                .mapToLong(java.util.Map.Entry::getValue).sum();
    }
    private static void requireBeforeDeadline() {
        if (System.nanoTime() > nativeDeadline) throw new AssertionError("Native dialogue stage timed out: " + stage + "; " + companionship.diagnostics());
    }
    private static CompletableFuture<String> line(String cue, UUID player, java.util.function.BooleanSupplier allowed, AtomicInteger budget) {
        return AIService.desktopCompanionLine("phase2 fixture " + cue, player, true, allowed, () -> { budget.incrementAndGet(); return true; });
    }
    private static void submit(String text) { update.set(null); chat.submit(UUID.randomUUID(), text); }
    private static boolean finished() { return update.get() != null && update.get().finished(); }

    private static void startServer() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(task -> { var thread = new Thread(task, "dialogue-model-fixture"); thread.setDaemon(true); return thread; }));
        server.createContext("/v1/chat/completions", exchange -> {
            try {
                var body = JsonParser.parseString(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                var messages = body.getAsJsonArray("messages");
                String system = messages.get(0).getAsJsonObject().get("content").getAsString();
                String task = messages.get(messages.size() - 1).getAsJsonObject().get("content").getAsString();
                require(system.contains("DESKTOP AUTOMATIC SPEECH") && messages.size() == 2, "Automatic generation receives only persona and its selected task");
                require(!body.has("tools") || body.getAsJsonArray("tools").isEmpty(), "Automatic generation exposes no game tools");
                require(!system.contains("DESKTOP_OBSERVATION") && !system.contains("phase2 fixture success"), "Full observations and earlier automatic tasks are absent");
                int tokens = body.has("max_tokens") ? body.get("max_tokens").getAsInt() : body.get("max_completion_tokens").getAsInt();
                require(tokens == 160 && (!body.has("stream") || !body.get("stream").getAsBoolean()), "One-shot output uses the bounded nonstreaming budget");
                requests.incrementAndGet();
                if (task.endsWith("slow")) require(releaseSlow.await(10, TimeUnit.SECONDS), "Slow request released by the client");
                if (task.endsWith("session switch")) Thread.sleep(100);
                if (task.endsWith("failure")) { exchange.sendResponseHeaders(503, -1); return; }
                var message = new JsonObject(); message.addProperty("role", "assistant"); message.addProperty("content", "A boundary can leave room for another view.");
                var choice = new JsonObject(); choice.add("message", message); choice.addProperty("finish_reason", "stop");
                var choices = new JsonArray(); choices.add(choice); var reply = new JsonObject(); reply.add("choices", choices);
                byte[] bytes = reply.toString().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json"); exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (Throwable error) { failure.set(error); try { exchange.sendResponseHeaders(500, -1); } catch (Exception ignored) { } }
            finally { exchange.close(); }
        });
        server.start();
    }

    static void close() { releaseSlow.countDown(); if (chat != null) chat.close(); if (server != null) server.stop(0); server = null; }
    private static synchronized void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
