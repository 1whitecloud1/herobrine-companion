package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.memory.ImportedMemory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class ConversationData {
    Map<String, PlayerConversationState> players = new HashMap<>();

    static final class PlayerConversationState {
        transient long selectionRevision;
        String activeConversationId;
        List<ConversationThread> conversations = new ArrayList<>();
    }

    static final class ConversationThread {
        transient long contentRevision;
        List<String> completedRequests = new ArrayList<>();
        String id;
        String title;
        boolean autoTitle = true;
        long createdAt;
        long updatedAt;
        List<ConversationMessage> messages = new ArrayList<>();
        ImportedMemory importedMemory;
        String summary;
        int summaryMessageCount;
    }

    static final class ConversationMessage {
        String role;
        String content;
        long createdAt;
        boolean transientObservation;
    }
}
