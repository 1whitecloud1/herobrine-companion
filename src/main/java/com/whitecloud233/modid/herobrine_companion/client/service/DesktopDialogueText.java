package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent;
import com.whitecloud233.modid.herobrine_companion.util.LegacyFormattingText;

import java.util.*;
import java.util.regex.Pattern;

/** Generated drafts are untrusted; only displayed text enters the run-local repetition history. */
public final class DesktopDialogueText {
    private static final Pattern ACTION_CLAIM = Pattern.compile("(?iu)(?:我(?:刚才|刚刚|已经|刚|又|曾经)?(?:坐|站|走|绕|搬|移动|打开|关闭|拿|带|建|盖|做|看见|看到|发现)|i(?:'ve| have| had)?(?: just| already| once)? (?:sat|stood|walked|moved|opened|closed|brought|built|made|saw|watched|found))");
    private static final Pattern PRIVATE_CLAIM = Pattern.compile("(?iu)(?:网页(?:里|上|内容)|屏幕(?:里|上)写|你(?:在|正在|刚|已经)(?:写|看|画|工作|完成|做完)|you (?:are|were|have been) (?:working|writing|reading|drawing)|your (?:code|webpage|messages)|window title)");
    private final Set<String> used = new HashSet<>();
    private final ArrayDeque<String> recent = new ArrayDeque<>();

    public String accept(String text, DesktopDialogueEvent event) {
        if (text == null) return "";
        String clean = LegacyFormattingText.stripCodes(text.replaceAll("(?is)<think>.*?</think>|<\\|think\\|>.*?<\\|/think\\|>", "")).strip();
        int length = clean.codePointCount(0, clean.length());
        if (length < 4 || length > 110 || clean.contains("\n") || clean.contains("<") || clean.contains("{")
                || clean.contains("?") || clean.contains("？") || clean.contains("请告诉") || clean.contains("tell me")
                || clean.matches("(?is).*?(?:API Error|Network Error|data stream|falls into a deep silence|配置|系统提示|as an ai|herobrine:|player:).*")) return "";
        boolean chinese = clean.codePoints().anyMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN);
        if (chinese && length > 48 || !chinese && clean.split("\\s+").length > 28) return "";
        if (ACTION_CLAIM.matcher(clean).find() || PRIVATE_CLAIM.matcher(clean).find()) return "";
        if (!event.kind().application() && Pattern.compile("(?iu)\\b(?:chrome|firefox|idea|photoshop|spotify|discord|windows explorer|\\w+\\.exe)\\b").matcher(clean).find()) return "";
        if (duplicate(clean)) return "";
        return clean;
    }

    public boolean duplicate(String text) {
        if (text == null || text.isBlank()) return true;
        if (used.contains(normalize(text))) return true;
        return recent.stream().anyMatch(previous -> AIReplyGuard.isLikelyRepeatedReply(previous, text));
    }
    public void displayed(String text) {
        used.add(normalize(text));
        while (recent.size() >= 6) recent.removeFirst();
        recent.addLast(text);
    }
    private static String normalize(String text) { return text.toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\s]+", ""); }
}
