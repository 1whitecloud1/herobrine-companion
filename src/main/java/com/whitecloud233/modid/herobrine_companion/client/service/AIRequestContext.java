package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessLease;
import java.util.function.Supplier;

import java.util.UUID;
import java.util.function.Consumer;

/** 一次对话的身份与会话策略在重试、工具回填和路由回退期间保持不变。 */
public record AIRequestContext(String originalMessage, UUID conversationScopeId, UUID authorityPlayerId,
                               String outputLanguageCode, Consumer<String> partialConsumer,
                               ConversationPolicy conversationPolicy, boolean crossSessionMode, AIConversationTurn turn) {
    public AIRequestContext(String originalMessage, UUID conversationScopeId, UUID authorityPlayerId,
                            String outputLanguageCode, Consumer<String> partialConsumer,
                            ConversationPolicy conversationPolicy, boolean crossSessionMode) {
        this(originalMessage, conversationScopeId, authorityPlayerId, outputLanguageCode, partialConsumer,
                conversationPolicy, crossSessionMode, null);
    }

    public ChatSurface surface() {
        return turn == null ? ChatSurface.NARRATION : turn.surface();
    }

    public DesktopAwarenessLease desktop() { return turn == null ? null : turn.desktop(); }
    public boolean hasDesktopObservations() { return desktop() != null && desktop().hasObservations(); }

    public void checkActive() {
        if (turn != null) turn.checkActive();
    }

    public <T> T dispatch(Supplier<T> send) {
        checkActive();
        return desktop() == null ? send.get() : desktop().dispatch(send);
    }

    public enum ConversationPolicy {
        PERSISTENT(true, true, true),
        EPHEMERAL(false, false, false);

        private final boolean includeHistory;
        private final boolean persist;
        private final boolean refreshTitle;

        ConversationPolicy(boolean includeHistory, boolean persist, boolean refreshTitle) {
            this.includeHistory = includeHistory;
            this.persist = persist;
            this.refreshTitle = refreshTitle;
        }

        public boolean includeHistory() { return includeHistory; }
        public boolean persist() { return persist; }
        public boolean refreshTitle() { return refreshTitle; }
    }

    public AIRequestContext {
        originalMessage = originalMessage == null ? "" : originalMessage;
        conversationScopeId = conversationScopeId != null ? conversationScopeId : authorityPlayerId;
        authorityPlayerId = authorityPlayerId != null ? authorityPlayerId : conversationScopeId;
        if (conversationPolicy == null) throw new IllegalArgumentException("Missing conversation policy");
    }
}
