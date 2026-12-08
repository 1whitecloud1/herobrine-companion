package com.whitecloud233.modid.herobrine_companion.client.tts;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

public final class ProactiveSpeechChecks {
    private static int checks;
    public static void main(String[] args) throws Exception {
        for (TtsEngine engine : TtsEngine.values()) verify(engine);
        System.out.println("ProactiveSpeechChecks: " + checks + " checks passed");
    }

    private static void verify(TtsEngine engine) throws Exception {
        var output = new FakeOutput();
        var options = new TtsOptions(engine, .9, 1, 200, false, null, null, null);
        var service = new TtsSpeechService(ignored -> output, () -> options, () -> options);
        var allowed = new AtomicBoolean(true);
        var voice = service.speakProactive("A displayed automatic thought", allowed::get);
        check(service.isSpeaking() && output.requests.size() == 1, "Pending synthesis reserves speech for " + engine);
        service.speakProactive("Another automatic thought", () -> true);
        check(output.requests.size() == 1, "Automatic speech never interrupts or queues behind another voice");
        var old = output.requests.get(0);
        voice.close();
        check(!old.allowed.getAsBoolean() && !service.isSpeaking(), "Cancelling a displayed line revokes its late audio");
        service.speakChatReply("A manual reply");
        int stops = output.stops;
        voice.close();
        check(output.stops == stops && service.isSpeaking(), "Old desktop cleanup cannot stop a newer manual reply");
        service.speakProactive("No interruption", () -> true);
        check(output.requests.size() == 2, "Normal speech has priority over proactive speech");
        output.requests.get(1).result.complete(null);
        check(!service.isSpeaking(), "Completed speech releases the gate");
        voice = service.speakProactive("A second automatic thought", allowed::get);
        service.speakChatReply("User speaks before synthesis finishes");
        check(!output.requests.get(2).allowed.getAsBoolean(), "User reply cancels the preceding automatic voice even with interrupt-current off");
        voice.close();
        check(service.isSpeaking(), "Cancelling prior proactive voice preserves the in-flight manual reply");
        service.stop();
        allowed.set(false);
        int before = output.requests.size();
        service.speakProactive("Revoked before synthesis", allowed::get);
        check(output.requests.size() == before, "Revoked settings cannot dispatch speech");
        var disabled = new TtsSpeechService(ignored -> output, () -> null, () -> options);
        disabled.speakProactive("Disabled", () -> true);
        check(output.requests.size() == before, "Proactive voice still obeys the main TTS switch");
    }

    private static final class FakeOutput implements SpeechOutput {
        private record Request(BooleanSupplier allowed, CompletableFuture<Void> result) { }
        final List<Request> requests = new ArrayList<>();
        int stops;
        public CompletableFuture<Void> speak(String text, TtsOptions options) { return speak(text, options, () -> true); }
        public CompletableFuture<Void> speak(String text, TtsOptions options, BooleanSupplier allowed) {
            var result = new CompletableFuture<Void>(); requests.add(new Request(allowed, result)); return result;
        }
        public void stop() { stops++; for (var request : requests) request.result.complete(null); }
        public boolean isAvailable() { return true; }
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
