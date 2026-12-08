package com.whitecloud233.modid.herobrine_companion.client.service;

import com.google.gson.JsonParser;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;
import com.whitecloud233.modid.herobrine_companion.client.memory.ImportedMemory;
import com.whitecloud233.modid.herobrine_companion.client.memory.MemoryImportParser;
import com.whitecloud233.modid.herobrine_companion.client.memory.MemoryImportService;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ConversationPersistenceChecks {
    private static final UUID OWNER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static int checks;

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("hc-conversation-persistence-");
        try {
            incompleteTail(directory.resolve("tail"));
            backup(directory.resolve("backup"));
            corruptReset(directory.resolve("corrupt"));
            unavailablePath(directory.resolve("io"));
            largeRoundTrip(directory.resolve("large"));
            legacyEncoding(directory.resolve("legacy"));
            invalidSyntax(directory.resolve("syntax"));
            exactTailRecovery(directory.resolve("exact"));
            backupPreference(directory.resolve("preferred"));
            System.out.println("ConversationPersistenceChecks: " + checks + " checks passed");
        } finally {
            try (var paths = Files.walk(directory)) {
                for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void incompleteTail(Path directory) throws Exception {
        Environment environment = new Environment(directory);
        Files.createDirectories(directory);
        String prefix = "{\"players\":{\"" + OWNER + "\":{\"activeConversationId\":\"old\",\"conversations\":["
                + "{\"id\":\"old\",\"title\":\"Old chat\",\"messages\":["
                + "{\"role\":\"user\",\"content\":\"complete question\"},"
                + "{\"role\":\"assistant\",\"content\":\"complete reply\"},"
                + "{\"role\":\"user\",\"content\":\"unfinished";
        String damaged = prefix + "\u0000".repeat(128);
        Files.writeString(environment.file(), damaged, StandardCharsets.UTF_8);
        ConversationStore store = new ConversationStore(environment);
        store.loadForCurrentSession();
        check(environment.events.size() == 1 && environment.events.get(0).kind() == ConversationStorageEvent.Kind.REPAIRED,
                "Truncated tail was not reported as recovery");
        check(Files.readString(environment.events.get(0).preservedFile()).equals(damaged), "Tail recovery did not preserve the original bytes");
        check(store.ensureActiveConversation(OWNER).id().equals("old"), "Recovered conversation identity changed");
        check(store.getActiveConversationMessages(OWNER).size() == 2, "An unfinished message was invented or a complete message was lost");
        check(store.getActiveConversationMessages(OWNER).get(1).content().equals("complete reply"), "Completed tail message changed");
        store.commitExchange(store.captureTarget(OWNER), UUID.randomUUID(), "new question", "new reply");
        store.saveAndClearSession();
        store.loadForCurrentSession();
        check(store.getActiveConversationMessages(OWNER).size() == 4, "Chat after tail recovery did not persist");
        check(environment.events.size() == 1, "A repaired file was reported again on ordinary reload");
    }

    private static void backup(Path directory) throws Exception {
        Environment environment = new Environment(directory);
        ConversationStore store = new ConversationStore(environment);
        store.loadForCurrentSession();
        var target = store.captureTarget(OWNER);
        store.commitExchange(target, UUID.randomUUID(), "question one", "answer one");
        String previous = Files.readString(environment.file());
        store.commitExchange(target, UUID.randomUUID(), "question two", "answer two");
        Path backup = ConversationFileWriter.backup(environment.file());
        check(Files.readString(backup).equals(previous), "Backup is not the previous committed snapshot");
        byte[] backupBefore = Files.readAllBytes(backup);
        store.ensureActiveConversation(OWNER);
        store.listConversations(OWNER);
        store.saveAndClearSession();
        check(java.util.Arrays.equals(Files.readAllBytes(backup), backupBefore), "No-op operations rotated away the previous backup");
        String damaged = "not a conversation\u0000";
        Files.writeString(environment.file(), damaged);
        store.loadForCurrentSession();
        check(environment.events.size() == 1 && environment.events.get(0).kind() == ConversationStorageEvent.Kind.RESTORED_BACKUP,
                "Valid backup was not selected");
        check(Files.readString(environment.events.get(0).preservedFile()).equals(damaged), "Backup recovery discarded the damaged source");
        check(store.getActiveConversationMessages(OWNER).size() == 2 && store.ensureActiveConversation(OWNER).id().equals(target.conversationId()),
                "Backup recovery lost identity or restored incorrect history");
        store.commitExchange(store.captureTarget(OWNER), UUID.randomUUID(), "after recovery", "saved reply");
        store.saveAndClearSession();
        store.loadForCurrentSession();
        check(store.getActiveConversationMessages(OWNER).size() == 4, "Backup recovery left persistence disabled");
        store.saveAndClearSession();
        Files.delete(environment.file());
        store.loadForCurrentSession();
        check(store.ensureActiveConversation(OWNER).id().equals(target.conversationId()), "Missing primary did not recover the existing backup");
    }

    private static void corruptReset(Path directory) throws Exception {
        Environment environment = new Environment(directory);
        Files.createDirectories(directory);
        String damaged = "{broken-original-file";
        Files.writeString(environment.file(), damaged);
        ConversationStore store = new ConversationStore(environment);
        store.loadForCurrentSession();
        check(environment.events.get(0).kind() == ConversationStorageEvent.Kind.RESET_CORRUPT, "Unrecoverable source was not reported");
        check(Files.readString(environment.events.get(0).preservedFile()).equals(damaged), "Unrecoverable source was not preserved");
        var target = store.captureTarget(OWNER);
        check(target != null, "Unrecoverable source still locks new conversations");
        store.commitExchange(target, UUID.randomUUID(), "question", "answer");
        store.saveAndClearSession();
        store.loadForCurrentSession();
        check(store.getActiveConversationMessages(OWNER).size() == 2, "Fresh history after an unrecoverable source was not saved");
    }

    private static void unavailablePath(Path directory) throws Exception {
        Environment environment = new Environment(directory);
        Files.createDirectories(environment.file());
        Files.writeString(environment.file().resolve("keep"), "keep");
        ConversationStore store = new ConversationStore(environment);
        store.loadForCurrentSession();
        check(environment.events.size() == 1 && environment.events.get(0).kind() == ConversationStorageEvent.Kind.LOAD_FAILED,
                "A filesystem error was confused with invalid JSON");
        check(store.captureTarget(OWNER) == null, "Unavailable filesystem path allowed persistent chat");
        check(Files.readString(environment.file().resolve("keep")).equals("keep"), "Load failure altered the existing path");
        Files.delete(environment.file().resolve("keep"));
        Files.delete(environment.file());
        store.loadForCurrentSession();
        check(store.captureTarget(OWNER) != null, "Reopening a corrected path did not resume chat");
        store.ensureActiveConversation(OWNER);
        Path current = directory.resolve("preserved-valid.json");
        Files.move(environment.file(), current);
        Files.createDirectories(environment.file());
        Files.writeString(environment.file().resolve("keep"), "keep");
        store.createConversation(OWNER);
        check(environment.events.get(environment.events.size() - 1).kind() == ConversationStorageEvent.Kind.SAVE_FAILED,
                "Ordinary save errors remain invisible");
        check(Files.readString(environment.file().resolve("keep")).equals("keep"), "Failed save damaged the destination");
    }

    private static void largeRoundTrip(Path directory) throws Exception {
        Environment environment = new Environment(directory);
        ConversationStore store = new ConversationStore(environment);
        store.loadForCurrentSession();
        String oldId = store.ensureActiveConversation(OWNER).id();
        String content = "旧记忆\n".repeat(150_000);
        store.appendMessage(OWNER, "user", content, false);
        ImportedMemory exported = MemoryImportService.read(store.exportActiveConversation(OWNER).toPath());
        check(exported.messages().get(0).content().equals(content.trim()), "Large native text export cannot be reimported");
        ImportedMemory direct = MemoryImportService.read(environment.file());
        check(direct.messages().get(0).content().equals(content.trim()), "Raw one-player storage cannot be imported");
        store.importMemory(store.captureImportTarget(OWNER), exported);
        store.appendMessage(OWNER, "assistant", "new reply", false);
        ImportedMemory again = MemoryImportService.read(store.exportActiveConversation(OWNER).toPath());
        check(again.messages().size() == 2 && again.messages().get(0).content().equals(content.trim()), "Large imported conversation export lost history");
        store.saveAndClearSession();
        store.loadForCurrentSession();
        check(store.getActiveImportedMemory(OWNER).equals(exported), "Large imported memory did not survive reload");
        check(store.listConversations(OWNER).size() == 2, "Large import overwrote the original conversation");
        store.setActiveConversation(OWNER, oldId);
        check(store.getActiveConversationMessages(OWNER).get(0).content().equals(content.trim()), "Large import damaged original live history");
        var root = JsonParser.parseString(Files.readString(environment.file())).getAsJsonObject();
        root.getAsJsonObject("players").add(UUID.randomUUID().toString(), root.getAsJsonObject("players").get(OWNER.toString()).deepCopy());
        try { MemoryImportParser.parse(root.toString(), "multiple"); throw new AssertionError("Ambiguous player file was imported"); }
        catch (IllegalArgumentException expected) { checks++; }
    }

    private static void legacyEncoding(Path directory) throws Exception {
        Environment environment = new Environment(directory);
        Files.createDirectories(directory);
        String json = "{\"players\":{\"" + OWNER + "\":{\"activeConversationId\":\"old\",\"conversations\":["
                + "{\"id\":\"old\",\"title\":\"旧旅程\",\"messages\":[{\"role\":\"user\",\"content\":\"住在河边\"}]}]}}}";
        Files.write(environment.file(), json.getBytes(Charset.forName("GB18030")));
        ConversationStore store = new ConversationStore(environment);
        store.loadForCurrentSession();
        check(store.getActiveConversationTitle(OWNER).equals("旧旅程") && store.getActiveConversationMessages(OWNER).get(0).content().equals("住在河边"),
                "Legacy GB18030 history is no longer readable");
    }

    private static void invalidSyntax(Path directory) throws Exception {
        Environment environment = new Environment(directory);
        Files.createDirectories(directory);
        String damaged = "{\"players\":{\"" + OWNER + "\":{\"activeConversationId\":\"old\",\"conversations\":["
                + "{\"id\":\"old\",\"messages\":[{\"role\":\"user\",\"content\":\"before\"},BAD] }]}}}";
        Files.writeString(environment.file(), damaged);
        ConversationStore store = new ConversationStore(environment);
        store.loadForCurrentSession();
        check(environment.events.get(0).kind() == ConversationStorageEvent.Kind.RESET_CORRUPT,
                "Interior syntax corruption was treated as a recoverable EOF");
        check(Files.readString(environment.events.get(0).preservedFile()).equals(damaged), "Interior corruption source was not preserved");
    }

    private static void exactTailRecovery(Path directory) throws Exception {
        String valid = "{\"players\":{\"" + OWNER + "\":{\"activeConversationId\":\"old\",\"conversations\":["
                + "{\"id\":\"old\",\"title\":\"Old chat\",\"messages\":[{\"role\":\"user\",\"content\":\"complete\"}]}]}}}";
        for (int missing = 1; missing <= 5; missing++) {
            Environment environment = new Environment(directory.resolve("missing-" + missing));
            Files.createDirectories(environment.file().getParent());
            String damaged = valid.substring(0, valid.length() - missing);
            Files.writeString(environment.file(), damaged);
            ConversationStore store = new ConversationStore(environment);
            store.loadForCurrentSession();
            check(environment.events.get(0).kind() == ConversationStorageEvent.Kind.REPAIRED, "Missing closing delimiters were not recovered");
            check(store.getActiveConversationMessages(OWNER).size() == 1
                    && store.getActiveConversationMessages(OWNER).get(0).content().equals("complete"), "Closing delimiter recovery changed completed content");
        }
        Environment zeros = new Environment(directory.resolve("zeros"));
        Files.createDirectories(zeros.file().getParent());
        Files.writeString(zeros.file(), valid + "\u0000".repeat(64));
        ConversationStore zeroStore = new ConversationStore(zeros);
        zeroStore.loadForCurrentSession();
        check(zeros.events.get(0).kind() == ConversationStorageEvent.Kind.REPAIRED
                && zeroStore.getActiveConversationMessages(OWNER).get(0).content().equals("complete"), "NUL-only tail was not recovered");
        Environment spaces = new Environment(directory.resolve("spaces"));
        Files.createDirectories(spaces.file().getParent());
        Files.writeString(spaces.file(), valid + "\n\n" + " ".repeat(64));
        ConversationStore spaceStore = new ConversationStore(spaces);
        spaceStore.loadForCurrentSession();
        check(spaces.events.isEmpty() && spaceStore.getActiveConversationMessages(OWNER).size() == 1, "Ordinary trailing whitespace was treated as damage");
    }

    private static void backupPreference(Path directory) throws Exception {
        Environment environment = new Environment(directory);
        Files.createDirectories(directory);
        String valid = "{\"players\":{\"" + OWNER + "\":{\"activeConversationId\":\"old\",\"conversations\":["
                + "{\"id\":\"old\",\"title\":\"Old chat\",\"messages\":[{\"role\":\"user\",\"content\":\"complete\"}]}]}}}";
        Files.writeString(ConversationFileWriter.backup(environment.file()), valid);
        String damaged = valid.substring(0, valid.length() - 3);
        Files.writeString(environment.file(), damaged);
        ConversationStore store = new ConversationStore(environment);
        store.loadForCurrentSession();
        check(environment.events.get(0).kind() == ConversationStorageEvent.Kind.RESTORED_BACKUP, "A known committed backup must precede partial recovery");
        check(store.getActiveConversationMessages(OWNER).get(0).content().equals("complete"), "Backup preference lost committed content");
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }

    private static final class Environment implements ConversationEnvironment {
        private final Path root;
        private final List<ConversationStorageEvent> events = new ArrayList<>();
        private Environment(Path root) { this.root = root; }
        private Path file() { return sessionFile(sessionKey()); }
        @Override public String sessionKey() { return "world"; }
        @Override public Path sessionFile(String key) { return root.resolve(key + ".json"); }
        @Override public Path exportDirectory() { return root.resolve("exports"); }
        @Override public String defaultTitle() { return "Conversation"; }
        @Override public void reportStorageEvent(ConversationStorageEvent event) { events.add(event); }
    }
}
