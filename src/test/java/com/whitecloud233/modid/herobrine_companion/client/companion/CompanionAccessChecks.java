package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.whitecloud233.modid.herobrine_companion.client.companion.access.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class CompanionAccessChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("hc-access-checks-");
        try {
            Path reads = Files.createDirectory(directory.resolve("read"));
            Path writes = Files.createDirectory(directory.resolve("journal"));
            Path source = Files.writeString(reads.resolve("hello.txt"), "你好，Herobrine。\nThis is approved text.");
            Path outside = Files.writeString(directory.resolve("outside.txt"), "must not be read");
            ExternalAccessPolicy policy = new ExternalAccessPolicy();
            AuthorizedDocumentReader reader = new AuthorizedDocumentReader(policy);
            reject(() -> reader.read(source));
            policy.allowRead(reads);
            var preview = reader.read(source);
            check(preview.text().contains("你好") && preview.label().equals("hello.txt"), "Allowed UTF-8 document is read without exposing full path");
            reject(() -> reader.read(outside));
            reject(() -> reader.read(reads.resolve("../outside.txt")));
            Path sensitive = Files.writeString(reads.resolve("api_key.json"), "private");
            reject(() -> reader.read(sensitive));
            Path binary = Files.write(reads.resolve("binary.txt"), new byte[]{0, 1, 2});
            reject(() -> reader.read(binary));
            Path badUtf8 = Files.write(reads.resolve("bad.txt"), new byte[]{(byte) 0xC0, (byte) 0xAF});
            reject(() -> reader.read(badUtf8));
            policy.revokeReads();
            check(!policy.current(preview.permissionRevision()), "Revocation invalidates earlier previews");
            reject(() -> reader.read(source));
            reject(() -> policy.allowRead(directory.getRoot()));
            policy.allowRead(reads);
            try {
                Path link = reads.resolve("linked.txt");
                Files.createSymbolicLink(link, outside);
                reject(() -> reader.read(link));
            } catch (UnsupportedOperationException | java.nio.file.FileSystemException unsupported) {
                System.out.println("CompanionAccessChecks: symbolic-link setup unavailable; traversal checks still ran");
            }
            var docx = DocumentTextExtractor.extract("a.docx", zip("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body><w:p><w:r><w:t>Hello 文档</w:t></w:r></w:p></w:body></w:document>"));
            check(docx.value().contains("Hello 文档"), "DOCX body text extracted");
            reject(() -> DocumentTextExtractor.extract("a.docx", zip("<!DOCTYPE x [<!ENTITY e SYSTEM 'file:///never-read'>]><x>&e;</x>")));
            reject(() -> DocumentTextExtractor.extract("a.pdf", new byte[10]));
            reject(() -> DocumentTextExtractor.extract("a.txt", new byte[DocumentTextExtractor.MAX_FILE_BYTES + 1]));
            check(DocumentTextExtractor.extract("a.md", "a".repeat(30_000).getBytes(StandardCharsets.UTF_8)).truncated(), "Large text is explicitly truncated");

            CompanionJournalWriter writer = new CompanionJournalWriter(policy);
            Instant now = Instant.parse("2026-11-10T10:00:00Z");
            reject(() -> writer.write("message", "hello", now, false));
            policy.allowOutput(writes);
            Path keep = Files.writeString(writes.resolve("keep.txt"), "unchanged");
            reject(() -> writer.write("diary", "automatic", now, true));
            policy.diary(true);
            Path first = writer.write("diary", "First journal", now, true);
            Path second = writer.write("message", "Second note", now, false);
            check(!first.equals(second) && Files.readString(first).contains("First journal"), "Entries get unique names");
            check(Files.readString(keep).equals("unchanged"), "Existing player files remain unchanged");
            for (int i = 2; i < 12; i++) writer.write("diary", "entry", now, true);
            reject(() -> writer.write("diary", "overflow", now, true));
            policy.revokeAll();
            reject(() -> writer.write("message", "revoked", now.plusSeconds(3600), false));
            check(policy.snapshot().captureRegion() == null && policy.snapshot().readRoots().isEmpty(), "Revoke all clears independent scopes");
            policy.capture(new ExternalAccessPolicy.Region(-1920, 0, 100, 100));
            check(policy.snapshot().captureRegion().x() == -1920, "Negative display coordinates are supported");
            int[] pixels = {0x00112233, 0x00445566, 0x00778899, 0x00AABBCC};
            var image = DesktopRegionCapture.encode(pixels, 2, 2, policy.snapshot().revision());
            check(image.png().length > 0 && image.argb()[0] == 0xFF112233, "Synthetic capture encodes image in memory without a screenshot or disk write");
        } finally {
            try (var paths = Files.walk(directory)) { for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(path); }
        }
        System.out.println("CompanionAccessChecks: " + checks + " checks passed");
    }

    private static byte[] zip(String text) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("word/document.xml")); zip.write(text.getBytes(StandardCharsets.UTF_8)); zip.closeEntry();
        }
        return bytes.toByteArray();
    }
    private interface Action { void run() throws Exception; }
    private static void reject(Action action) throws Exception {
        try { action.run(); } catch (IOException expected) { checks++; return; }
        throw new AssertionError("Unauthorized or invalid operation accepted");
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
