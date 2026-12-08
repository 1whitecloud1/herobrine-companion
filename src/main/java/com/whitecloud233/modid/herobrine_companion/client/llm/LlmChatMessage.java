package com.whitecloud233.modid.herobrine_companion.client.llm;

/**
 * 中性对话消息。由适配器转换为各线上格式的表示（OpenAI messages / Anthropic messages /
 * Responses input / Gemini contents）。
 */
public record LlmChatMessage(String role, String content, java.util.List<LlmImage> images) {
    public LlmChatMessage(String role, String content) { this(role, content, java.util.List.of()); }

    public LlmChatMessage {
        images = images == null ? java.util.List.of() : java.util.List.copyOf(images);
        if (images.size() > 1 || !images.isEmpty() && !"user".equals(role))
            throw new IllegalArgumentException("Only one image on a user message is supported");
        if (role == null) {
            role = "";
        }
        if (content == null) {
            content = "";
        }
    }
}
