package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopChatUpdate;
import com.whitecloud233.modid.herobrine_companion.client.event.ClientHooks;
import com.whitecloud233.modid.herobrine_companion.client.tts.TtsSpeechService;
import com.whitecloud233.modid.herobrine_companion.util.LegacyFormattingText;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class DesktopChatGateway implements AutoCloseable {
    private final UUID playerId;
    private final BooleanSupplier valid;
    private final Consumer<DesktopChatUpdate> updates;
    private final java.util.function.LongSupplier awarenessVersion;
    public record LocalReply(String text, BooleanSupplier valid, Runnable accepted) { }
    private final java.util.function.Function<String, LocalReply> localReplies;
    private CompletableFuture<String> pending;
    private long generation;
    private boolean closed;

    public DesktopChatGateway(UUID playerId, BooleanSupplier valid, Consumer<DesktopChatUpdate> updates) {
        this(playerId, valid, updates, () -> 0);
    }

    public DesktopChatGateway(UUID playerId, BooleanSupplier valid, Consumer<DesktopChatUpdate> updates,
                              java.util.function.LongSupplier awarenessVersion) {
        this(playerId, valid, updates, awarenessVersion, text -> null);
    }

    public DesktopChatGateway(UUID playerId, BooleanSupplier valid, Consumer<DesktopChatUpdate> updates,
                              java.util.function.LongSupplier awarenessVersion,
                              java.util.function.Function<String, LocalReply> localReplies) {
        this.playerId = playerId;
        this.valid = valid;
        this.updates = updates;
        this.awarenessVersion = awarenessVersion;
        this.localReplies = localReplies;
    }

    public void submit(UUID requestId, String text) {
        Minecraft mc = Minecraft.getInstance();
        if (!mc.isSameThread()) throw new IllegalStateException("Desktop chat must enter on the client thread");
        if (closed || !valid.getAsBoolean()) {
            failed(requestId, "session_changed");
            return;
        }
        if (pending != null && !pending.isDone()) { failed(requestId, "busy"); return; }
        if (text == null || text.isBlank() || text.codePointCount(0, text.length()) > 4096) {
            failed(requestId, "invalid_text");
            return;
        }
        long attempt = ++generation;
        long policyVersion = awarenessVersion.getAsLong();
        LocalReply prepared = localReplies.apply(text);
        if (prepared != null) {
            if (prepared.text() == null || prepared.text().isBlank()) {
                updates.accept(new DesktopChatUpdate(requestId, "", true, false));
                return;
            }
            pending = AIService.desktopLocalReply(text, prepared.text(), playerId, requestId,
                    () -> !closed && generation == attempt && valid.getAsBoolean() && prepared.valid().getAsBoolean());
            pending.whenComplete((reply, error) -> mc.execute(() -> {
                if (closed || generation != attempt) return;
                if (error != null || !valid.getAsBoolean() || !prepared.valid().getAsBoolean()) { failed(requestId, "session_changed"); return; }
                prepared.accepted().run();
                updates.accept(new DesktopChatUpdate(requestId, reply, true, false));
                TtsSpeechService.getInstance().speakChatReply(reply);
            }));
            return;
        }
        boolean local = !ClientHooks.isApiEnabled();
        if ((local && !LLMConfig.isLocalModelConnected()) || (!local && LLMConfig.isSetupIncompleteOrInvalid())) {
            failed(requestId, "config_required");
            return;
        }
        try {
            AtomicLong lastUpdate = new AtomicLong();
            AtomicReference<String> latest = new AtomicReference<>("");
            pending = AIService.chatDesktop(text, playerId, requestId, local, partial -> {
                String clean = LegacyFormattingText.stripCodes(AIReplyGuard.stripThinkingBlocks(partial));
                latest.set(clean);
                long now = System.nanoTime();
                long previous = lastUpdate.get();
                if (now - previous < 100_000_000L || !lastUpdate.compareAndSet(previous, now)) return;
                mc.execute(() -> {
                    if (!closed && generation == attempt && policyVersion == awarenessVersion.getAsLong() && valid.getAsBoolean())
                        updates.accept(new DesktopChatUpdate(requestId, latest.get(), false, false));
                });
            });
            pending.whenComplete((reply, error) -> mc.execute(() -> {
                if (closed || generation != attempt) return;
                if (!valid.getAsBoolean() || policyVersion != awarenessVersion.getAsLong()) { failed(requestId, "session_changed"); return; }
                if (error != null) { failed(requestId, "chat_failed"); return; }
                String clean = LegacyFormattingText.stripCodes(reply);
                updates.accept(new DesktopChatUpdate(requestId, clean, true, false));
                TtsSpeechService.getInstance().speakChatReply(clean);
            }));
        } catch (RuntimeException error) { failed(requestId, "chat_failed"); }
    }

    public void cancel() {
        generation++;
        if (pending != null) pending.cancel(false);
        pending = null;
    }

    private void failed(UUID id, String key) {
        updates.accept(new DesktopChatUpdate(id,
                Component.translatable("message.herobrine_companion.desktop." + key).getString(), true, true));
    }

    @Override public void close() { closed = true; cancel(); }
}
