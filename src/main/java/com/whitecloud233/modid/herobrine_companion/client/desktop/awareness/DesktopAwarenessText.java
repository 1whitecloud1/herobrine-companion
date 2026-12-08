package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import java.util.Locale;

public final class DesktopAwarenessText {
    private DesktopAwarenessText() { }

    public static String clean(String value, int limit) {
        if (value == null) return "";
        StringBuilder result = new StringBuilder();
        value.codePoints().filter(c -> !Character.isISOControl(c) && Character.getType(c) != Character.FORMAT)
                .limit(limit).forEach(result::appendCodePoint);
        return result.toString().strip();
    }

    public static String identity(String value) { return clean(value, 80).toLowerCase(Locale.ROOT); }

    public static long ageMillis(long now, long observed) {
        return observed == Long.MIN_VALUE ? -1 : Math.max(0, (now - observed) / 1_000_000L);
    }
}
