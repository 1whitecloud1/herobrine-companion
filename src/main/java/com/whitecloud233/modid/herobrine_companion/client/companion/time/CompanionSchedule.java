package com.whitecloud233.modid.herobrine_companion.client.companion.time;

public final class CompanionSchedule {
    private long nextNotice;
    private int intervalMinutes;
    private boolean greeted;

    public CompanionSchedule(long nowNanos) { nextNotice = nowNanos + 10_000_000_000L; }

    public String poll(long nowNanos, int minutes, boolean greeting, boolean canSpeak) {
        int interval = Math.max(0, Math.min(240, minutes));
        if (greeted && intervalMinutes != interval) {
            intervalMinutes = interval;
            nextNotice = nowNanos + delay(interval);
        }
        if (nowNanos < nextNotice || !canSpeak) return null;
        if (!greeted) {
            greeted = true;
            intervalMinutes = interval;
            nextNotice = nowNanos + delay(interval);
            return greeting ? "welcome" : null;
        }
        if (interval == 0) return null;
        nextNotice = nowNanos + delay(interval);
        return "periodic";
    }

    private static long delay(int minutes) { return Math.max(1, minutes) * 60_000_000_000L; }
}
