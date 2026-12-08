package com.whitecloud233.modid.herobrine_companion.combat.echo;

/** One buffered click and exactly one release per clip. Contains no world or rendering code. */
public final class EchoActionClock<T> {
    private int nextClip = 1, clip;
    private long serial;
    private double started, lastInput = -100;
    private boolean fired;
    private T pending, queued;

    public boolean canRequest(double now) { return now - lastInput >= 2.4 && (!active() || queued == null); }

    public boolean request(T input, double now) {
        if (now - lastInput < 2.4) return false;
        lastInput = now;
        if (active()) {
            if (queued != null) return false;
            queued = input;
        } else start(input, now);
        return true;
    }
    private void start(T input, double now) {
        clip = nextClip; nextClip = nextClip % 8 + 1; serial++;
        started = now; pending = input; queued = null; fired = false;
    }
    public T take(double now) {
        if (!active() || fired || now - started + 1e-6 < timing().fire() * 20) return null;
        fired = true;
        T result = pending; pending = null;
        return result;
    }
    public boolean advance(double now) {
        if (!active() || !fired || queued == null || now - started < timing().chain() * 20) return false;
        start(queued, now); return true;
    }
    public boolean finished(double now) { return active() && now - started >= (timing().end() - timing().start()) * 20; }
    public boolean active() { return clip != 0; }
    public int clip() { return clip; }
    public long serial() { return serial; }
    public double started() { return started; }
    private EchoArcherClips.Clip timing() { return EchoArcherClips.get(clip); }
    public void cancel() { clip = 0; pending = queued = null; }
}
