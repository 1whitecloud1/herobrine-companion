package com.whitecloud233.modid.herobrine_companion.client.service;

import java.util.UUID;
import java.util.concurrent.CancellationException;

public final class AIConversationTurn {
    private final ConversationTarget target;
    private final UUID requestId;
    private final ChatSurface surface;
    private final ChatTurnCoordinator.Ticket ticket;
    private final ExternalChatInput external;
    private final com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessLease desktop;
    private PreparedChatContext prepared;
    private volatile String reply;
    private java.util.List<com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopActiveTopic.Entry> desktopDialogue = java.util.List.of();
    private java.util.function.BooleanSupplier relevant = () -> true;
    private boolean playerReturned;

    AIConversationTurn(ConversationTarget target, UUID requestId, ChatSurface surface, ChatTurnCoordinator.Ticket ticket) {
        this(target, requestId, surface, ticket, null);
    }

    AIConversationTurn(ConversationTarget target, UUID requestId, ChatSurface surface, ChatTurnCoordinator.Ticket ticket, ExternalChatInput external) {
        this(target, requestId, surface, ticket, external, null);
    }

    AIConversationTurn(ConversationTarget target, UUID requestId, ChatSurface surface, ChatTurnCoordinator.Ticket ticket, ExternalChatInput external,
                       com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessLease desktop) {
        this.target = target;
        this.requestId = requestId;
        this.surface = surface;
        this.ticket = ticket;
        this.external = external;
        this.desktop = desktop;
    }

    com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessLease desktop() { return desktop; }
    ExternalChatInput external() { return external; }

    public ChatSurface surface() { return surface; }
    void playerReturned(boolean value) { playerReturned = value; }
    boolean playerReturned() { return playerReturned; }
    void desktopDialogue(java.util.List<com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopActiveTopic.Entry> entries) {
        desktopDialogue = java.util.List.copyOf(entries);
    }
    java.util.List<com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopActiveTopic.Entry> desktopDialogue() { return desktopDialogue; }
    ConversationTarget target() { return target; }
    UUID requestId() { return requestId; }
    PreparedChatContext prepared() { return prepared; }
    void prepare(PreparedChatContext prepared) { this.prepared = prepared; }
    String reply() { return reply; }

    void requireRelevant(java.util.function.BooleanSupplier check) { relevant = check; }

    void checkActive() {
        ticket.checkActive();
        if (!relevant.getAsBoolean()) throw new CancellationException("OBSERVATION_NO_LONGER_RELEVANT");
        if (desktop != null) desktop.checkActive();
        if (external != null) external.checkAllowed();
        if (!ConversationStore.getInstance().isCurrent(target)) throw new CancellationException("SESSION_CHANGED");
    }

    void reply(String text) {
        checkActive();
        reply = text;
    }
}
