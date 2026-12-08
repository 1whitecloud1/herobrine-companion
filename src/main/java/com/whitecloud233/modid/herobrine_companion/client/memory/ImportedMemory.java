package com.whitecloud233.modid.herobrine_companion.client.memory;

import java.util.List;
import java.util.Locale;

/** 导入内容只能是历史参考，不能携带系统身份、工具权限或可执行回执。 */
public record ImportedMemory(String title, String notes, List<Message> messages) {

    public ImportedMemory {
        title = clean(title == null ? "" : title).replace('\n', ' ').trim();
        if (title.length() > 80) {
            int end = Character.isHighSurrogate(title.charAt(79)) ? 79 : 80;
            title = title.substring(0, end);
        }
        notes = clean(notes == null ? "" : notes).trim();
        messages = messages == null ? List.of() : List.copyOf(messages);
        long length = notes.length();
        for (Message message : messages) length += message.content().length();
        if (length == 0) throw new IllegalArgumentException("Memory is empty");
    }

    public int characters() { return notes.length() + messages.stream().mapToInt(message -> message.content().length()).sum(); }

    public record Message(String role, String content) {
        public Message {
            role = role == null ? "" : role.trim().toLowerCase(Locale.ROOT);
            if (!role.equals("user") && !role.equals("assistant")) throw new IllegalArgumentException("Only user/assistant history is supported");
            content = clean(content == null ? "" : content).trim();
            if (content.isBlank()) throw new IllegalArgumentException("Memory message is empty");
        }
    }

    private static String clean(String text) {
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        if (normalized.indexOf('\u0000') >= 0) throw new IllegalArgumentException("NUL character is not allowed");
        for (int i = 0; i < normalized.length(); i++) {
            char c = normalized.charAt(i);
            if (Character.isHighSurrogate(c)) {
                if (++i >= normalized.length() || !Character.isLowSurrogate(normalized.charAt(i))) throw new IllegalArgumentException("Invalid Unicode");
            } else if (Character.isLowSurrogate(c)) throw new IllegalArgumentException("Invalid Unicode");
        }
        return normalized;
    }
}
