package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

public final class LatestFrameMailbox implements AutoCloseable {
    private enum State { FREE, WRITING, READY, READING }

    public static final class Frame {
        private final LatestFrameMailbox owner;
        private final int[] pixels;
        private final int size;
        private final long generation;
        private State state = State.FREE;

        private Frame(LatestFrameMailbox owner, int size, long generation) {
            this.owner = owner;
            this.size = size;
            this.generation = generation;
            pixels = new int[size * size];
        }

        public int[] pixels() { return pixels; }
        public int size() { return size; }
    }

    private Frame[] frames;
    private int size;
    private long generation;
    private Frame ready;
    private boolean closed;

    public LatestFrameMailbox(int size) { resize(size); }

    public synchronized int size() { return size; }

    public synchronized void resize(int nextSize) {
        if (nextSize < 1 || nextSize > 1024) throw new IllegalArgumentException("Invalid frame size");
        if (closed || nextSize == size) return;
        Frame[] next = new Frame[3];
        long nextGeneration = generation + 1;
        for (int i = 0; i < next.length; i++) next[i] = new Frame(this, nextSize, nextGeneration);
        if (ready != null) ready.state = State.FREE;
        ready = null;
        frames = next;
        size = nextSize;
        generation = nextGeneration;
    }

    public synchronized Frame beginWrite() {
        if (closed) return null;
        for (Frame frame : frames) {
            if (frame.state == State.FREE) {
                frame.state = State.WRITING;
                return frame;
            }
        }
        return null;
    }

    public synchronized void publish(Frame frame) {
        require(frame, State.WRITING);
        if (closed || frame.generation != generation) {
            frame.state = State.FREE;
            return;
        }
        if (ready != null) ready.state = State.FREE;
        ready = frame;
        frame.state = State.READY;
    }

    public synchronized void discardWrite(Frame frame) {
        require(frame, State.WRITING);
        frame.state = State.FREE;
    }

    public synchronized Frame takeLatest() {
        Frame result = ready;
        ready = null;
        if (result != null) result.state = State.READING;
        return result;
    }

    public synchronized void release(Frame frame) {
        require(frame, State.READING);
        frame.state = State.FREE;
    }

    @Override
    public synchronized void close() {
        closed = true;
        if (ready != null) ready.state = State.FREE;
        ready = null;
    }

    private void require(Frame frame, State expected) {
        if (frame == null || frame.owner != this || frame.state != expected)
            throw new IllegalStateException("Invalid desktop frame ownership");
    }
}
