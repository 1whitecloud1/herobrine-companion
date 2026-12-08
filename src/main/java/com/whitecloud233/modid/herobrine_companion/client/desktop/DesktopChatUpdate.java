package com.whitecloud233.modid.herobrine_companion.client.desktop;

import java.util.UUID;

public record DesktopChatUpdate(UUID requestId, String text, boolean finished, boolean failed, boolean glitch) {
    public DesktopChatUpdate(UUID requestId, String text, boolean finished, boolean failed) {
        this(requestId, text, finished, failed, false);
    }

    public DesktopChatUpdate {
        text = text == null ? "" : text;
        int limit = 16_384;
        if (text.codePointCount(0, text.length()) > limit) text = text.substring(0, text.offsetByCodePoints(0, limit));
    }
}
