package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionState;

public final class DesktopDragMood {
    public static final int HIGH_DROP = 120;
    private boolean active, complained;
    private long started, wriggleAt, nextComplaint = Long.MIN_VALUE;

    public void begin(long pressedAtMs) { active = true; complained = false; started = pressedAtMs; }
    public boolean hold(long nowMs) {
        if (!active || complained || nowMs - started < 4000 || nowMs < nextComplaint) return false;
        complained = true;
        wriggleAt = nowMs;
        nextComplaint = nowMs + 8000;
        return true;
    }
    public DesktopActionState wriggle(long nowMs) {
        if (!active || !complained) return DesktopActionState.NONE;
        float p = (nowMs - wriggleAt) / (1000F * DesktopAction.DRAG_WRIGGLE.duration());
        return p < 1 ? new DesktopActionState(DesktopAction.DRAG_WRIGGLE, p) : DesktopActionState.NONE;
    }
    public boolean release(long nowMs, double height) {
        boolean speak = active && !complained && height >= HIGH_DROP && nowMs >= nextComplaint;
        if (speak) nextComplaint = nowMs + 8000;
        cancel();
        return speak;
    }
    public void cancel() { active = complained = false; }
}
