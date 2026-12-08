package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.llm.*;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;

/** A single no-tools request with only the selected fact, not the full desktop or game context. */
final class DesktopCompanionGeneration {
    private DesktopCompanionGeneration() { }

    static CompletableFuture<String> generate(AIChatAttempt attempt, BooleanSupplier reserveRequest) {
        var context = attempt.context();
        context.checkActive();
        var settings = attempt.route().primary();
        if (settings == null || !settings.isUsable()) return CompletableFuture.failedFuture(new IllegalStateException("CONFIG_REQUIRED"));
        var adapter = LlmFormats.forFormat(settings.format());
        String persona = LLMConfig.getSystemPrompt();
        String system = persona + "\n[DESKTOP AUTOMATIC SPEECH]: The body has completed crossing and is on the desktop. "
                + "The selected task is authoritative for available facts. No tools, simulated actions, memory extraction, "
                + "or unprovided observations. Say one short line and stop.";
        var payload = new LlmChatPayload(system, List.of(new LlmChatMessage("user", attempt.prompt())), List.of(),
                LLMConfig.getConfiguredTemperature(), LLMConfig.getConfiguredTopP(), 160, false, true);
        var request = adapter.buildChatRequest(settings, payload);
        var client = LLMConfig.isLoopbackEndpoint(settings.endpoint()) ? HttpClients.direct(10) : HttpClients.shared(10);
        context.checkActive();
        return LlmOneShot.send(new AIRequestHttpClient(client, context, reserveRequest), request, adapter).thenApply(response -> {
            context.checkActive();
            if (!response.successful() || response.tool() != null || response.text() == null || response.text().isBlank())
                throw new IllegalStateException("DESKTOP_LINE_UNAVAILABLE");
            if (AIReplyGuard.shouldRegenerateForRepetition(context.conversationScopeId(), response.text()))
                throw new IllegalStateException("DESKTOP_LINE_REPEATED");
            context.turn().reply(response.text());
            return response.text();
        });
    }
}
