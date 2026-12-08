package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.UUID;

public final class DesktopTravelSession {
    public enum Phase { PREPARING, EXITING, COMMITTING, AWAY, ENTERING, RESTORING }
    private final UUID token;
    private Phase phase = Phase.PREPARING;
    private long started;
    private long heartbeat;

    public DesktopTravelSession(UUID token, long now) { this.token = token; started = now; }
    public UUID token() { return token; }
    public Phase phase() { return phase; }
    public void exiting(long now) { phase = Phase.EXITING; started = now; }
    public void committing(long now) { phase = Phase.COMMITTING; started = now; }
    public void away(long now) { phase = Phase.AWAY; started = now; heartbeat = 0; }
    public void entering(long now) { phase = Phase.ENTERING; started = now; }
    public void restoring(long now) { phase = Phase.RESTORING; started = now; }
    public float progress(long now) { return Math.max(0, Math.min(1, (now - started) / (phase == Phase.ENTERING ? 2_800_000_000F : 3_500_000_000F))); }
    public boolean dueHeartbeat(long now) {
        if (phase != Phase.AWAY && phase != Phase.ENTERING || now < heartbeat) return false;
        heartbeat = now + 5_000_000_000L;
        return true;
    }
    public boolean timedOut(long now) { return phase != Phase.AWAY && now - started > 20_000_000_000L; }
}
