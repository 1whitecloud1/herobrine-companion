package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.whitecloud233.modid.herobrine_companion.client.companion.time.CompanionSchedule;
import com.whitecloud233.modid.herobrine_companion.client.companion.time.PlayHistoryStore;
import com.whitecloud233.modid.herobrine_companion.client.companion.time.PlaySessionClock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

public final class CompanionTimeChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        check(PlaytimeTracker.get().snapshot() != null, "Tracker publishes an empty snapshot before the first world starts");
        PlaySessionClock clock = new PlaySessionClock(PlaySessionClock.Saved.EMPTY, 1_000_000, 0);
        clock.update(1_001_000, 1_000_000_000L);
        check(clock.snapshot().sessionMillis() == 1000 && !clock.snapshot().offlineKnown(), "First visit measures monotonic time only");
        clock.update(8_000_000, 2_000_000_000L);
        check(clock.snapshot().sessionMillis() == 2000, "Wall-clock advance is not counted as playtime");
        clock.update(500_000, 3_000_000_000L);
        check(clock.snapshot().estimated(), "Backward clock changes are flagged");
        clock.update(900_000, 360_000_000_000L);
        check(clock.snapshot().sessionMillis() == 3000, "Long suspension is not counted as active connection time");
        var saved = clock.stop(901_000, 361_000_000_000L);
        check(saved.totalMillis() == 4000 && !saved.active() && saved.lastLogoutMillis() == 901_000, "Normal logout persists final time");
        clock.update(999_000, 400_000_000_000L);
        check(clock.snapshot().sessionMillis() == 4000, "Stopped clocks do not keep running");
        var next = new PlaySessionClock(saved, 961_000, 0);
        check(next.snapshot().previousOfflineMillis() == 60_000 && next.snapshot().totalMillis() == 4000, "Next login computes offline interval and preserves total");
        var crashed = new PlaySessionClock(new PlaySessionClock.Saved(900, 1000, 0, true), 5000, 0);
        check(crashed.snapshot().estimated() && crashed.snapshot().previousOfflineMillis() == 4000, "Unclean exit uses last checkpoint and marks estimate");
        var backwards = new PlaySessionClock(new PlaySessionClock.Saved(0, 9000, 9000, false), 1000, 0);
        check(backwards.snapshot().estimated() && backwards.snapshot().previousOfflineMillis() == 0, "Offline duration never becomes negative");

        CompanionSchedule schedule = new CompanionSchedule(0);
        check(schedule.poll(9_000_000_000L, 15, true, true) == null, "Greeting waits for world readiness");
        check(schedule.poll(10_000_000_000L, 15, true, false) == null, "Busy or absent Hero suppresses greeting");
        check("welcome".equals(schedule.poll(11_000_000_000L, 15, true, true)), "One welcome after readiness");
        check(schedule.poll(12_000_000_000L, 15, true, true) == null, "Welcome is not repeated");
        check("periodic".equals(schedule.poll(4_000_000_000_000L, 15, true, true)), "A long delay produces only one notice");
        check(schedule.poll(4_000_000_000_001L, 15, true, true) == null, "No catch-up burst");
        check(schedule.poll(4_000_000_000_002L, 0, true, true) == null, "Zero interval disables periodic notices");

        Path directory = Files.createTempDirectory("hc-time-checks-");
        try {
            PlayHistoryStore store = new PlayHistoryStore(directory);
            UUID player = UUID.randomUUID();
            check(store.load(player).equals(PlaySessionClock.Saved.EMPTY), "Missing history starts empty");
            store.save(player, saved);
            check(store.load(player).equals(saved), "History survives reload");
            Path file = directory.resolve(player + ".json");
            Files.writeString(file, "{broken");
            try { store.load(player); throw new AssertionError("Invalid record accepted"); }
            catch (java.io.IOException expected) { checks++; }
            check(Files.readString(file).equals("{broken"), "Malformed history is not overwritten");
        } finally {
            try (var paths = Files.walk(directory)) { for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path); }
        }
        System.out.println("CompanionTimeChecks: " + checks + " checks passed");
    }

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
