package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.llm.LlmToolSpec;

import java.util.List;

record PreparedChatContext(String systemPrompt, String noToolsPrompt, String language, List<LlmToolSpec> tools,
                           List<ConversationStore.ConversationMessageSnapshot> history,
                           double temperature, double topP, int maxTokens, int historyLimit) {
    PreparedChatContext {
        tools = List.copyOf(tools);
        history = List.copyOf(history);
    }
}
