package com.whitecloud233.modid.herobrine_companion.client.companion.time;

public final class PlaySessionClock {
    public record Saved(long totalMillis, long lastSeenMillis, long lastLogoutMillis, boolean active) {
        public Saved {
            if (totalMillis < 0 || lastSeenMillis < 0 || lastLogoutMillis < 0)
                throw new IllegalArgumentException("Invalid playtime record");
        }
        public static final Saved EMPTY = new Saved(0, 0, 0, false);
    }

    public record Snapshot(long totalMillis, long sessionMillis, long previousOfflineMillis,
                           boolean offlineKnown, boolean estimated, boolean online) { }

    private final long previousTotal;
    private final long offlineMillis;
    private final boolean offlineKnown;
    private long sessionMillis;
    private long lastNanos;
    private long lastSeen;
    private boolean estimated;
    private boolean online = true;

    public PlaySessionClock(Saved saved, long wallMillis, long monotonicNanos) {
        previousTotal = saved.totalMillis();
        long last = saved.active() ? saved.lastSeenMillis() : saved.lastLogoutMillis();
        offlineKnown = last > 0;
        offlineMillis = last == 0 ? 0 : Math.max(0, wallMillis - last);
        estimated = saved.active() || (last > wallMillis);
        lastNanos = monotonicNanos;
        lastSeen = Math.max(0, wallMillis);
    }

    public void update(long wallMillis, long monotonicNanos) {
        if (!online) return;
        long elapsed = Math.max(0, (monotonicNanos - lastNanos) / 1_000_000L);
        lastNanos = monotonicNanos;
        // A suspended computer is not active play. Long gaps are excluded instead of counted as hours online.
        if (elapsed <= 60_000) sessionMillis = saturatingAdd(sessionMillis, elapsed);
        else estimated = true;
        if (wallMillis < lastSeen) estimated = true;
        lastSeen = Math.max(0, wallMillis);
    }

    public Saved checkpoint() { return new Saved(saturatingAdd(previousTotal, sessionMillis), lastSeen, online ? 0 : lastSeen, online); }
    public Saved stop(long wallMillis, long monotonicNanos) { update(wallMillis, monotonicNanos); online = false; return checkpoint(); }
    public Snapshot snapshot() { return new Snapshot(saturatingAdd(previousTotal, sessionMillis), sessionMillis, offlineMillis, offlineKnown, estimated, online); }

    private static long saturatingAdd(long a, long b) { return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b; }
}
