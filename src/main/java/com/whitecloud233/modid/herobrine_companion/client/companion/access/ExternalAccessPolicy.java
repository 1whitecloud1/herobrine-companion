package com.whitecloud233.modid.herobrine_companion.client.companion.access;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ExternalAccessPolicy {
    public record Region(int x, int y, int width, int height) {
        public Region {
            if (width < 16 || height < 16 || width > 8192 || height > 8192 || (long) width * height > 20_000_000L)
                throw new IllegalArgumentException("Invalid capture region");
            Math.addExact(x, width);
            Math.addExact(y, height);
        }
    }

    public record Snapshot(long revision, List<Path> readRoots, Path outputDirectory, boolean diary, Region captureRegion) {
        public Snapshot { readRoots = List.copyOf(readRoots); }
    }

    private final List<Path> readRoots = new ArrayList<>();
    private Path output;
    private boolean diary;
    private Region capture;
    private long revision;
    private long journalWindow;
    private int journalWrites;

    public synchronized Snapshot snapshot() { return new Snapshot(revision, readRoots, output, diary, capture); }
    public synchronized boolean current(long expected) { return expected == revision; }

    public synchronized void allowRead(Path directory) throws IOException {
        Path actual = AccessPaths.directory(directory);
        if (readRoots.contains(actual)) return;
        if (readRoots.size() >= 8) throw new IOException("At most eight read directories are allowed");
        readRoots.add(actual);
        revision++;
    }

    public synchronized void allowOutput(Path directory) throws IOException {
        output = AccessPaths.directory(directory);
        diary = false;
        revision++;
    }

    public synchronized void diary(boolean enabled) {
        diary = enabled && output != null;
        revision++;
    }

    public synchronized void capture(Region region) { capture = region; revision++; }
    public synchronized void revokeReads() { readRoots.clear(); revision++; }
    public synchronized void revokeOutput() { output = null; diary = false; revision++; }
    public synchronized void revokeAll() { readRoots.clear(); output = null; diary = false; capture = null; revision++; }

    public synchronized <T> T withPermission(long expected, CheckedOperation<T> operation) throws IOException {
        if (!current(expected)) throw new IOException("Permission changed; preview again");
        return operation.run(snapshot());
    }

    public synchronized void checkJournalBudget(long nowMillis) throws IOException {
        if (journalWindow == 0 || nowMillis - journalWindow >= 3_600_000L) { journalWindow = nowMillis; journalWrites = 0; }
        if (journalWrites >= 12) throw new IOException("At most twelve companion files can be created per hour");
    }

    public synchronized void recordJournalWrite() { journalWrites++; }

    @FunctionalInterface public interface CheckedOperation<T> { T run(Snapshot snapshot) throws IOException; }
}
