package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

final class ConversationPersistence {
    private final ConversationJsonCodec codec = new ConversationJsonCodec();
    private final Consumer<ConversationStorageEvent> events;
    private Path file;
    private boolean writable;
    private String savedJson;

    ConversationPersistence(Consumer<ConversationStorageEvent> events) { this.events = events; }

    ConversationData open(Path destination) throws IOException {
        file = destination;
        writable = false;
        savedJson = null;
        if (!Files.exists(file)) {
            ConversationData empty = new ConversationData();
            Optional<ConversationData> backup = readBackup();
            if (backup.isPresent()) return restore(backup.get(), ConversationStorageEvent.Kind.RESTORED_BACKUP, null);
            writable = true;
            return empty;
        }
        byte[] bytes = Files.readAllBytes(file);
        try {
            ConversationData loaded = codec.decode(bytes);
            savedJson = codec.encode(loaded);
            writable = true;
            return loaded;
        } catch (IOException invalid) {
            Optional<ConversationData> backup = readBackup();
            if (backup.isPresent()) return restore(backup.get(), ConversationStorageEvent.Kind.RESTORED_BACKUP, invalid);
            Optional<ConversationData> recovered = codec.recover(bytes);
            if (recovered.isPresent()) return restore(recovered.get(), ConversationStorageEvent.Kind.REPAIRED, invalid);
            return restore(new ConversationData(), ConversationStorageEvent.Kind.RESET_CORRUPT, invalid);
        }
    }

    void save(ConversationData data) throws IOException {
        if (file == null) return;
        if (!writable) throw new IOException("Conversation storage could not be opened: " + file);
        String json = codec.encode(data);
        if (json.equals(savedJson)) return;
        ConversationFileWriter.writeWithBackup(file, json);
        savedJson = json;
    }

    void close() {
        file = null;
        writable = false;
        savedJson = null;
    }

    boolean writable() { return writable; }

    Path file() { return file; }

    private Optional<ConversationData> readBackup() throws IOException {
        Path backup = ConversationFileWriter.backup(file);
        if (!Files.exists(backup)) return Optional.empty();
        byte[] bytes = Files.readAllBytes(backup);
        try {
            return Optional.of(codec.decode(bytes));
        } catch (IOException invalid) {
            return Optional.empty();
        }
    }

    private ConversationData restore(ConversationData data, ConversationStorageEvent.Kind kind, IOException failure) throws IOException {
        Path preserved = null;
        if (Files.exists(file)) {
            preserved = file.resolveSibling(file.getFileName() + ".corrupt-" + UUID.randomUUID() + ".json");
            Files.copy(file, preserved, StandardCopyOption.COPY_ATTRIBUTES);
        }
        String json = codec.encode(data);
        ConversationFileWriter.write(file, json);
        savedJson = json;
        writable = true;
        events.accept(new ConversationStorageEvent(kind, file, preserved, failure));
        return data;
    }
}
