package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.whitecloud233.modid.herobrine_companion.client.llm.*;
import com.whitecloud233.modid.herobrine_companion.client.llm.format.*;

import java.net.http.HttpRequest;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;

public final class CompanionImageChecks {
    private static int checks;

    public static void main(String[] args) {
        LlmImage image = LlmImage.png(new byte[]{1, 2, 3});
        List<LlmImage> source = new ArrayList<>(List.of(image));
        LlmChatMessage message = new LlmChatMessage("user", "inspect approved pixels", source);
        source.clear();
        check(message.images().size() == 1 && !image.toString().contains(image.base64()), "Image message copies its list and redacts debug representation");
        LlmSettings settings = new LlmSettings("https://example.invalid/v1/chat/completions", "test-only", "vision", null, null);
        LlmChatPayload payload = new LlmChatPayload("Read-only preview", List.of(message), List.of(), 0.5, 0.9, 100, false, false);
        JsonObject chat = body(new OpenAiChatAdapter().buildChatRequest(settings, payload));
        var chatContent = chat.getAsJsonArray("messages").get(1).getAsJsonObject().getAsJsonArray("content");
        check(chatContent.get(1).getAsJsonObject().getAsJsonObject("image_url").get("url").getAsString().equals(image.dataUrl()), "OpenAI chat image part");
        JsonObject responses = body(new OpenAiResponsesAdapter().buildChatRequest(settings, payload));
        check(responses.getAsJsonArray("input").get(0).getAsJsonObject().getAsJsonArray("content").get(1)
                .getAsJsonObject().get("type").getAsString().equals("input_image"), "Responses image part");
        JsonObject anthropic = body(new AnthropicAdapter().buildChatRequest(settings, payload));
        check(anthropic.getAsJsonArray("messages").get(0).getAsJsonObject().getAsJsonArray("content").get(1)
                .getAsJsonObject().getAsJsonObject("source").get("media_type").getAsString().equals("image/png"), "Anthropic image source");
        JsonObject gemini = body(new GeminiAdapter().buildChatRequest(settings, payload));
        check(gemini.getAsJsonArray("contents").get(0).getAsJsonObject().getAsJsonArray("parts").get(1)
                .getAsJsonObject().getAsJsonObject("inlineData").get("mimeType").getAsString().equals("image/png"), "Gemini inline image part");
        for (JsonObject value : List.of(chat, responses, anthropic, gemini)) check(!value.has("tools"), "Preview has no tools");
        LlmChatPayload plain = new LlmChatPayload("system", List.of(new LlmChatMessage("user", "plain")), List.of(), .5, .9, 100, false, false);
        check(body(new OpenAiChatAdapter().buildChatRequest(settings, plain)).getAsJsonArray("messages").get(1)
                .getAsJsonObject().get("content").isJsonPrimitive(), "Text-only chat wire format remains unchanged");
        System.out.println("CompanionImageChecks: " + checks + " checks passed (no network requests)");
    }

    private static JsonObject body(HttpRequest request) {
        CompletableFuture<String> result = new CompletableFuture<>();
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<>() {
            @Override public void onSubscribe(Flow.Subscription subscription) { subscription.request(Long.MAX_VALUE); }
            @Override public void onNext(ByteBuffer buffer) { byte[] chunk = new byte[buffer.remaining()]; buffer.get(chunk); bytes.writeBytes(chunk); }
            @Override public void onError(Throwable error) { result.completeExceptionally(error); }
            @Override public void onComplete() { result.complete(bytes.toString(StandardCharsets.UTF_8)); }
        });
        return JsonParser.parseString(result.join()).getAsJsonObject();
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
