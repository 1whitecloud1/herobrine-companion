package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.Locale;

/** Exact opt-in phrases only: quoting or discussing a command must not execute it. */
public enum DesktopDialogueControl {
    NONE, PAUSE, RESUME, MORE, SKIP, LESS, STORY, NO_STORIES, CHAT;
    public static DesktopDialogueControl parse(String text) {
        if (text == null) return NONE;
        String value = text.strip().toLowerCase(Locale.ROOT).replaceAll("[。！!？?]+$", "");
        return switch (value) {
            case "安静半小时", "安静一会儿", "暂停自动聊天", "quiet for half an hour", "pause auto chat" -> PAUSE;
            case "继续自动聊天", "恢复自动聊天", "resume auto chat" -> RESUME;
            case "再说点什么", "换个话题", "say something", "another topic" -> MORE;
            case "这个话题先跳过", "跳过这个话题", "skip this topic" -> SKIP;
            case "今天少说一点", "talk less today" -> LESS;
            case "陪我聊一会儿", "陪我聊", "接着聊", "chat with me", "keep chatting" -> CHAT;
            case "讲个小故事", "讲个短故事", "tell me a short story" -> STORY;
            case "不要讲故事", "不想听故事", "no stories", "stop telling stories" -> NO_STORIES;
            default -> NONE;
        };
    }
}
