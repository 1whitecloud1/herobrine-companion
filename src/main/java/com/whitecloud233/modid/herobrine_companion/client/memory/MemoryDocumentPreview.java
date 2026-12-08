package com.whitecloud233.modid.herobrine_companion.client.memory;

public final class MemoryDocumentPreview {
    public static final int CHARACTERS = 16_384;

    private MemoryDocumentPreview() { }

    public static String excerpt(String source) {
        int end = Math.min(source.length(), CHARACTERS);
        if (end < source.length() && Character.isHighSurrogate(source.charAt(end - 1))) end--;
        return source.substring(0, end);
    }
}
