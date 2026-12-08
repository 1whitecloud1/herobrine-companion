package com.whitecloud233.modid.herobrine_companion.client.service;

import java.util.UUID;

public record ConversationTarget(String sessionKey, long sessionGeneration, UUID playerId,
                                 String conversationId, long selectionRevision, long contentRevision) { }
