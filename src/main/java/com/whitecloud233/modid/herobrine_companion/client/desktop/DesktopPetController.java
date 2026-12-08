package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopAvatar;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.DesktopRenderPass;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import com.whitecloud233.modid.herobrine_companion.client.desktop.window.Win32DesktopWindow;
import com.whitecloud233.modid.herobrine_companion.client.desktop.window.Win32DesktopAwarenessSource;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessLease;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext;
import com.whitecloud233.modid.herobrine_companion.client.gui.DesktopAwarenessConsentScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.CompanionSettingsScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroDesktopCrossingScreen;
import com.whitecloud233.modid.herobrine_companion.client.service.ConversationStore;
import com.whitecloud233.modid.herobrine_companion.client.service.ConversationTarget;
import com.whitecloud233.modid.herobrine_companion.client.service.DesktopChatGateway;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.network.desktop.DesktopTravelChannel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFWNativeWin32;

import java.util.Locale;
import java.util.UUID;

public final class DesktopPetController {
    private static final DesktopPetController INSTANCE = new DesktopPetController();
    private volatile long generation;
    private ClientLevel level;
    private UUID heroId;
    private int entityId;
    private ConversationTarget conversation;
    private DesktopPetOptions options;
    private LatestFrameMailbox frames;
    private LatestFrameMailbox crossingFrames;
    private DesktopCrossingTexture crossingTexture;
    private DesktopRenderPass renderer;
    private DesktopPetWindow window;
    private DesktopChatGateway chat;
    private DesktopAwarenessSession awareness;
    private DesktopCompanionship companionship;
    private DesktopCompanionshipSchedule dialogueSchedule = new DesktopCompanionshipSchedule();
    private DesktopDialogueSelector dialogueSelector = new DesktopDialogueSelector();
    private com.whitecloud233.modid.herobrine_companion.client.service.DesktopDialogueText dialogueText = new com.whitecloud233.modid.herobrine_companion.client.service.DesktopDialogueText();
    private long nextAwarenessView;
    private DesktopTravelSession travel;
    private UUID pendingReturn;
    private DesktopPresenceContext.Phase inactivePresence = DesktopPresenceContext.Phase.GAME;
    private com.whitecloud233.modid.herobrine_companion.entity.ai.learning.SimpleNeuralNetwork.MindState departureMindState;
    private DesktopAvatar avatar;
    private DesktopScreenAnchor screenAnchor;
    private DesktopCrossingEdge crossingEdge = DesktopCrossingEdge.RIGHT;
    private final DesktopWorldMonitor worldMonitor = new DesktopWorldMonitor();
    private ResourceLocation departureDimension;
    private double departureX;
    private double departureY;
    private double departureZ;
    private long departureStartedAtNanos;
    private long returnStartedAtNanos;
    private boolean hasDepartureAnchor;
    private long gameWindow;
    private long nextFrame;
    private long nextControl;
    private long renderedFrames;
    private boolean prepared;
    private boolean departureRequested;
    private String statusKey = "stopped";

    private DesktopPetController() { }
    public static DesktopPetController get() { return INSTANCE; }
    public static boolean supported() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")
                && System.getProperty("os.arch", "").equalsIgnoreCase("amd64");
    }
    public boolean active() { return travel != null; }
    public boolean away() { return travel != null && travel.phase() == DesktopTravelSession.Phase.AWAY; }
    public String statusKey() { return statusKey; }
    public long renderedFrames() { return renderedFrames; }
    public int displayedSize() { return window == null ? DesktopPetSettings.get().size() : window.size(); }
    public DesktopCrossingTexture crossingTexture() { return crossingTexture; }
    public DesktopScreenAnchor screenAnchor() { return screenAnchor; }
    public DesktopCrossingEdge crossingEdge() { return crossingEdge; }
    public boolean hasDepartureAnchor() { return hasDepartureAnchor; }
    public ResourceLocation departureDimension() { return departureDimension; }
    public double departureX() { return departureX; }
    public double departureY() { return departureY; }
    public double departureZ() { return departureZ; }
    public float departureAnchorWeight() {
        if (!hasDepartureAnchor || travel == null) return 0F;
        long now = System.nanoTime();
        if (returnStartedAtNanos > 0L) {
            float elapsed = (now - returnStartedAtNanos) / 1_000_000_000F;
            return Math.max(0F, Math.min(1F, 1F - elapsed / 0.45F));
        }
        if (travel.phase() == DesktopTravelSession.Phase.PREPARING) return 0F;
        float elapsed = (now - departureStartedAtNanos) / 1_000_000_000F;
        return Math.max(0F, Math.min(1F, elapsed / 0.35F));
    }
    public float crossingPhase() {
        if (travel == null) return 1;
        return switch (travel.phase()) {
            case PREPARING, RESTORING -> 0;
            case COMMITTING, AWAY -> 1;
            case EXITING -> travel.progress(System.nanoTime());
            case ENTERING -> 1 - travel.progress(System.nanoTime());
        };
    }
    public boolean hidesWorldHero(UUID id) {
        return travel != null && heroId.equals(id) && travel.phase() != DesktopTravelSession.Phase.PREPARING;
    }

    public void start(int id) {
        Minecraft mc = Minecraft.getInstance();
        if (active()) return;
        if (pendingReturn != null) { statusKey = "entering"; return; }
        if (!supported()) { statusKey = "unsupported"; return; }
        if (mc.level == null || mc.player == null || mc.getConnection() == null) { statusKey = "world_unavailable"; return; }
        if (mc.getWindow().isFullscreen()) { statusKey = "windowed_required"; return; }
        if (!DesktopTravelChannel.INSTANCE.remoteSupports(mc.getConnection().getConnection())) { statusKey = "server_unsupported"; return; }
        if (!(mc.level.getEntity(id) instanceof HeroEntity hero) || !hero.isAlive()
                || !mc.player.getUUID().equals(hero.getOwnerUUID()) || hero.isChallengeActiveState()) {
            statusKey = "hero_unavailable"; return;
        }
        DesktopScreenAnchor anchor = com.whitecloud233.modid.herobrine_companion.client.desktop.render.HeroScreenAnchors.find(hero.getUUID());
        // A visible hero supplies the animation origin; otherwise the crossing path uses its default entrance.
        if (!DesktopAwarenessSettings.policy().snapshot().options().choiceMade()) {
            ClientLevel consentLevel = mc.level;
            UUID consentHero = hero.getUUID();
            mc.setScreen(new DesktopAwarenessConsentScreen(mc.screen, () -> {
                if (mc.level == consentLevel && mc.level.getEntity(id) instanceof HeroEntity current
                        && consentHero.equals(current.getUUID())) start(id);
            }));
            return;
        }
        long lifetime = ++generation;
        screenAnchor = anchor;
        crossingEdge = DesktopCrossingEdge.RIGHT;
        departureDimension = mc.level.dimension().location();
        departureX = hero.getX();
        departureY = hero.getY();
        departureZ = hero.getZ();
        departureStartedAtNanos = System.nanoTime();
        returnStartedAtNanos = 0L;
        hasDepartureAnchor = true;
        worldMonitor.reset();
        level = mc.level; entityId = id; heroId = hero.getUUID();
        departureMindState = hero.getMindState();
        pendingReturn = null;
        conversation = ConversationStore.getInstance().captureTarget(mc.player.getUUID());
        options = DesktopPetSettings.get();
        travel = new DesktopTravelSession(UUID.randomUUID(), System.nanoTime());
        try {
            avatar = DesktopAvatar.capture(hero);
            frames = new LatestFrameMailbox(options.size());
            crossingFrames = new LatestFrameMailbox(options.size());
            renderer = new DesktopRenderPass();
            gameWindow = GLFWNativeWin32.glfwGetWin32Window(mc.getWindow().getWindow());
            crossingTexture = new DesktopCrossingTexture(options.size());
            window = new Win32DesktopWindow(options, labels(), interactionProfile(hero.getTrustLevel()), new DesktopPetActions() {
                @Override public void chat(UUID requestId, String text) {
                    mc.execute(() -> {
                        if (lifetime != generation || chat == null) return;
                        if (companionship != null) companionship.interrupt();
                        chat.submit(requestId, text);
                    });
                }
                @Override public void dialogueEvent(DesktopDialogueEvent event) { mc.execute(() -> {
                    if (lifetime == generation && away() && companionship != null) companionship.offer(event);
                }); }
                @Override public void dragCompleted(long now) { mc.execute(() -> {
                    if (lifetime == generation && away() && companionship != null) companionship.dragCompleted(now);
                }); }
                @Override public void dialogueInteraction(long now) { mc.execute(() -> {
                    if (lifetime == generation && away() && companionship != null) companionship.interaction(now);
                }); }
                @Override public void dialogueChatOpened(long now) { mc.execute(() -> {
                    if (lifetime == generation && away() && companionship != null) companionship.chatOpened(now);
                }); }
                @Override public void dialogueControl(String command) { mc.execute(() -> {
                    if (lifetime == generation && away() && companionship != null) {
                        String reply = companionship.control(command);
                        if (reply != null && !reply.isBlank()) notice(reply);
                    }
                }); }
                @Override public void cancelChat() { mc.execute(() -> { if (lifetime == generation && chat != null) chat.cancel(); }); }
                @Override public void closePet() { mc.execute(() -> { if (lifetime == generation) requestReturn(); }); }
                @Override public void companionSettings() { mc.execute(() -> {
                    if (lifetime == generation) mc.setScreen(new CompanionSettingsScreen(mc.screen));
                }); }
                @Override public void pauseAwareness() { mc.execute(() -> {
                    if (lifetime != generation) return;
                    var policy = DesktopAwarenessSettings.policy().snapshot();
                    if (policy.enabled()) DesktopAwarenessSettings.save(policy.options().withEnabled(false));
                    else mc.setScreen(new DesktopAwarenessConsentScreen(mc.screen, () -> { }));
                    nextAwarenessView = 0;
                }); }
                @Override public void resize(int size) { mc.execute(() -> {
                    if (lifetime == generation && away()) DesktopPetSettings.save(DesktopPetSettings.get().withSize(size));
                }); }
                @Override public void toggleClickThrough(boolean enabled) { mc.execute(() -> {
                    if (lifetime == generation) syncClickThrough(enabled);
                }); }
                @Override public void toggleSound(boolean enabled) { mc.execute(() -> {
                    if (lifetime == generation) setSoundEnabled(enabled);
                }); }
                @Override public void playSound(DesktopPetActions.SoundCue cue) { DesktopSoundFeedback.play(cue); }
                @Override public void failed(Throwable failure) { mc.execute(() -> { if (lifetime == generation) fail(failure); }); }
            }, frames);
            chat = new DesktopChatGateway(mc.player.getUUID(), this::chatBindingValid, window::updateChat,
                    () -> DesktopAwarenessSettings.policy().snapshot().version(),
                    text -> companionship == null ? null : companionship.localReply(text));
            awareness = new DesktopAwarenessSession(DesktopAwarenessSettings.policy(), new Win32DesktopAwarenessSource(), window);
            ConversationTarget dialogueBinding = conversation;
            DesktopAwarenessSession dialogueAwareness = awareness;
            companionship = new DesktopCompanionship(window, this::chatBindingValid, hero.getTrustLevel(), dialogueSchedule, dialogueSelector,
                    DesktopDialogueMilestones.scope(conversation.sessionKey(), mc.player.getUUID(), heroId),
                    () -> lifetime == generation && ConversationStore.getInstance().isCurrent(dialogueBinding)
                            && !com.whitecloud233.modid.herobrine_companion.client.tts.TtsSpeechService.getInstance().isSpeaking(),
                    dialogueAwareness::snapshot, new DesktopActiveTopic.Scope(conversation.conversationId(), heroId.toString(), lifetime), dialogueText);
            companionship.seedUserStatements(ConversationStore.getInstance().messages(conversation).stream()
                    .filter(message -> "user".equals(message.role())).map(ConversationStore.ConversationMessageSnapshot::content).toList());
            nextAwarenessView = 0;
            window.syncGameWindow(gameWindow, mc.getWindow().isFullscreen());
            window.visible(false);
            window.start();
            statusKey = "starting"; nextFrame = nextControl = 0; renderedFrames = 0; prepared = false;
            departureRequested = true;
            send(DesktopTravelChannel.REQUEST);
        } catch (RuntimeException | LinkageError error) { fail(error); }
    }

    public void travelStatus(DesktopTravelChannel.Status packet) {
        if (travel == null && pendingReturn != null && pendingReturn.equals(packet.token())) {
            if (packet.state() == DesktopTravelChannel.RETURNED || packet.state() == DesktopTravelChannel.REJECTED && "unsafe".equals(packet.reason())) {
                pendingReturn = null;
                inactivePresence = DesktopPresenceContext.Phase.GAME;
                generation++;
            } else if (packet.state() == DesktopTravelChannel.PREPARED || packet.state() == DesktopTravelChannel.DEPARTED) {
                var connection = Minecraft.getInstance().getConnection();
                if (connection != null && DesktopTravelChannel.INSTANCE.remoteSupports(connection.getConnection()))
                    DesktopTravelChannel.INSTANCE.sendToServer(new DesktopTravelChannel.Request(DesktopTravelChannel.RETURN, entityId, pendingReturn));
            }
            return;
        }
        if (travel == null || !travel.token().equals(packet.token())) return;
        if (packet.state() != DesktopTravelChannel.REJECTED && !heroId.equals(packet.hero())) return;
        if (packet.state() == DesktopTravelChannel.REJECTED) {
            LogUtils.getLogger().info("Desktop departure rejected by server: {}", packet.reason());
            inactivePresence = "unsafe".equals(packet.reason()) ? DesktopPresenceContext.Phase.GAME : DesktopPresenceContext.Phase.UNAVAILABLE;
            pendingReturn = "transfer_failed".equals(packet.reason()) ? travel.token() : null;
            cleanup(); statusKey = packet.reason().equals("unsafe") ? "unsafe" : "failed";
        } else if (packet.state() == DesktopTravelChannel.PREPARED && travel.phase() == DesktopTravelSession.Phase.PREPARING) prepared = true;
        else if (packet.state() == DesktopTravelChannel.DEPARTED && travel.phase() == DesktopTravelSession.Phase.COMMITTING) {
            travel.away(System.nanoTime()); window.placement(null); window.visible(true); statusKey = "running";
            if (awareness != null) awareness.phase(travel.phase());
            clearCrossingScreen();
        } else if (packet.state() == DesktopTravelChannel.RETURNED) {
            LogUtils.getLogger().info("Desktop original returned; client phase was {}", travel.phase());
            inactivePresence = DesktopPresenceContext.Phase.GAME;
            pendingReturn = null;
            cleanup();
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) mc.player.displayClientMessage(Component.translatable(
                    "gui.herobrine_companion.desktop.dialogue.line.return.0"), false);
        }
    }

    public void frame() {
        if (travel == null || window == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level || mc.player == null || mc.getConnection() == null) { stop(); return; }
        if (window.terminated().isDone()) {
            LogUtils.getLogger().warn("Desktop native window ended while the original was {}", travel.phase());
            stop(); return;
        }
        long now = System.nanoTime();
        if (travel.timedOut(now)) { stop(); statusKey = "failed"; return; }
        if (!window.isRunning()) return;
        window.syncGameWindow(gameWindow, mc.getWindow().isFullscreen());
        if (now >= nextControl) {
            nextControl = now + 1_000_000_000L;
            if (travel.phase() == DesktopTravelSession.Phase.COMMITTING) send(DesktopTravelChannel.COMMIT);
            if (travel.phase() == DesktopTravelSession.Phase.RESTORING) send(DesktopTravelChannel.RETURN);
        }
        if (travel.dueHeartbeat(now)) send(DesktopTravelChannel.HEARTBEAT);
        if (prepared && travel.phase() == DesktopTravelSession.Phase.PREPARING) {
            crossingEdge = Win32DesktopWindow.detectExitEdge(gameWindow, screenAnchor, options.size());
            departureStartedAtNanos = now;
            travel.exiting(now); mc.setScreen(new HeroDesktopCrossingScreen()); statusKey = "exiting";
            DesktopSoundFeedback.play(DesktopPetActions.SoundCue.CROSSING);
        }
        if (away()) {
            DesktopWorldAlert alert = worldMonitor.poll(mc.level, mc.player, true, DesktopPetController::alertText);
            if (alert != null) {
                if (companionship != null) companionship.interrupt();
                window.notifyWorldAlert(alert);
            }
        }
        DesktopPose pose = window.pose();
        boolean crossing = travel.phase() == DesktopTravelSession.Phase.EXITING || travel.phase() == DesktopTravelSession.Phase.ENTERING;
        if (crossing) {
            float p = travel.progress(now);
            boolean returning = travel.phase() == DesktopTravelSession.Phase.ENTERING;
            pose = pose.crossing(new DesktopCrossing(p, returning, crossingEdge));
            window.placement(new DesktopWindowPlacement(gameWindow, p, returning, screenAnchor, crossingEdge));
            window.visible(returning ? p < .24F : p >= .76F);
            if (p >= 1) {
                if (returning) { travel.restoring(now); window.visible(false); send(DesktopTravelChannel.RETURN); }
                else { travel.committing(now); send(DesktopTravelChannel.COMMIT); }
            }
        }
        if (awareness != null) {
            awareness.phase(travel.phase());
            if (now >= nextAwarenessView) {
                nextAwarenessView = now + 500_000_000L;
                window.updateAwareness(DesktopAwarenessPresentation.describe(awareness.snapshot()));
                if (companionship != null) companionship.tick(this);
            }
        }
        if (now < nextFrame) return;
        nextFrame = now + options.frameIntervalNanos();
        try {
            applySettings();
            if (renderer.render(pose, avatar, frames)) renderedFrames++;
            if (crossing && renderer.render(pose, avatar, crossingFrames)) crossingTexture.update(crossingFrames);
        } catch (RuntimeException | LinkageError error) { fail(error); }
    }

    private void applySettings() {
        if (!away()) return;
        DesktopPetOptions next = DesktopPetSettings.get();
        if (next.size() != frames.size()) frames.resize(next.size());
        options = next;
    }

    public void requestReturn() {
        if (travel == null) return;
        if (!away()) { stop(); return; }
        try {
            int size = window.size();
            frames.resize(size);
            crossingFrames.resize(size);
            if (crossingTexture.size() != size) {
                DesktopCrossingTexture next = new DesktopCrossingTexture(size);
                crossingTexture.close();
                crossingTexture = next;
            }
            if (chat != null) chat.cancel();
            if (companionship != null) companionship.close();
            crossingEdge = window.returnEdge(gameWindow);
            returnStartedAtNanos = System.nanoTime();
            DesktopSoundFeedback.play(DesktopPetActions.SoundCue.CROSSING);
            travel.entering(returnStartedAtNanos); statusKey = "entering";
            if (awareness != null) awareness.phase(travel.phase());
            Minecraft.getInstance().setScreen(new HeroDesktopCrossingScreen());
        } catch (RuntimeException | LinkageError error) { fail(error); }
    }

    public void syncClickThrough(boolean enabled) {
        DesktopPetSettings.save(DesktopPetSettings.get().withClickThrough(enabled));
        if (window != null) window.syncClickThrough(enabled);
    }

    public void syncAllowCursorNudge(boolean enabled) {
        DesktopPetSettings.save(DesktopPetSettings.get().withAllowCursorNudge(enabled));
        if (window != null) window.syncAllowCursorNudge(enabled);
    }

    public void setSoundEnabled(boolean enabled) {
        DesktopPetOptions updated = DesktopPetSettings.get().withSoundEnabled(enabled);
        DesktopPetSettings.save(updated);
        options = updated;
        if (window != null) window.syncSoundEnabled(enabled);
    }

    public void notifyJournalWritten(String kind) {
        if (window == null || !away()) return;
        String key = "message".equals(kind) ? "journal.note" : "journal.diary";
        window.notifyJournalWritten(text(key));
    }

    public void notifyExternalObservationCompleted() {
        if (window != null && away()) window.notifyExternalObservationCompleted();
    }

    public void notice(String text) { if (window != null && away()) window.updateChat(new DesktopChatUpdate(UUID.randomUUID(), text, true, false)); }
    public void periodicDialogue() {
        if (away() && companionship != null) companionship.offer(new DesktopDialogueEvent(DesktopDialogueEvent.Kind.PERIODIC, System.nanoTime()));
    }
    public boolean beginDialogueTurn(ConversationTarget target, String text) {
        return chatBindingValid() && conversation.equals(target) && companionship != null && companionship.beginUserTurn(text);
    }
    public java.util.List<DesktopActiveTopic.Entry> dialogueContext(ConversationTarget target) {
        return chatBindingValid() && conversation.equals(target) && companionship != null ? companionship.context() : java.util.List.of();
    }
    public void finishDialogueTurn(ConversationTarget target, long presence, boolean succeeded) {
        if (presence == generation && java.util.Objects.equals(conversation, target) && companionship != null) companionship.finishUserTurn(succeeded);
    }
    public void openChat() { if (window != null && away()) window.openChat(); }
    DesktopCompanionship dialogueSession() { return chatBindingValid() ? companionship : null; }
    public void recoverPosition() { if (window != null && away()) window.recoverPosition(); }
    private boolean chatBindingValid() {
        Minecraft mc = Minecraft.getInstance();
        return away() && mc.level == level && mc.player != null && ConversationStore.getInstance().isCurrent(conversation);
    }

    public long presenceGeneration() { return generation; }
    public com.whitecloud233.modid.herobrine_companion.entity.ai.learning.SimpleNeuralNetwork.MindState departureMindState() { return departureMindState; }

    public DesktopAwarenessLease captureAwareness(String question, boolean includeApplications) {
        if (awareness != null && travel != null) {
            awareness.phase(travel.phase());
            return awareness.capture(question, includeApplications);
        }
        var policy = DesktopAwarenessSettings.policy();
        var snapshot = DesktopAwarenessSnapshot.empty(policy.snapshot().version(), DesktopAwarenessSnapshot.Status.DISABLED)
                .withPresence(new DesktopPresenceContext(Minecraft.getInstance().level == null
                        ? DesktopPresenceContext.Phase.UNAVAILABLE : inactivePresence, null,
                        Minecraft.getInstance().level != null), System.nanoTime());
        return new DesktopAwarenessLease(policy,
                com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopContextSelector.select(snapshot, question),
                generation, () -> generation, System::nanoTime, includeApplications && inactivePresence != DesktopPresenceContext.Phase.GAME);
    }

    public DesktopAwarenessSnapshot awarenessSnapshot() { return awareness == null ? null : awareness.snapshot(); }
    public boolean ordinaryNoticeAllowed() {
        return chatBindingValid() && awareness != null && !window.dialogueSuspended() && !window.conversationBusy()
                && !com.whitecloud233.modid.herobrine_companion.client.tts.TtsSpeechService.getInstance().isSpeaking();
    }

    public void stop() {
        if (travel != null && departureRequested) {
            pendingReturn = travel.token();
            inactivePresence = DesktopPresenceContext.Phase.RESTORING;
            send(DesktopTravelChannel.RETURN);
        }
        cleanup();
    }

    public void disconnected() {
        stop();
        pendingReturn = null;
        inactivePresence = DesktopPresenceContext.Phase.GAME;
        dialogueSchedule = new DesktopCompanionshipSchedule();
        dialogueSelector = new DesktopDialogueSelector();
        dialogueText = new com.whitecloud233.modid.herobrine_companion.client.service.DesktopDialogueText();
    }

    private void cleanup() {
        generation++;
        if (awareness != null) awareness.close();
        awareness = null;
        if (companionship != null) companionship.close();
        companionship = null;
        travel = null; prepared = false; departureRequested = false;
        if (chat != null) chat.close(); chat = null;
        if (window != null) window.close(); window = null;
        if (frames != null) frames.close(); frames = null;
        if (crossingFrames != null) crossingFrames.close(); crossingFrames = null;
        if (avatar != null) avatar.close(); avatar = null;
        DesktopRenderPass previous = renderer; renderer = null;
        DesktopCrossingTexture previousTexture = crossingTexture; crossingTexture = null;
        Runnable release = () -> { if (previous != null) previous.close(); if (previousTexture != null) previousTexture.close(); };
        if (RenderSystem.isOnRenderThread()) release.run(); else RenderSystem.recordRenderCall(release::run);
        level = null; heroId = null; conversation = null; screenAnchor = null; options = null;
        departureMindState = null;
        hasDepartureAnchor = false; departureDimension = null; crossingEdge = DesktopCrossingEdge.RIGHT;
        returnStartedAtNanos = 0L; departureStartedAtNanos = 0L; worldMonitor.reset();
        statusKey = "stopped";
        clearCrossingScreen();
    }
    private void send(int action) {
        var mc = Minecraft.getInstance();
        if (travel != null && mc.getConnection() != null && DesktopTravelChannel.INSTANCE.remoteSupports(mc.getConnection().getConnection()))
            DesktopTravelChannel.INSTANCE.sendToServer(new DesktopTravelChannel.Request(action, entityId, travel.token()));
    }
    private static void clearCrossingScreen() { Minecraft mc = Minecraft.getInstance(); if (mc.screen instanceof HeroDesktopCrossingScreen) mc.setScreen(null); }
    private void fail(Throwable error) {
        LogUtils.getLogger().error("Desktop departure interrupted; requesting original return", error);
        stop(); statusKey = "failed";
    }
    private static DesktopLabels labels() {
        return new DesktopLabels(text("title"), text("chat"), text("stop"), text("recover"), text("topmost"), text("walking"),
                text("send"), text("cancel"), text("you"), text("thinking"), text("cancelled"), text("hint"),
                Component.translatable("gui.herobrine_companion.companion.title").getString(),
                text("smaller"), text("larger"), text("support_return"), text("sound"),
                text("dialogue.pause"), text("dialogue.resume"), text("dialogue.more"),
                new DesktopLabels.DialogueButtons(text("dialogue.button.chat"), text("dialogue.button.more"), text("dialogue.button.quiet")),
                text("click_through"), text("tray.tooltip"));
    }
    private static String alertText(DesktopWorldAlert.Kind kind) {
        return text("alert." + kind.key());
    }
    private static DesktopInteractionProfile interactionProfile(int trust) {
        java.util.Map<DesktopAction, String> replies = new java.util.EnumMap<>(DesktopAction.class);
        for (DesktopAction action : java.util.List.of(DesktopAction.HEAD_PAT, DesktopAction.PAT_SHY, DesktopAction.PAT_GUARDED,
                DesktopAction.CONJURE_CHAIR, DesktopAction.RIFT, DesktopAction.KNOCK, DesktopAction.VOID_CATCH))
            replies.put(action, text("reaction." + action.key()));
        return new DesktopInteractionProfile(trust, replies);
    }
    private static String text(String key) { return Component.translatable("gui.herobrine_companion.desktop." + key).getString(); }
}
