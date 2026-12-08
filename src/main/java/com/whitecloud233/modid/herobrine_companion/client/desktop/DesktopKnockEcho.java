package com.whitecloud233.modid.herobrine_companion.client.desktop;

public final class DesktopKnockEcho {
    private boolean armed;
    private long started;

    public void arm(long nowMs) { armed = true; started = nowMs; }
    public void cancel() { armed = false; }
    public boolean answer(boolean doubleTap, long nowMs) {
        if (!armed) return false;
        if (nowMs < started || nowMs - started > 6000) { cancel(); return false; }
        if (!doubleTap) return false;
        cancel();
        return true;
    }
}
