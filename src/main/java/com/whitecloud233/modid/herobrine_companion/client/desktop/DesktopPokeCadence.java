package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.ArrayDeque;

/** Counts only accepted body taps inside one rolling window. */
public final class DesktopPokeCadence {
    public enum Beat { NORMAL, WARNING, EVADE }
    private final ArrayDeque<Long> taps = new ArrayDeque<>(5);
    private long coolUntil = Long.MIN_VALUE;

    public Beat tap(long nowMs) {
        if (nowMs < coolUntil) return Beat.NORMAL;
        while (!taps.isEmpty() && nowMs - taps.getFirst() > 3500) taps.removeFirst();
        taps.addLast(nowMs);
        if (count() < 3) return Beat.NORMAL;
        if (count() < 5) return Beat.WARNING;
        reset();
        coolUntil = nowMs + 5000;
        return Beat.EVADE;
    }

    public int count() { return taps.size(); }
    public void reset() { taps.clear(); }
}
