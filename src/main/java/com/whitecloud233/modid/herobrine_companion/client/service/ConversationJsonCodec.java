package com.whitecloud233.modid.herobrine_companion.client.service;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationJsonRecovery;

import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Optional;

final class ConversationJsonCodec {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();

    String encode(ConversationData data) { return JSON.toJson(data); }

    ConversationData decode(byte[] bytes) throws IOException {
        IOException failure = new IOException("Conversation file cannot be parsed");
        for (Charset charset : charsets()) {
            try {
                JsonObject root = parse(decodeText(bytes, charset));
                return read(root);
            } catch (IOException | JsonParseException | IllegalArgumentException e) {
                failure.addSuppressed(e);
            }
        }
        throw failure;
    }

    Optional<ConversationData> recover(byte[] bytes) {
        for (Charset charset : charsets()) {
            try {
                Optional<JsonObject> recovered = ConversationJsonRecovery.recover(decodeText(bytes, charset));
                if (recovered.isEmpty()) continue;
                JsonObject root = recovered.get();
                if (!root.has("players") || !root.get("players").isJsonObject()) continue;
                JsonObject players = root.getAsJsonObject("players");
                for (JsonElement player : players.asMap().values()) recoverPlayer(player);
                ConversationData data = read(root);
                if (data.players.values().stream().anyMatch(player -> player.conversations != null && !player.conversations.isEmpty())) {
                    return Optional.of(data);
                }
            } catch (CharacterCodingException | JsonParseException | IllegalArgumentException e) {
                // Another legacy encoding may contain the same complete JSON prefix.
            }
        }
        return Optional.empty();
    }

    private static JsonObject parse(String text) throws IOException {
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        try (JsonReader reader = new JsonReader(new StringReader(text))) {
            JsonElement parsed = JsonParser.parseReader(reader);
            if (!parsed.isJsonObject() || reader.peek() != JsonToken.END_DOCUMENT) {
                throw new JsonParseException("Expected a complete conversation object");
            }
            return parsed.getAsJsonObject();
        }
    }

    private static ConversationData read(JsonObject root) {
        if (!root.has("players") || !root.get("players").isJsonObject()) throw new JsonParseException("Expected conversation players");
        migrateSummaryBaseline(root);
        ConversationData data = JSON.fromJson(root, ConversationData.class);
        if (data.players.values().stream().anyMatch(player -> player == null)) throw new JsonParseException("Invalid conversation player");
        return data;
    }

    private static void migrateSummaryBaseline(JsonObject root) {
        for (JsonElement value : root.getAsJsonObject("players").asMap().values()) {
            if (!value.isJsonObject()) continue;
            JsonObject player = value.getAsJsonObject();
            if (!player.has("conversations") || !player.get("conversations").isJsonArray()) continue;
            for (JsonElement thread : player.getAsJsonArray("conversations")) {
                if (!thread.isJsonObject()) continue;
                JsonObject conversation = thread.getAsJsonObject();
                if (!conversation.has("summaryMessageCount") && !conversation.has("summary")
                        && conversation.has("messages") && conversation.get("messages").isJsonArray()) {
                    conversation.addProperty("summaryMessageCount", conversation.getAsJsonArray("messages").size());
                }
            }
        }
    }

    private static void recoverPlayer(JsonElement value) {
        if (!value.isJsonObject()) return;
        JsonObject player = value.getAsJsonObject();
        if (!player.has("conversations") || !player.get("conversations").isJsonArray()) return;
        JsonArray conversations = player.getAsJsonArray("conversations");
        for (int i = conversations.size() - 1; i >= 0; i--) {
            JsonElement valueAt = conversations.get(i);
            if (!valueAt.isJsonObject()) { conversations.remove(i); continue; }
            JsonObject conversation = valueAt.getAsJsonObject();
            if (!hasText(conversation, "id")) { conversations.remove(i); continue; }
            if (conversation.has("messages") && conversation.get("messages").isJsonArray()) {
                JsonArray messages = conversation.getAsJsonArray("messages");
                for (int j = messages.size() - 1; j >= 0; j--) {
                    JsonElement message = messages.get(j);
                    if (!message.isJsonObject() || !hasText(message.getAsJsonObject(), "role")
                            || !hasText(message.getAsJsonObject(), "content")) messages.remove(j);
                }
            }
            if (conversation.has("summaryMessageCount") && conversation.has("messages") && conversation.get("messages").isJsonArray()) {
                int count = conversation.getAsJsonArray("messages").size();
                if (conversation.get("summaryMessageCount").getAsInt() > count) conversation.addProperty("summaryMessageCount", count);
            }
        }
    }

    private static boolean hasText(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() && !value.getAsString().isBlank();
    }

    private static String decodeText(byte[] bytes, Charset charset) throws CharacterCodingException {
        return charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString();
    }

    private static LinkedHashSet<Charset> charsets() {
        LinkedHashSet<Charset> charsets = new LinkedHashSet<>();
        charsets.add(StandardCharsets.UTF_8);
        charsets.add(Charset.defaultCharset());
        charsets.add(Charset.forName("GB18030"));
        return charsets;
    }
}
