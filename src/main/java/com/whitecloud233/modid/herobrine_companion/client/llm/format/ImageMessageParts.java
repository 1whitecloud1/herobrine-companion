package com.whitecloud233.modid.herobrine_companion.client.llm.format;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.whitecloud233.modid.herobrine_companion.client.llm.LlmChatMessage;

final class ImageMessageParts {
    private ImageMessageParts() { }

    static JsonArray openAi(LlmChatMessage message, boolean responses) {
        JsonArray parts = new JsonArray();
        JsonObject text = new JsonObject();
        text.addProperty("type", responses ? "input_text" : "text");
        text.addProperty("text", message.content());
        parts.add(text);
        for (var image : message.images()) {
            JsonObject part = new JsonObject();
            part.addProperty("type", responses ? "input_image" : "image_url");
            if (responses) part.addProperty("image_url", image.dataUrl());
            else {
                JsonObject url = new JsonObject(); url.addProperty("url", image.dataUrl());
                part.add("image_url", url);
            }
            parts.add(part);
        }
        return parts;
    }

    static JsonArray anthropic(LlmChatMessage message) {
        JsonArray parts = new JsonArray();
        JsonObject text = new JsonObject(); text.addProperty("type", "text"); text.addProperty("text", message.content()); parts.add(text);
        for (var image : message.images()) {
            JsonObject source = new JsonObject(); source.addProperty("type", "base64");
            source.addProperty("media_type", image.mediaType()); source.addProperty("data", image.base64());
            JsonObject part = new JsonObject(); part.addProperty("type", "image"); part.add("source", source); parts.add(part);
        }
        return parts;
    }

    static JsonArray gemini(LlmChatMessage message) {
        JsonArray parts = new JsonArray();
        JsonObject text = new JsonObject(); text.addProperty("text", message.content()); parts.add(text);
        for (var image : message.images()) {
            JsonObject data = new JsonObject(); data.addProperty("mimeType", image.mediaType()); data.addProperty("data", image.base64());
            JsonObject part = new JsonObject(); part.add("inlineData", data); parts.add(part);
        }
        return parts;
    }
}
