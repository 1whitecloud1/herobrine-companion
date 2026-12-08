package com.whitecloud233.modid.herobrine_companion.client.memory;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Write and flush a same-directory temporary file before replacing the destination. */
public final class ConversationFileWriter {
    private ConversationFileWriter() { }

    public static void write(Path destination, String json) throws IOException {
        write(destination, json, false);
    }

    public static void writeWithBackup(Path destination, String json) throws IOException {
        write(destination, json, true);
    }

    public static Path backup(Path destination) {
        return destination.resolveSibling(destination.getFileName() + ".bak");
    }

    private static void write(Path destination, String json, boolean preservePrevious) throws IOException {
        Path absolute = destination.toAbsolutePath();
        Files.createDirectories(absolute.getParent());
        Path temporary = Files.createTempFile(absolute.getParent(), absolute.getFileName().toString(), ".tmp");
        try {
            ByteBuffer bytes = StandardCharsets.UTF_8.encode(json);
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) {
                while (bytes.hasRemaining()) channel.write(bytes);
                channel.force(true);
            }
            if (preservePrevious && Files.exists(absolute)) copyBackup(absolute);
            replace(temporary, absolute);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void copyBackup(Path source) throws IOException {
        Path temporary = Files.createTempFile(source.getParent(), source.getFileName().toString(), ".bak.tmp");
        try {
            Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING);
            try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.WRITE)) { channel.force(true); }
            replace(temporary, backup(source));
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void replace(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
