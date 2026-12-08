package com.whitecloud233.modid.herobrine_companion.network;

/** Text bounds use UTF-16 units, matching FriendlyByteBuf.writeUtf/readUtf. */
public final class NetworkText {
    private NetworkText() { }

    /** For prose only: preserve complete surrogate pairs at the truncation boundary. */
    public static String limit(String value, int maxLength) {
        if (value == null) return "";
        if (value.length() <= maxLength) return value;
        int end = maxLength;
        if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))
                && Character.isLowSurrogate(value.charAt(end))) {
            end--;
        }
        return value.substring(0, end);
    }

    /** Identifiers and structured data must be rejected, never silently truncated. */
    public static String requireBounded(String value, int maxLength, String field) {
        String text = value == null ? "" : value;
        if (text.length() > maxLength) {
            throw new IllegalArgumentException(field + " exceeds " + maxLength + " characters");
        }
        return text;
    }
}
