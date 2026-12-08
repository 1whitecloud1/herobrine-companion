package com.whitecloud233.modid.herobrine_companion.client.desktop;

public record DesktopPetOptions(int size, int framesPerSecond, boolean alwaysOnTop, boolean walking, boolean soundEnabled,
                                boolean clickThrough, boolean allowCursorNudge) {
    public static final int MIN_SIZE = 192;
    public static final int MAX_SIZE = 512;
    public static final int SIZE_STEP = 64;
    public static final DesktopPetOptions DEFAULT = new DesktopPetOptions(384, 15, false, true, true, false, false);

    public DesktopPetOptions(int size, int framesPerSecond, boolean alwaysOnTop, boolean walking) {
        this(size, framesPerSecond, alwaysOnTop, walking, true);
    }

    public DesktopPetOptions(int size, int framesPerSecond, boolean alwaysOnTop, boolean walking, boolean soundEnabled) {
        this(size, framesPerSecond, alwaysOnTop, walking, soundEnabled, false, false);
    }

    public DesktopPetOptions {
        size = Math.max(MIN_SIZE, Math.min(MAX_SIZE, size));
        framesPerSecond = Math.max(5, Math.min(30, framesPerSecond));
    }

    public DesktopPetOptions withSize(int next) {
        return new DesktopPetOptions(next, framesPerSecond, alwaysOnTop, walking, soundEnabled, clickThrough, allowCursorNudge);
    }

    public DesktopPetOptions withSoundEnabled(boolean next) {
        return new DesktopPetOptions(size, framesPerSecond, alwaysOnTop, walking, next, clickThrough, allowCursorNudge);
    }

    public DesktopPetOptions withFramesPerSecond(int next) {
        return new DesktopPetOptions(size, next, alwaysOnTop, walking, soundEnabled, clickThrough, allowCursorNudge);
    }

    public DesktopPetOptions withClickThrough(boolean next) {
        return new DesktopPetOptions(size, framesPerSecond, alwaysOnTop, walking, soundEnabled, next, allowCursorNudge);
    }

    public DesktopPetOptions withAllowCursorNudge(boolean next) {
        return new DesktopPetOptions(size, framesPerSecond, alwaysOnTop, walking, soundEnabled, clickThrough, next);
    }

    public static int scrollSize(int size, int keyAndDelta, boolean overBody) {
        int keys = keyAndDelta & 0xffff;
        int delta = (short) (keyAndDelta >>> 16);
        if ((keys & 0x0008) == 0 || !overBody || delta == 0) return 0;
        int slot = delta > 0 ? Math.floorDiv(size - MIN_SIZE, SIZE_STEP) + 1 : Math.floorDiv(size - MIN_SIZE - 1, SIZE_STEP);
        return Math.max(MIN_SIZE, Math.min(MAX_SIZE, MIN_SIZE + slot * SIZE_STEP));
    }

    public DesktopPetOptions nextSize() {
        return withSize(size >= MAX_SIZE ? MIN_SIZE : size + SIZE_STEP);
    }

    public long frameIntervalNanos() {
        return 1_000_000_000L / framesPerSecond;
    }
}
