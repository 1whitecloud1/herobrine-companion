package com.whitecloud233.modid.herobrine_companion.client.companion.access;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;

public final class AuthorizedDocumentReader {
    public record Preview(String label, String text, boolean truncated, long permissionRevision) { }
    private final ExternalAccessPolicy policy;

    public AuthorizedDocumentReader(ExternalAccessPolicy policy) { this.policy = policy; }

    public Preview read(Path requested) throws IOException {
        var snapshot = policy.snapshot();
        Path file = AccessPaths.readable(requested, snapshot.readRoots());
        long size = Files.size(file);
        if (size > DocumentTextExtractor.MAX_FILE_BYTES) throw new IOException("Document exceeds 2 MiB");
        byte[] bytes;
        try (SeekableByteChannel channel = Files.newByteChannel(file, Set.of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS))) {
            ByteBuffer buffer = ByteBuffer.allocate(DocumentTextExtractor.MAX_FILE_BYTES + 1);
            while (buffer.hasRemaining() && channel.read(buffer) > 0) { }
            if (buffer.position() > DocumentTextExtractor.MAX_FILE_BYTES) throw new IOException("Document grew beyond limit");
            bytes = new byte[buffer.position()];
            buffer.flip(); buffer.get(bytes);
        }
        if (!policy.current(snapshot.revision())) throw new IOException("Permission was revoked during reading");
        AccessPaths.readable(file, policy.snapshot().readRoots());
        var text = DocumentTextExtractor.extract(file.getFileName().toString(), bytes);
        return new Preview(file.getFileName().toString(), text.value(), text.truncated(), snapshot.revision());
    }
}
