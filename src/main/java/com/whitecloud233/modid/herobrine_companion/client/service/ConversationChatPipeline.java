package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.llm.ResolvedTask;
import com.whitecloud233.modid.herobrine_companion.util.LegacyFormattingText;
import net.minecraft.client.Minecraft;

import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;

final class ConversationChatPipeline {
    private static final ExecutorService STORAGE = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Herobrine conversation commits");
        thread.setDaemon(true);
        return thread;
    });
    private static final ChatTurnCoordinator<ConversationTarget> TURNS =
            new ChatTurnCoordinator<>(task -> Minecraft.getInstance().execute(task), 5);

    private ConversationChatPipeline() { }

    static CompletableFuture<String> submit(String text, UUID playerId, Consumer<String> partial,
                                            ChatSurface surface, UUID requestId, ResolvedTask route,
                                            boolean streaming, boolean localCommands,
                                            Function<AIChatAttempt, CompletableFuture<String>> execute) {
        return submit(text, playerId, partial, surface, requestId, route, streaming, localCommands, null, execute);
    }

    static CompletableFuture<String> submit(String text, UUID playerId, Consumer<String> partial,
                                            ChatSurface surface, UUID requestId, ResolvedTask route,
                                            boolean streaming, boolean localCommands, ExternalChatInput external,
                                            Function<AIChatAttempt, CompletableFuture<String>> execute) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread()) throw new IllegalStateException("Chat requests must enter on the client thread");
        ConversationStore store = ConversationStore.getInstance();
        ConversationTarget target = store.captureTarget(playerId);
        if (mc.player == null || mc.level == null || target == null)
            return CompletableFuture.failedFuture(new CancellationException("WORLD_UNAVAILABLE"));
        String signature = surface + "\n" + text;
        long presenceGeneration = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().presenceGeneration();
        boolean playerReturned = surface.persistent() && !surface.privateInput()
                && com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().beginDialogueTurn(target, text);
        CompletableFuture<String> result = TURNS.submit(target, requestId, signature, !surface.privateInput(), ticket -> {
            ticket.checkActive();
            if (!store.isCurrent(target)) throw new CancellationException("SESSION_CHANGED");
            if (presenceGeneration != com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().presenceGeneration())
                throw new CancellationException("DESKTOP_SESSION_CHANGED");
            var desktop = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get()
                    .captureAwareness(text, !surface.privateInput());
            AIConversationTurn turn = new AIConversationTurn(target, requestId, surface, ticket, external, desktop);
            turn.playerReturned(playerReturned);
            long now = System.nanoTime();
            long policyVersion = com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopAwarenessSettings.policy().snapshot().version();
            if (surface.persistent()) turn.desktopDialogue(DesktopDialogueContext.select(
                    com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get().dialogueContext(target), now, policyVersion));
            ticket.guardDelivery(turn::checkActive);
            Consumer<String> guarded = partial == null ? null : value -> {
                turn.checkActive();
                if (!ticket.isDone() && store.isCurrent(target)) partial.accept(value);
            };
            AIRequestContext context = new AIRequestContext(text, playerId, playerId, mc.options.languageCode,
                    guarded, surface.persistent() ? AIRequestContext.ConversationPolicy.PERSISTENT : AIRequestContext.ConversationPolicy.EPHEMERAL, false, turn);
            AIChatAttempt attempt = AIChatAttempt.initial(context, route, text, streaming,
                    surface.readOnly() || surface == ChatSurface.NARRATION ? AIChatAttempt.ToolPolicy.NONE : AIChatAttempt.ToolPolicy.WORLD);
            CompletableFuture<String> generated;
            if (localCommands && surface == ChatSurface.GAME && attempt.tools().allowWorldActions()) {
                generated = LocalCommandSkill.tryExecute(text, playerId).thenCompose(notice -> onClient(() -> {
                    turn.checkActive();
                    String prompt = notice == null || notice.isBlank() ? text : text + "\n[EXECUTED ACTION]: " + notice
                            + "。动作已经完成。请简短回应，不要重复执行。";
                    return execute.apply(AIChatAttempt.initial(context, route, prompt, streaming, attempt.tools()));
                }));
            } else generated = execute.apply(attempt);
            return generated.orTimeout(120, TimeUnit.SECONDS).thenCompose(reply -> {
                turn.checkActive();
                if (turn.reply() == null) {
                    if (surface.readOnly())
                        return CompletableFuture.failedFuture(new IllegalStateException(LegacyFormattingText.stripCodes(reply)));
                    return CompletableFuture.completedFuture(reply);
                }
                if (!surface.persistent()) return CompletableFuture.completedFuture(reply);
                return CompletableFuture.supplyAsync(() -> {
                    try {
                        ticket.commit(() -> {
                            turn.checkActive();
                            store.commitExchange(target, requestId, text, LegacyFormattingText.normalize(reply),
                                    surface == ChatSurface.DESKTOP || desktop != null && desktop.presence().outsideGame());
                        });
                        Minecraft.getInstance().execute(() -> {
                            if (store.isCurrent(target)) ConversationSummaryService.maybeTrigger(target.playerId());
                        });
                        return reply;
                    } catch (Exception error) {
                        throw new java.util.concurrent.CompletionException(error);
                    }
                }, STORAGE);
            });
        });
        result.whenComplete((reply, error) -> {
            if (surface.persistent()) mc.execute(() -> com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController.get()
                    .finishDialogueTurn(target, presenceGeneration, error == null));
        });
        return result;
    }

    static void clear() { TURNS.clear(); }

    private static CompletableFuture<String> onClient(java.util.function.Supplier<CompletableFuture<String>> action) {
        CompletableFuture<String> result = new CompletableFuture<>();
        Minecraft.getInstance().execute(() -> {
            try {
                action.get().whenComplete((value, error) -> {
                    if (error == null) result.complete(value); else result.completeExceptionally(error);
                });
            } catch (Exception error) { result.completeExceptionally(error); }
        });
        return result;
    }
}
