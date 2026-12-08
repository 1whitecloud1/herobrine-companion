package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionPreferences;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.*;
import com.whitecloud233.modid.herobrine_companion.client.event.ClientHooks;
import com.whitecloud233.modid.herobrine_companion.client.service.AIService;
import com.whitecloud233.modid.herobrine_companion.client.service.DesktopChatGateway;
import com.whitecloud233.modid.herobrine_companion.client.service.DesktopDialogueText;
import com.whitecloud233.modid.herobrine_companion.client.service.LLMConfig;
import com.whitecloud233.modid.herobrine_companion.client.tts.TtsSpeechService;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;

public final class DesktopCompanionship implements AutoCloseable {
    private final DesktopCompanionshipSchedule schedule;
    private final DesktopDialogueSelector selector;
    private final DesktopDialogueText textGuard;
    private final DesktopDialogueDiagnostics diagnostics = new DesktopDialogueDiagnostics();
    private final DesktopActiveTopic topic;
    private final DesktopDialogueFacts facts = new DesktopDialogueFacts();
    private final DesktopDialogueScript script = new DesktopDialogueScript();
    private final DesktopConversationCues cues = new DesktopConversationCues();
    private final DesktopDialogueObservations observations = new DesktopDialogueObservations();
    private final DesktopForegroundTopic foreground = new DesktopForegroundTopic();
    private final DesktopDialogueCandidates events;
    private final Random random = new Random();
    private final DesktopPetWindow window;
    private final BooleanSupplier bindingValid, deliveryValid;
    private final Supplier<DesktopAwarenessSnapshot> currentSnapshot;
    private final int trust;
    private final String milestoneScope;
    private final AtomicLong generation = new AtomicLong();
    private CompletableFuture<String> pending;
    private AutoCloseable speech;
    private volatile boolean closed;
    private DesktopDialogueEvent pendingEvent;
    private boolean generating, pendingRequested;
    private long lastInteraction, lastTick = Long.MIN_VALUE, nextFacts;
    private boolean arrived, wasPaused;
    private volatile int chatting;
    private String relatedApp = "";
    private DesktopDialoguePreferences preferences;
    private final AutoCloseable policyListener;

    public DesktopCompanionship(DesktopPetWindow window, BooleanSupplier bindingValid, int trust,
                                DesktopCompanionshipSchedule schedule, DesktopDialogueSelector selector, String milestoneScope,
                                BooleanSupplier deliveryValid, Supplier<DesktopAwarenessSnapshot> currentSnapshot,
                                DesktopActiveTopic.Scope scope, DesktopDialogueText textGuard) {
        this.window = window; this.bindingValid = bindingValid; this.trust = trust;
        this.schedule = schedule; this.selector = selector; this.textGuard = textGuard;
        events = new DesktopDialogueCandidates(schedule, selector, diagnostics);
        this.milestoneScope = milestoneScope;
        this.deliveryValid = deliveryValid; this.currentSnapshot = currentSnapshot;
        topic = new DesktopActiveTopic(scope);
        preferences = DesktopDialogueSettings.get();
        lastInteraction = System.nanoTime();
        nextFacts = lastInteraction + 3 * MINUTE;
        selector.newVisit();
        policyListener = DesktopAwarenessSettings.policy().onChange(() -> {
            generation.incrementAndGet();
            Minecraft.getInstance().execute(() -> {
                if (!closed) { interrupt(); relatedApp = ""; topic.snapshot(System.nanoTime(), policy().version()); }
            });
        });
    }

    public void seedUserStatements(List<String> statements) {
        for (String text : statements) facts.user(text, null, List.of(), Long.MIN_VALUE);
    }
    public void diagnosticsEnabled(boolean enabled) { diagnostics.enable(!closed && enabled); }
    public void clearDiagnostics() { diagnostics.clear(); }
    public DesktopDialogueDiagnostics.Snapshot diagnostics() {
        return diagnostics.snapshot(schedule.snapshot(System.nanoTime(), mode()));
    }

    public void tick(DesktopPetController controller) {
        if (closed) return;
        if (!bindingValid.getAsBoolean()) { if (controller.away()) close(); return; }
        long now = System.nanoTime();
        var snapshot = currentSnapshot.get();
        if (snapshot == null) return;
        var nextPreferences = DesktopDialogueSettings.get();
        if (!nextPreferences.equals(preferences)) {
            if (nextPreferences.topics().contains(DesktopDialoguePreferences.Category.STORIES)
                    != preferences.topics().contains(DesktopDialoguePreferences.Category.STORIES)) facts.storySettingChanged();
            preferences = nextPreferences;
            interrupt();
        }
        boolean suspended = window.dialogueSuspended();
        if (lastTick != Long.MIN_VALUE && (now - lastTick > 5 * SECOND || now < lastTick) || window.requestedDialogueSuspended()) {
            interrupt(); topic.clear(); script.clear(); cues.clear(); schedule.suspend(now); facts.clearPlaces();
        } else if (suspended) schedule.suspend(now);
        lastTick = now;
        schedule.advance(now);
        DesktopDialogueDiagnostics.Reason blocked = Minecraft.getInstance().screen != null ? DesktopDialogueDiagnostics.Reason.GAME_SCREEN
                : suspended ? DesktopDialogueDiagnostics.Reason.SUSPENDED
                : chatting != 0 || window.conversationBusy() ? DesktopDialogueDiagnostics.Reason.CONVERSATION_BUSY
                : TtsSpeechService.getInstance().isSpeaking() ? DesktopDialogueDiagnostics.Reason.SPEECH_BUSY
                : !controller.ordinaryNoticeAllowed() ? DesktopDialogueDiagnostics.Reason.UNAVAILABLE : null;
        boolean ready = blocked == null;
        if (!arrived) {
            arrived = true;
            offer(new DesktopDialogueEvent(DesktopDialogueMilestones.seen(milestoneScope, "arrival") ? REVISIT : ARRIVAL, now));
            DesktopDialogueMilestones.mark(milestoneScope, "arrival");
        }
        var prefs = CompanionPreferences.get();
        var scene = window.awarenessScene().geometry();
        facts.invalidatePlaces(scene);
        for (var event : observations.observe(snapshot.presence().body(), scene, now, !suspended,
                prefs.trackTime(), prefs.realClock(), prefs.realClock() ? LocalTime.now().getHour() : 12, trust)) offer(event);
        for (var event : foreground.observe(snapshot, scene, now, !suspended && policy().enabled(), mode(), relatedApp)) offer(event);
        if (now >= nextFacts) {
            nextFacts = now + MINUTE;
            for (var event : facts.candidates(now, location(), preferences.topics().contains(DesktopDialoguePreferences.Category.STORIES))) offer(event);
        }
        boolean paused = schedule.paused(now);
        if (wasPaused && !paused) offer(new DesktopDialogueEvent(FOCUS_ENDED, now));
        wasPaused = paused;
        // A menu request is user interaction, even while Minecraft shows its pause/settings screen.
        boolean pendingBlocked = pendingRequested ? window.requestedDialogueSuspended() || chatting != 0 || !deliveryValid.getAsBoolean() : !ready;
        if (pending != null && !pending.isDone() && (pendingBlocked || pendingEvent != null
                && (!relevant(pendingEvent, now) || generating && !prefs.aiNotices()))) {
            DesktopDialogueDiagnostics.Reason cancelled = pendingBlocked ? (blocked == null ? DesktopDialogueDiagnostics.Reason.UNAVAILABLE : blocked)
                    : !pendingEvent.fresh(now) ? DesktopDialogueDiagnostics.Reason.EXPIRED
                    : DesktopDialogueDiagnostics.Reason.FACT_CHANGED;
            cancelPending(cancelled);
        }
        if (!ready) { events.discard(blocked); return; }
        if (pending != null) { events.discard(DesktopDialogueDiagnostics.Reason.PENDING); return; }
        var selection = events.select(now, mode(), random, this::allowed, event -> relevant(event, now),
                (event, key) -> !textGuard.duplicate(Component.translatable(key, event.appName(), event.detail()).getString()));
        if (selection != null) speak(selection, false);
    }

    public void offer(DesktopDialogueEvent event) {
        if (closed || event == null) return;
        if ((event.kind() == EDGE || event.kind() == DISPLAY) && DesktopDialogueMilestones.seen(milestoneScope, event.kind().key())) {
            record(event, DesktopDialogueDiagnostics.Reason.MILESTONE_SEEN);
            return;
        }
        events.offer(event);
    }
    private void record(DesktopDialogueEvent event, DesktopDialogueDiagnostics.Reason reason) {
        diagnostics.record(event.kind(), reason);
    }
    public void dragCompleted(long now) { offer(observations.dragCompleted(now)); }
    public void interaction(long now) {
        if (now >= lastInteraction && now - lastInteraction >= 10 * MINUTE) offer(new DesktopDialogueEvent(REENGAGE, now));
        lastInteraction = now;
    }
    public void chatOpened(long now) {
        interrupt();
        schedule.userResponded(now);
        if (!context().isEmpty() || !policy().enabled() || !schedule.feedbackReady(now)) return;
        var event = DesktopForegroundTopic.opened(currentSnapshot.get(), now);
        if (event != null) {
            var selection = select(event, now, false);
            if (selection != null) speak(selection, true);
        }
    }
    public boolean beginUserTurn(String text) {
        if (closed) return false;
        interrupt();
        schedule.userResponded(System.nanoTime());
        script.userTurn(text);
        facts.user(text, location(), context(), System.nanoTime());
        chatting++;
        return cues.userTurn(text, System.nanoTime());
    }
    public List<DesktopActiveTopic.Entry> context() {
        return closed ? List.of() : topic.snapshot(System.nanoTime(), policy().version());
    }
    public void finishUserTurn(boolean succeeded) {
        chatting = Math.max(0, chatting - 1);
        schedule.chatFinished(System.nanoTime());
        if (succeeded) topic.clear();
    }

    public DesktopChatGateway.LocalReply localReply(String text) {
        if (closed || !bindingValid.getAsBoolean()) return null;
        var command = DesktopDialogueControl.parse(text);
        if (command != DesktopDialogueControl.NONE) {
            requestedSelection = null;
            String line = control(text, false);
            var selected = requestedSelection;
            requestedSelection = null;
            return new DesktopChatGateway.LocalReply(line, () -> !closed, () -> {
                if (selected == null || closed) return;
                selector.delivered(selected, System.nanoTime());
                record(selected.event(), DesktopDialogueDiagnostics.Reason.LOCAL_REPLY);
                textGuard.displayed(line);
                script.displayed(selected, System.nanoTime());
            });
        }
        long now = System.nanoTime();
        if (cues.simpleReturn(text, now)) return new DesktopChatGateway.LocalReply(
                Component.translatable("gui.herobrine_companion.desktop.dialogue.back").getString(), () -> !closed, () -> { });
        var reply = script.prepare(text, now, location());
        if (reply == null) return null;
        String name = reply.nameKey().isEmpty() ? "" : Component.translatable(reply.nameKey()).getString();
        return new DesktopChatGateway.LocalReply(Component.translatable(reply.key()).getString(),
                () -> !closed && script.valid(reply, System.nanoTime(), location()),
                () -> script.accepted(reply, System.nanoTime(), location(), facts, name));
    }

    public String control(String text) { return control(text, true); }
    private String control(String text, boolean bubble) {
        var command = DesktopDialogueControl.parse(text);
        if (closed || command == DesktopDialogueControl.NONE || !bindingValid.getAsBoolean()) return null;
        long now = System.nanoTime();
        // Content requests are coalesced; quiet/skip controls must still work immediately after a new line.
        if ((command == DesktopDialogueControl.MORE || command == DesktopDialogueControl.STORY) && !schedule.explicitReady(now))
            return Component.translatable("gui.herobrine_companion.desktop.dialogue.wait").getString();
        interrupt();
        schedule.userResponded(now);
        switch (command) {
            case PAUSE -> { schedule.pause(now, 30 * MINUTE); wasPaused = true; }
            case RESUME -> schedule.resume(now);
            case LESS -> schedule.lowerForRun();
            case NO_STORIES -> { facts.user(text, null, List.of(), now); topic.clear(); script.clear(); }
            case SKIP -> {
                var entries = context();
                if (!entries.isEmpty()) selector.skip(entries.get(entries.size() - 1).topic());
                topic.clear(); script.clear();
            }
            case CHAT -> {
                window.openChat();
                if (bubble) return "";
            }
            case MORE, STORY -> {
                schedule.resume(now);
                var previous = context();
                String previousTopic = previous.isEmpty() ? "" : previous.get(previous.size() - 1).topic();
                topic.clear(); script.clear();
                if (command == DesktopDialogueControl.STORY) facts.user("tell me a short story", null, List.of(), now);
                var kinds = command == DesktopDialogueControl.STORY ? List.of(STORY)
                        : new ArrayList<>(List.of(MUSING, PERSPECTIVE, POSSIBILITIES, WORDPLAY, CURIOSITY, CHALLENGE));
                if (command != DesktopDialogueControl.STORY) Collections.shuffle(kinds, random);
                for (var kind : kinds) {
                    if (kind == CHALLENGE && trust < 100) continue;
                    var event = new DesktopDialogueEvent(kind, now);
                    if (command == DesktopDialogueControl.MORE && (kind.topic.equals(previousTopic) || selector.skipped(event))) continue;
                    var selection = select(event, now, true);
                    if (selection == null) continue;
                    if (bubble) { speak(selection, true); return ""; }
                    requestedSelection = selection;
                    return line(selection);
                }
                return Component.translatable("gui.herobrine_companion.desktop.dialogue.exhausted").getString();
            }
            default -> { }
        }
        return Component.translatable("gui.herobrine_companion.desktop.dialogue.control." + command.name().toLowerCase(Locale.ROOT)).getString();
    }
    private DesktopDialogueSelector.Selection requestedSelection;

    private DesktopDialogueSelector.Selection select(DesktopDialogueEvent event, long now, boolean explicit) {
        return selector.select(event, now, random, explicit,
                key -> !textGuard.duplicate(Component.translatable(key, event.appName(), event.detail()).getString()));
    }
    private String line(DesktopDialogueSelector.Selection selection) {
        return Component.translatable(selection.key(), selection.event().appName(), selection.event().detail()).getString();
    }
    private DesktopAwarenessPolicy.State policy() { return DesktopAwarenessSettings.policy().snapshot(); }
    private boolean allowed(DesktopDialogueEvent.Kind kind) {
        var settings = DesktopDialogueSettings.get();
        return kind == STORY ? facts.stories(settings.topics().contains(DesktopDialoguePreferences.Category.STORIES)) : settings.allows(kind);
    }
    private DesktopAwarenessPolicy.Companionship mode() { return schedule.effective(policy().options().companionship()); }
    private DesktopDialogueLocation location() {
        var snapshot = currentSnapshot.get();
        return snapshot == null ? null : DesktopDialogueLocation.capture(snapshot.presence().body(), window.awarenessScene().geometry(), System.nanoTime());
    }

    private void speak(DesktopDialogueSelector.Selection selection, boolean requested) {
        var event = selection.event();
        String fallback = line(selection);
        long token = generation.get(), revision = policy().version();
        boolean local = !ClientHooks.isApiEnabled();
        boolean configured = local ? LLMConfig.isLocalModelConnected() : !LLMConfig.isSetupIncompleteOrInvalid();
        if (!requested && DesktopDialoguePrompt.variable(event.kind()) && CompanionPreferences.get().aiNotices()
                && configured && schedule.requestReady(System.nanoTime(), mode())) {
            pendingEvent = event;
            pendingRequested = false;
            generating = true;
            try {
                pending = AIService.desktopCompanionLine(DesktopDialoguePrompt.task(event, selector.recentTopics(), trust,
                                Minecraft.getInstance().options.languageCode), Minecraft.getInstance().player.getUUID(), local,
                        () -> valid(token, revision, event, false) && CompanionPreferences.get().aiNotices(),
                        () -> {
                            if (!valid(token, revision, event, false)) return false;
                            if (!schedule.request(System.nanoTime(), mode())) { record(event, DesktopDialogueDiagnostics.Reason.AI_QUOTA); return false; }
                            record(event, DesktopDialogueDiagnostics.Reason.AI_REQUEST);
                            return true;
                        });
                pending.whenComplete((reply, error) -> Minecraft.getInstance().execute(() -> {
                    if (token != generation.get() || closed) return;
                    pending = null; pendingEvent = null; generating = false; pendingRequested = false;
                    if (!valid(token, revision, event, false)) {
                        record(event, event.fresh(System.nanoTime()) ? DesktopDialogueDiagnostics.Reason.FACT_CHANGED : DesktopDialogueDiagnostics.Reason.EXPIRED);
                        schedule.failed(System.nanoTime()); return;
                    }
                    String accepted = error == null ? textGuard.accept(reply, event) : "";
                    if (accepted.isBlank()) record(event, DesktopDialogueDiagnostics.Reason.AI_FALLBACK);
                    deliver(selection, accepted.isBlank() ? fallback : accepted, false, token, revision);
                }));
            } catch (RuntimeException error) {
                pending = null; pendingEvent = null; generating = false; pendingRequested = false;
                record(event, DesktopDialogueDiagnostics.Reason.AI_FALLBACK);
                deliver(selection, fallback, false, token, revision);
            }
        } else {
            if (!requested && DesktopDialoguePrompt.variable(event.kind()) && CompanionPreferences.get().aiNotices()
                    && configured && !schedule.requestReady(System.nanoTime(), mode())) record(event, DesktopDialogueDiagnostics.Reason.AI_QUOTA);
            deliver(selection, fallback, requested, token, revision);
        }
    }

    private void deliver(DesktopDialogueSelector.Selection selection, String text, boolean requested, long token, long revision) {
        var event = selection.event();
        var delivery = new DesktopDialogueDelivery(text, requested, event.kind() == DRAG_HOLD_COMPLAINT, () -> valid(token, revision, event, requested));
        pending = delivery.result();
        pendingEvent = event;
        pendingRequested = requested;
        generating = false;
        delivery.result().whenComplete((displayed, error) -> Minecraft.getInstance().execute(() -> {
            if (token != generation.get() || closed) return;
            pending = null; pendingEvent = null; generating = false; pendingRequested = false;
            long now = System.nanoTime();
            if (error != null || displayed == null || displayed.isBlank()) {
                record(event, DesktopDialogueDiagnostics.Reason.NO_RECEIPT);
                if (event.kind().ordinary && !requested) schedule.failed(now);
                return;
            }
            record(event, DesktopDialogueDiagnostics.Reason.DISPLAYED);
            selector.delivered(selection, now);
            textGuard.displayed(displayed);
            if (event.kind() == EDGE || event.kind() == DISPLAY) DesktopDialogueMilestones.mark(milestoneScope, event.kind().key());
            if (event.kind().ordinary && !requested) schedule.delivered(now, mode(), event.kind().question(), random);
            else if (event.kind() == ARRIVAL || event.kind() == REVISIT) schedule.statusDelivered(now);
            else schedule.feedbackDelivered(now);
            topic.displayed(displayed, selection, now, revision);
            script.displayed(selection, now);
            if (event.kind().application()) relatedApp = event.appId();
            if (DesktopDialogueSettings.get().speech() && !window.dialogueSuspended()) {
                speech = TtsSpeechService.getInstance().speakProactive(displayed, () -> !closed && token == generation.get()
                        && bindingValid.getAsBoolean() && revision == policy().version() && DesktopDialogueSettings.get().speech()
                        && !window.dialogueSuspended());
            }
        }));
        window.offerDialogue(delivery);
    }

    private boolean valid(long token, long revision, DesktopDialogueEvent event, boolean requested) {
        long now = System.nanoTime();
        if (closed || token != generation.get() || !bindingValid.getAsBoolean() || !deliveryValid.getAsBoolean()
                || (requested ? window.requestedDialogueSuspended() : window.dialogueSuspended())
                || revision != policy().version() || chatting != 0 || !requested && Minecraft.getInstance().screen != null) return false;
        // Native presentation checks input/bubble occupancy before showing. Its own bubble must not revoke the receipt.
        if (!requested && (!allowed(event.kind())
                || event.kind().ordinary && !schedule.deliveryAllowed(now, mode(), event.kind().question()))) return false;
        return relevant(event, now);
    }
    private boolean relevant(DesktopDialogueEvent event, long now) {
        if (!DesktopDialogueRelevance.test(event, currentSnapshot.get(), window.awarenessScene().geometry(), policy(), now)) return false;
        var prefs = CompanionPreferences.get();
        if ((event.kind() == QUARTER_HOUR || event.kind() == BREAK) && !prefs.trackTime() || event.kind() == NIGHT && !prefs.realClock()) return false;
        return facts.relevant(event, location(), DesktopDialogueSettings.get().topics().contains(DesktopDialoguePreferences.Category.STORIES), now);
    }
    public void interrupt() {
        cancelPending(DesktopDialogueDiagnostics.Reason.INTERRUPTED); events.discard(DesktopDialogueDiagnostics.Reason.INTERRUPTED);
        if (speech != null) {
            try { speech.close(); } catch (Exception ignored) { }
            speech = null;
        }
    }
    private void cancelPending(DesktopDialogueDiagnostics.Reason reason) {
        generation.incrementAndGet();
        if (pending != null) {
            if (pendingEvent != null) record(pendingEvent, reason);
            pending.cancel(false); schedule.failed(System.nanoTime());
        }
        pending = null; pendingEvent = null; generating = false; pendingRequested = false;
    }
    @Override public void close() {
        if (closed) return;
        closed = true; interrupt(); topic.clear(); script.clear(); cues.clear(); facts.clearPlaces();
        diagnostics.enable(false);
        try { policyListener.close(); } catch (Exception ignored) { }
    }
}
