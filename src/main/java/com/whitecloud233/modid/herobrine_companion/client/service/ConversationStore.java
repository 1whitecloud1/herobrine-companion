package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.memory.ImportedMemory;
import com.whitecloud233.modid.herobrine_companion.client.service.ConversationData.ConversationMessage;
import com.whitecloud233.modid.herobrine_companion.client.service.ConversationData.ConversationThread;
import com.whitecloud233.modid.herobrine_companion.client.service.ConversationData.PlayerConversationState;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public class ConversationStore {
    private static final ConversationStore INSTANCE = new ConversationStore(new MinecraftConversationEnvironment());
    private static final DateTimeFormatter EXPORT_FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");
    private static final DateTimeFormatter EXPORT_LINE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Object lock = new Object();
    private final ConversationEnvironment environment;
    private final ConversationPersistence persistence;
    private long sessionGeneration;
    private String loadedSessionKey;
    private File loadedFile;
    private ConversationData storeData = new ConversationData();

    public ConversationStore() { this(new MinecraftConversationEnvironment()); }

    ConversationStore(ConversationEnvironment environment) {
        this.environment = Objects.requireNonNull(environment);
        this.persistence = new ConversationPersistence(environment::reportStorageEvent);
    }

    public static ConversationStore getInstance() {
        return INSTANCE;
    }

    public void loadForCurrentSession() {
        synchronized (this.lock) {
            String sessionKey = this.resolveSessionKey();
            if (sessionKey == null || sessionKey.isBlank()) {
                return;
            }

            if (Objects.equals(sessionKey, this.loadedSessionKey) && this.persistence.writable()) {
                return;
            }

            this.saveLocked();
            this.loadedSessionKey = sessionKey;
            this.sessionGeneration++;
            this.loadedFile = this.resolveSessionFile(sessionKey);
            this.storeData = new ConversationData();
            try {
                this.storeData = this.persistence.open(this.loadedFile.toPath());
            } catch (IOException e) {
                this.environment.reportStorageEvent(new ConversationStorageEvent(
                        ConversationStorageEvent.Kind.LOAD_FAILED, this.loadedFile.toPath(), null, e));
                return;
            }

            this.normalizeStoreLocked();
            this.saveLocked();
        }
    }

    public void saveAndClearSession() {
        synchronized (this.lock) {
            this.saveLocked();
            this.loadedSessionKey = null;
            this.sessionGeneration++;
            this.loadedFile = null;
            this.persistence.close();
            this.storeData = new ConversationData();
        }
    }

    public ConversationSummary ensureActiveConversation(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            this.saveLocked();
            return this.toSummary(active, true);
        }
    }

    public List<ConversationSummary> listConversations(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            List<ConversationSummary> summaries = new ArrayList<>();
            for (ConversationThread conversation : state.conversations) {
                summaries.add(this.toSummary(conversation, conversation.id.equals(active.id)));
            }
            summaries.sort(Comparator.comparingLong(ConversationSummary::updatedAt).reversed());
            return summaries;
        }
    }

    public List<ConversationSearchResult> searchConversations(UUID playerUUID, String query) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            String normalizedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);

            List<ConversationSearchResult> results = new ArrayList<>();
            for (ConversationThread conversation : state.conversations) {
                int hitCount = this.countSearchHits(conversation, normalizedQuery);
                if (normalizedQuery.isEmpty() || hitCount > 0) {
                    results.add(new ConversationSearchResult(
                            this.toSummary(conversation, conversation.id.equals(active.id)),
                            hitCount
                    ));
                }
            }
            results.sort(Comparator
                    .comparingInt(ConversationSearchResult::matchCount).reversed()
                    .thenComparing(result -> result.summary().updatedAt(), Comparator.reverseOrder()));
            return results;
        }
    }

    public record ImportTarget(String sessionKey, UUID playerId, long generation) { }

    public ImportTarget captureImportTarget(UUID playerId) {
        synchronized (lock) {
            ensureSessionLoadedLocked();
            if (playerId == null || loadedFile == null || loadedSessionKey == null) return null;
            return new ImportTarget(loadedSessionKey, playerId, sessionGeneration);
        }
    }

    public ConversationSummary importMemory(ImportTarget target, ImportedMemory memory) throws java.io.IOException {
        synchronized (lock) {
            if (target == null || target.playerId() == null || memory == null || loadedFile == null
                    || target.generation() != sessionGeneration || !Objects.equals(target.sessionKey(), resolveSessionKey())
                    || !Objects.equals(target.sessionKey(), loadedSessionKey)) {
                throw new java.io.IOException("The game session changed; reopen the import screen");
            }
            if (!this.persistence.writable()) throw new IOException("Conversation storage could not be opened: " + loadedFile);
            PlayerConversationState state = ensurePlayerStateLocked(target.playerId());
            String previousActive = state.activeConversationId;
            long previousSelectionRevision = state.selectionRevision;
            ConversationThread imported = new ConversationThread();
            imported.id = UUID.randomUUID().toString();
            imported.title = memory.title().isBlank() ? fallbackConversationPrefix() : memory.title();
            imported.autoTitle = false;
            imported.createdAt = System.currentTimeMillis();
            imported.updatedAt = imported.createdAt;
            imported.messages = new ArrayList<>();
            imported.importedMemory = memory;
            state.conversations.add(0, imported);
            state.selectionRevision++;
            state.activeConversationId = imported.id;
            try {
                this.saveTransactionLocked();
            } catch (java.io.IOException | RuntimeException e) {
                state.conversations.remove(imported);
                state.activeConversationId = previousActive;
                state.selectionRevision = previousSelectionRevision;
                throw e;
            }
            return toSummary(imported, true);
        }
    }

    public ImportedMemory getActiveImportedMemory(UUID playerId) {
        synchronized (lock) {
            return getActiveConversationLocked(ensurePlayerStateLocked(playerId)).importedMemory;
        }
    }

    public ConversationSummary createConversation(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread conversation = this.createConversationLocked(state);
            this.saveLocked();
            return this.toSummary(conversation, true);
        }
    }

    public void setActiveConversation(UUID playerUUID, String conversationId) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread conversation = this.findConversationLocked(state, conversationId);
            if (conversation == null) {
                return;
            }

            if (!Objects.equals(state.activeConversationId, conversation.id)) state.selectionRevision++;
            state.activeConversationId = conversation.id;
            this.touchConversationLocked(state, conversation, false);
            this.saveLocked();
        }
    }

    public void deleteConversation(UUID playerUUID, String conversationId) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            if (Objects.equals(state.activeConversationId, conversationId)) state.selectionRevision++;
            state.conversations.removeIf(conversation -> Objects.equals(conversation.id, conversationId));
            this.normalizePlayerStateLocked(state);
            this.saveLocked();
        }
    }

    public File exportActiveConversation(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            return this.exportConversationLocked(active);
        }
    }

    public String getActiveConversationTitle(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            return this.getActiveConversationLocked(state).title;
        }
    }

    public List<ConversationMessageSnapshot> getActiveConversationMessages(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            List<ConversationMessageSnapshot> snapshots = new ArrayList<>();
            for (ConversationMessage message : active.messages) {
                snapshots.add(new ConversationMessageSnapshot(message.role, message.content));
            }
            return snapshots;
        }
    }

    public void appendMessage(UUID playerUUID, String role, String content, boolean allowAutoTitle) {
        synchronized (this.lock) {
            if (content == null || content.isBlank()) {
                return;
            }

            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            ConversationMessage message = new ConversationMessage();
            message.role = role == null || role.isBlank() ? "user" : role.trim();
            message.content = content.trim();
            message.createdAt = System.currentTimeMillis();
            active.messages.add(message);

            if (allowAutoTitle && active.autoTitle && "user".equalsIgnoreCase(message.role)) {
                active.title = this.makeConversationTitle(message.content);
                active.autoTitle = false;
            }

            this.touchConversationLocked(state, active, true);
            this.saveLocked();
        }
    }

    /** 当前 active 会话的滚动摘要(无则返回空串)。 */
    public String getActiveConversationSummary(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            return active.summary == null ? "" : active.summary;
        }
    }

    /** 当前 active 会话的消息条数(摘要触发阈值判断用)。 */
    public int getActiveConversationMessageCount(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            return active.messages.size();
        }
    }

    /** 上次摘要已涵盖的消息条数。 */
    public int getActiveConversationSummaryMessageCount(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            return active.summaryMessageCount;
        }
    }

    /** 写入滚动摘要并推进已归纳基线(立即落盘)。 */
    public void setActiveConversationSummary(UUID playerUUID, String summary) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            active.summary = summary == null || summary.isBlank() ? null : summary.trim();
            active.summaryMessageCount = active.messages.size();
            this.saveLocked();
        }
    }

    public void clearActiveConversation(UUID playerUUID) {
        synchronized (this.lock) {
            PlayerConversationState state = this.ensurePlayerStateLocked(playerUUID);
            ConversationThread active = this.getActiveConversationLocked(state);
            active.messages.clear();
            active.contentRevision++;
            if (active.completedRequests != null) active.completedRequests.clear();
            active.importedMemory = null;
            active.summary = null;
            active.summaryMessageCount = 0;
            active.updatedAt = System.currentTimeMillis();
            active.autoTitle = true;
            active.title = this.buildDefaultConversationTitle(state);
            this.touchConversationLocked(state, active, false);
            this.saveLocked();
        }
    }

    public ConversationTarget captureTarget(UUID playerId) {
        synchronized (lock) {
            if (playerId == null) return null;
            PlayerConversationState state = ensurePlayerStateLocked(playerId);
            if (loadedFile == null || loadedSessionKey == null || !this.persistence.writable()) return null;
            ConversationThread active = getActiveConversationLocked(state);
            return new ConversationTarget(loadedSessionKey, sessionGeneration, playerId, active.id,
                    state.selectionRevision, active.contentRevision);
        }
    }

    public boolean isCurrent(ConversationTarget target) {
        synchronized (lock) { return currentConversationLocked(target) != null; }
    }

    public List<ConversationMessageSnapshot> messages(ConversationTarget target) {
        synchronized (lock) {
            ConversationThread conversation = currentConversationLocked(target);
            if (conversation == null) throw new java.util.concurrent.CancellationException("SESSION_CHANGED");
            return conversation.messages.stream().map(message -> new ConversationMessageSnapshot(message.role, message.content)).toList();
        }
    }

    public boolean commitExchange(ConversationTarget target, UUID requestId, String user, String assistant) throws java.io.IOException {
        return commitExchange(target, requestId, user, assistant, false);
    }

    public boolean commitExchange(ConversationTarget target, UUID requestId, String user, String assistant, boolean transientObservation) throws java.io.IOException {
        synchronized (lock) {
            ConversationThread conversation = currentConversationLocked(target);
            if (conversation == null) throw new java.io.IOException("SESSION_CHANGED");
            if (conversation.completedRequests != null && conversation.completedRequests.contains(requestId.toString())) return false;
            if (user == null || user.isBlank() || assistant == null || assistant.isBlank())
                throw new java.io.IOException("Empty conversation exchange");
            int messageCount = conversation.messages.size();
            String previousTitle = conversation.title;
            boolean previousAutoTitle = conversation.autoTitle;
            long previousUpdatedAt = conversation.updatedAt;
            List<String> previousRequests = new ArrayList<>(conversation.completedRequests);
            try {
                addMessageLocked(conversation, "user", user);
                addMessageLocked(conversation, "assistant", assistant);
                if (transientObservation) {
                    conversation.messages.get(conversation.messages.size() - 2).transientObservation = true;
                    conversation.messages.get(conversation.messages.size() - 1).transientObservation = true;
                }
                if (conversation.autoTitle) {
                    conversation.title = makeConversationTitle(user);
                    conversation.autoTitle = false;
                }
                conversation.updatedAt = System.currentTimeMillis();
                if (conversation.completedRequests == null) conversation.completedRequests = new ArrayList<>();
                conversation.completedRequests.add(requestId.toString());
                while (conversation.completedRequests.size() > 128) conversation.completedRequests.remove(0);
                this.saveTransactionLocked();
                return true;
            } catch (java.io.IOException | RuntimeException error) {
                conversation.messages.subList(messageCount, conversation.messages.size()).clear();
                conversation.title = previousTitle;
                conversation.autoTitle = previousAutoTitle;
                conversation.updatedAt = previousUpdatedAt;
                conversation.completedRequests = previousRequests;
                throw error;
            }
        }
    }

    public SummaryInput summaryInput(ConversationTarget target) {
        synchronized (lock) {
            ConversationThread conversation = currentConversationLocked(target);
            if (conversation == null) return null;
            return new SummaryInput(target, conversation.messages.stream().map(message ->
                    new ConversationMessageSnapshot(message.role, message.transientObservation ? "" : message.content)).toList(),
                    conversation.summary == null ? "" : conversation.summary, conversation.summaryMessageCount);
        }
    }

    public boolean commitSummary(SummaryInput input, String summary) throws java.io.IOException {
        synchronized (lock) {
            ConversationThread conversation = currentConversationLocked(input.target());
            if (conversation == null || conversation.summaryMessageCount != input.covered()
                    || conversation.messages.size() < input.messages().size()) return false;
            String previous = conversation.summary;
            int covered = conversation.summaryMessageCount;
            conversation.summary = summary;
            conversation.summaryMessageCount = input.messages().size();
            try {
                this.saveTransactionLocked();
            } catch (java.io.IOException | RuntimeException error) {
                conversation.summary = previous;
                conversation.summaryMessageCount = covered;
                throw error;
            }
            return true;
        }
    }

    public record SummaryInput(ConversationTarget target, List<ConversationMessageSnapshot> messages, String summary, int covered) {
        public SummaryInput { messages = List.copyOf(messages); }
    }

    private ConversationThread currentConversationLocked(ConversationTarget target) {
        if (target == null || !this.persistence.writable() || loadedFile == null || target.sessionGeneration() != sessionGeneration
                || !Objects.equals(target.sessionKey(), loadedSessionKey)) return null;
        PlayerConversationState state = storeData.players.get(target.playerId().toString());
        if (state == null || state.selectionRevision != target.selectionRevision()
                || !Objects.equals(state.activeConversationId, target.conversationId())) return null;
        ConversationThread conversation = findConversationLocked(state, target.conversationId());
        return conversation != null && conversation.contentRevision == target.contentRevision() ? conversation : null;
    }

    private static void addMessageLocked(ConversationThread conversation, String role, String text) {
        ConversationMessage message = new ConversationMessage();
        message.role = role;
        message.content = text.trim();
        message.createdAt = System.currentTimeMillis();
        conversation.messages.add(message);
    }

    private PlayerConversationState ensurePlayerStateLocked(UUID playerUUID) {
        this.ensureSessionLoadedLocked();
        String playerKey = playerUUID == null ? "unknown_player" : playerUUID.toString();
        if (this.storeData.players == null) {
            this.storeData.players = new HashMap<>();
        }

        PlayerConversationState state = this.storeData.players.computeIfAbsent(playerKey, key -> new PlayerConversationState());
        this.normalizePlayerStateLocked(state);
        return state;
    }

    private void ensureSessionLoadedLocked() {
        if (this.loadedFile == null) {
            this.loadForCurrentSession();
        }
        if (this.storeData == null) {
            this.storeData = new ConversationData();
        }
    }

    private void normalizeStoreLocked() {
        if (this.storeData == null) {
            this.storeData = new ConversationData();
        }
        if (this.storeData.players == null) {
            this.storeData.players = new HashMap<>();
        }

        for (PlayerConversationState state : this.storeData.players.values()) {
            this.normalizePlayerStateLocked(state);
        }
    }

    private void normalizePlayerStateLocked(PlayerConversationState state) {
        if (state.conversations == null) {
            state.conversations = new ArrayList<>();
        }

        state.conversations.removeIf(conversation -> conversation == null || conversation.id == null || conversation.id.isBlank());
        for (ConversationThread conversation : state.conversations) {
            if (conversation.messages == null) {
                conversation.messages = new ArrayList<>();
            }
            if (conversation.title == null || conversation.title.isBlank()) {
                conversation.title = this.fallbackConversationPrefix();
            }
        }

        if (state.conversations.isEmpty()) {
            ConversationThread created = this.createConversationLocked(state);
            state.activeConversationId = created.id;
            return;
        }

        if (state.activeConversationId == null || this.findConversationLocked(state, state.activeConversationId) == null) {
            state.activeConversationId = state.conversations.get(0).id;
        }
    }

    private ConversationThread createConversationLocked(PlayerConversationState state) {
        ConversationThread conversation = new ConversationThread();
        conversation.id = UUID.randomUUID().toString();
        conversation.title = this.buildDefaultConversationTitle(state);
        conversation.autoTitle = true;
        conversation.createdAt = System.currentTimeMillis();
        conversation.updatedAt = conversation.createdAt;
        conversation.messages = new ArrayList<>();
        state.conversations.add(0, conversation);
        state.selectionRevision++;
        state.activeConversationId = conversation.id;
        return conversation;
    }

    private ConversationThread getActiveConversationLocked(PlayerConversationState state) {
        ConversationThread active = this.findConversationLocked(state, state.activeConversationId);
        if (active == null) {
            active = this.createConversationLocked(state);
        }
        return active;
    }

    private ConversationThread findConversationLocked(PlayerConversationState state, String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return null;
        }
        for (ConversationThread conversation : state.conversations) {
            if (conversationId.equals(conversation.id)) {
                return conversation;
            }
        }
        return null;
    }

    private void touchConversationLocked(PlayerConversationState state, ConversationThread conversation, boolean moveToFront) {
        conversation.updatedAt = System.currentTimeMillis();
        if (moveToFront) {
            state.conversations.remove(conversation);
            state.conversations.add(0, conversation);
        }
        state.activeConversationId = conversation.id;
    }

    private ConversationSummary toSummary(ConversationThread conversation, boolean active) {
        return new ConversationSummary(
                conversation.id,
                conversation.title,
                (conversation.messages == null ? 0 : conversation.messages.size())
                        + (conversation.importedMemory == null ? 0 : Math.max(1, conversation.importedMemory.messages().size())),
                conversation.updatedAt,
                active
        );
    }

    private int countSearchHits(ConversationThread conversation, String normalizedQuery) {
        if (normalizedQuery == null || normalizedQuery.isEmpty() || conversation == null) {
            return 0;
        }

        int hits = 0;
        if (this.containsNormalized(conversation.title, normalizedQuery)) {
            hits++;
        }
        if (conversation.messages != null) {
            for (ConversationMessage message : conversation.messages) {
                if (this.containsNormalized(message.content, normalizedQuery)) {
                    hits++;
                }
            }
        }
        if (conversation.importedMemory != null) {
            if (this.containsNormalized(conversation.importedMemory.notes(), normalizedQuery)) hits++;
            for (ImportedMemory.Message message : conversation.importedMemory.messages()) {
                if (this.containsNormalized(message.content(), normalizedQuery)) hits++;
            }
        }
        return hits;
    }

    private boolean containsNormalized(String source, String normalizedQuery) {
        return source != null && normalizedQuery != null && !normalizedQuery.isEmpty()
                && source.toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }

    private File exportConversationLocked(ConversationThread conversation) {
        if (conversation == null) {
            return null;
        }

        File exportDir = this.resolveExportDirectory();
        if (!exportDir.exists() && !exportDir.mkdirs()) {
            return null;
        }

        String fileName = this.buildExportFileName(conversation);
        File output = new File(exportDir, fileName);
        if (conversation.importedMemory != null) {
            List<ImportedMemory.Message> history = new ArrayList<>(conversation.importedMemory.messages());
            for (ConversationMessage message : conversation.messages) {
                if (("user".equals(message.role) || "assistant".equals(message.role)) && message.content != null && !message.content.isBlank()) {
                    history.add(new ImportedMemory.Message(message.role, message.content));
                }
            }
            output = new File(exportDir, fileName.substring(0, fileName.length() - 4) + ".json");
            try {
                String document = com.whitecloud233.modid.herobrine_companion.client.memory.MemoryDocumentWriter.encode(
                        conversation.title, conversation.importedMemory.notes(), history);
                Files.writeString(output.toPath(), document, StandardCharsets.UTF_8);
                return output;
            } catch (Exception e) {
                e.printStackTrace();
                return null;
            }
        }

        try (BufferedWriter writer = Files.newBufferedWriter(output.toPath(), StandardCharsets.UTF_8)) {
            writer.write("Herobrine Companion Conversation Export");
            writer.newLine();
            writer.write("Session: " + (this.loadedSessionKey == null ? "unknown" : this.loadedSessionKey));
            writer.newLine();
            writer.write("Title: " + (conversation.title == null ? this.fallbackConversationPrefix() : conversation.title));
            writer.newLine();
            writer.write("Created: " + this.formatTimestamp(conversation.createdAt));
            writer.newLine();
            writer.write("Updated: " + this.formatTimestamp(conversation.updatedAt));
            writer.newLine();
            writer.newLine();
            writer.write("Messages");
            writer.newLine();
            writer.write("========");
            writer.newLine();

            if (conversation.messages == null || conversation.messages.isEmpty()) {
                writer.write("(No messages)");
                writer.newLine();
            } else {
                for (ConversationMessage message : conversation.messages) {
                    writer.write("[" + this.formatTimestamp(message.createdAt) + "] " + this.formatRoleLabel(message.role) + ":");
                    writer.newLine();
                    writer.write(message.content == null ? "" : message.content);
                    writer.newLine();
                    writer.newLine();
                }
            }
            return output;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    private File resolveExportDirectory() {
        return environment.exportDirectory().toFile();
    }

    private String buildExportFileName(ConversationThread conversation) {
        String timestamp = EXPORT_FILE_TIME.format(Instant.ofEpochMilli(Math.max(System.currentTimeMillis(), conversation.updatedAt)).atZone(ZoneId.systemDefault()));
        String safeTitle = this.sanitizeFileName(conversation.title == null || conversation.title.isBlank()
                ? this.fallbackConversationPrefix()
                : conversation.title);
        return timestamp + "_" + safeTitle + ".txt";
    }

    private String sanitizeFileName(String input) {
        String sanitized = (input == null ? "conversation" : input)
                .replaceAll("[\\\\/:*?\"<>|]", "_")
                .replaceAll("\\s+", "_")
                .replaceAll("_+", "_")
                .trim();
        if (sanitized.isBlank()) {
            return "conversation";
        }
        return sanitized.length() > 48 ? sanitized.substring(0, 48) : sanitized;
    }

    private String formatTimestamp(long timestamp) {
        long safeTimestamp = timestamp > 0 ? timestamp : System.currentTimeMillis();
        return EXPORT_LINE_TIME.format(Instant.ofEpochMilli(safeTimestamp).atZone(ZoneId.systemDefault()));
    }

    private String formatRoleLabel(String role) {
        if (role == null) {
            return "User";
        }
        return switch (role.toLowerCase(Locale.ROOT)) {
            case "assistant" -> "Herobrine";
            case "system" -> "System";
            default -> "Player";
        };
    }

    private String buildDefaultConversationTitle(PlayerConversationState state) {
        String prefix = this.fallbackConversationPrefix();
        int nextIndex = 1;
        if (state != null && state.conversations != null) {
            for (ConversationThread conversation : state.conversations) {
                String title = conversation.title == null ? "" : conversation.title.trim();
                if (title.startsWith(prefix + " ")) {
                    String suffix = title.substring((prefix + " ").length()).trim();
                    try {
                        nextIndex = Math.max(nextIndex, Integer.parseInt(suffix) + 1);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        return prefix + " " + nextIndex;
    }

    private String fallbackConversationPrefix() { return environment.defaultTitle(); }

    private String makeConversationTitle(String content) {
        String normalized = content.replaceAll("\\s+", " ").trim();
        if (normalized.isEmpty()) {
            return this.fallbackConversationPrefix();
        }
        int maxLength = 24;
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return normalized.substring(0, maxLength - 1).trim() + "…";
    }

    private String resolveSessionKey() { return environment.sessionKey(); }

    private File resolveSessionFile(String sessionKey) { return environment.sessionFile(sessionKey).toFile(); }

    private void saveTransactionLocked() throws IOException {
        try {
            this.persistence.save(this.storeData);
        } catch (IOException e) {
            this.environment.reportStorageEvent(new ConversationStorageEvent(
                    ConversationStorageEvent.Kind.SAVE_FAILED, this.persistence.file(), null, e));
            throw e;
        }
    }

    private void saveLocked() {
        if (this.loadedFile == null || !this.persistence.writable()) return;
        try {
            this.saveTransactionLocked();
        } catch (IOException ignored) {
            // Session and UI operations report failures without propagating into game event dispatch.
        }
    }

    public static final class ConversationSummary {
        private final String id;
        private final String title;
        private final int messageCount;
        private final long updatedAt;
        private final boolean active;

        public ConversationSummary(String id, String title, int messageCount, long updatedAt, boolean active) {
            this.id = id;
            this.title = title;
            this.messageCount = messageCount;
            this.updatedAt = updatedAt;
            this.active = active;
        }

        public String id() {
            return this.id;
        }

        public String title() {
            return this.title;
        }

        public int messageCount() {
            return this.messageCount;
        }

        public long updatedAt() {
            return this.updatedAt;
        }

        public boolean active() {
            return this.active;
        }
    }

    public static final class ConversationMessageSnapshot {
        private final String role;
        private final String content;

        public ConversationMessageSnapshot(String role, String content) {
            this.role = role;
            this.content = content;
        }

        public String role() {
            return this.role;
        }

        public String content() {
            return this.content;
        }
    }

    public static final class ConversationSearchResult {
        private final ConversationSummary summary;
        private final int matchCount;

        public ConversationSearchResult(ConversationSummary summary, int matchCount) {
            this.summary = summary;
            this.matchCount = matchCount;
        }

        public ConversationSummary summary() {
            return this.summary;
        }

        public int matchCount() {
            return this.matchCount;
        }
    }
}



