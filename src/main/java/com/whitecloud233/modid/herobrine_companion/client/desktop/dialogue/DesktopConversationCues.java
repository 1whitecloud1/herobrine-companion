package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.Locale;
import java.util.Set;

/** Short-lived conversational cues from live user input, never seeded from archived messages or idle time. */
public final class DesktopConversationCues {
    private static final long LIFETIME = 20 * 60_000_000_000L;
    private static final Set<String> LEAVING = Set.of("我去倒杯水", "我去喝口水", "我离开一下",
            "i'm getting some water", "i am getting some water", "i'll be right back");
    private static final Set<String> BACK = Set.of("回来了", "我回来了", "回来啦", "我回来啦", "i'm back", "i am back", "back");
    private long leftAt = Long.MIN_VALUE;

    public boolean returning(String text, long now) {
        return text != null && !text.isBlank() && !LEAVING.contains(normalize(text))
                && leftAt != Long.MIN_VALUE && now >= leftAt && now - leftAt < LIFETIME;
    }

    public boolean simpleReturn(String text, long now) { return returning(text, now) && BACK.contains(normalize(text)); }

    public boolean userTurn(String text, long now) {
        boolean returned = returning(text, now);
        leftAt = LEAVING.contains(normalize(text)) ? now : Long.MIN_VALUE;
        return returned;
    }

    public void clear() { leftAt = Long.MIN_VALUE; }
    private static String normalize(String text) { return text == null ? "" : text.strip().toLowerCase(Locale.ROOT).replaceAll("[。.!！]+$", ""); }
}
