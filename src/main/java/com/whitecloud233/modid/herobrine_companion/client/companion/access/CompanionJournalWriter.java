package com.whitecloud233.modid.herobrine_companion.client.companion.access;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

public final class CompanionJournalWriter {
    private final ExternalAccessPolicy policy;

    public CompanionJournalWriter(ExternalAccessPolicy policy) { this.policy = policy; }

    public Path write(String kind, String text, Instant now, boolean automatic) throws IOException {
        var snapshot = policy.snapshot();
        if (snapshot.outputDirectory() == null || (automatic && !snapshot.diary())) throw new IOException("Journal permission is disabled");
        if (text == null || text.isBlank() || text.length() > 16_384) throw new IOException("Invalid journal length");
        return policy.withPermission(snapshot.revision(), current -> {
            Path directory = AccessPaths.outputDirectory(current.outputDirectory());
            policy.checkJournalBudget(now.toEpochMilli());
            try (var files = Files.newDirectoryStream(directory, "Herobrine-*.txt")) {
                int count = 0, recent = 0;
                for (Path file : files) {
                    if (++count >= 512) throw new IOException("Companion journal directory reached its 512-file limit");
                    long modified = Files.getLastModifiedTime(file, java.nio.file.LinkOption.NOFOLLOW_LINKS).toMillis();
                    if (modified >= now.toEpochMilli() - 3_600_000L && ++recent >= 12)
                        throw new IOException("Companion journal already contains twelve recent entries");
                }
            }
            String date = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss").withZone(ZoneId.systemDefault()).format(now);
            String category = kind.equals("diary") ? "diary" : "message";
            Path output = directory.resolve("Herobrine-" + category + "-" + date + "-" + UUID.randomUUID().toString().substring(0, 8) + ".txt");
            String body = "Herobrine\n" + DateTimeFormatter.ISO_OFFSET_DATE_TIME.withZone(ZoneId.systemDefault()).format(now)
                    + "\n\n" + text.replace("\u0000", "") + "\n";
            // CREATE_NEW never replaces a player's existing file, including a link placed at the target name.
            Files.writeString(output, body, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            policy.recordJournalWrite();
            return output;
        });
    }
}
