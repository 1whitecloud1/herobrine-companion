package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSource;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessView;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionDirector;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopBehaviorContext;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.LockSupport;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.random.RandomGenerator;

public final class Win32DesktopWindow implements DesktopPetWindow {
    private static final int WM_MOUSEACTIVATE = 0x0021;
    private static final int WM_MEASUREITEM = 0x002C;
    private static final int WM_DRAWITEM = 0x002B;
    private static final int WM_LBUTTONDOWN = 0x0201;
    private static final int WM_LBUTTONUP = 0x0202;
    private static final int WM_MOUSEMOVE = 0x0200;
    private static final int WM_RBUTTONUP = 0x0205;
    private static final int WM_MBUTTONUP = 0x0208;
    private static final int WM_MOUSEWHEEL = 0x020A;
    private static final int WM_CAPTURECHANGED = 0x0215;
    private final DesktopDragMood dragMood = new DesktopDragMood();
    private long nextResize = Long.MIN_VALUE;
    private final DesktopPetOptions options;
    private final DesktopLabels labels;
    private final DesktopInteractionProfile interactionProfile;
    private final DesktopActionDirector animations;
    private final RandomGenerator random;
    private final BooleanSupplier notificationFocus;
    private final DesktopPointerGesture pointer = new DesktopPointerGesture();
    private final DesktopClickRecognizer clicks = new DesktopClickRecognizer();
    private final DesktopClickInteractions interactions;
    private boolean bodyPressed;
    private final DesktopPointerBoundary pointerBoundary;
    private final DesktopCrackWipe crackWipe = new DesktopCrackWipe();
    private final DesktopCursorNudge cursorNudge;
    private final DesktopSeating seating = new DesktopSeating();
    private final DesktopPetActions actions;
    private final LatestFrameMailbox frames;
    private final AtomicBoolean stopping = new AtomicBoolean();
    private final AtomicReference<DesktopChatUpdate> chatUpdate = new AtomicReference<>();
    private final DesktopDialoguePresenter dialogue = new DesktopDialoguePresenter();
    private volatile boolean dialogueSuspended;
    private volatile boolean requestedDialogueSuspended;
    private boolean notificationQuiet = true;
    private long nextNotificationCheck;
    private long dragReleasedAt = Long.MIN_VALUE;
    private final AtomicBoolean openChat = new AtomicBoolean();
    private final AtomicBoolean recoverPosition = new AtomicBoolean();
    private final DesktopSceneSource sceneSource = new DesktopSceneSource();
    private final DesktopSceneActivity activity = new DesktopSceneActivity();
    private DesktopScene scene;
    private final DesktopWindowOrder order = new DesktopWindowOrder();
    private final AtomicReference<DesktopWindowPlacement> placement = new AtomicReference<>();
    private final AtomicReference<DesktopWorldAlert> worldAlert = new AtomicReference<>();
    private final AtomicReference<String> journalWritten = new AtomicReference<>();
    private final AtomicBoolean externalObservation = new AtomicBoolean();
    private final DesktopFxDirector fx;
    private volatile boolean visibleRequested = true;
    private volatile boolean soundEnabled;
    private volatile boolean allowCursorNudge;
    private volatile boolean clickThrough;
    private boolean transparentStyle;
    private DesktopTrayIcon tray;
    private volatile long gameWindowHandle;
    private volatile boolean gameFullscreen;
    private final CompletableFuture<Void> terminated = new CompletableFuture<>();
    private volatile DesktopPose pose = DesktopPose.IDLE;
    private volatile DesktopPresenceContext.Body presenceBody = DesktopPresenceContext.Body.UNKNOWN;
    private volatile DesktopAwarenessSource.SceneInput awarenessScene = DesktopAwarenessSource.SceneInput.EMPTY;
    private final AtomicReference<DesktopAwarenessView> awarenessView = new AtomicReference<>();
    private volatile boolean conversationBusy;
    private volatile int displayedSize;
    private volatile boolean running;
    private volatile HWND window;
    private DesktopChatWindow chat;
    private DesktopSpeechBubble bubble;
    private DesktopContextMenu contextMenu;
    private DesktopMotion motion;
    private boolean shown;
    private boolean dragging;
    private int pointingHand = 1;
    private boolean topmost;
    private boolean walking;
    private DesktopWindowPlacement previousPlacement;
    private final DesktopCrossingPosition crossingPosition = new DesktopCrossingPosition();
    private POINT returnOrigin;
    private long revealUntil;
    private long recoveryRevealUntil;
    private long worldAlertRevealUntil;
    private boolean fullscreenLastTick;
    private long worldAlertLookUntil;
    private long worldAlertMenuUntil;
    private DesktopAction lastSoundAction = DesktopAction.NONE;
    private boolean wasRiftTeleporting;
    private boolean knockTap1;
    private boolean knockTap2;

    public Win32DesktopWindow(DesktopPetOptions options, DesktopLabels labels,
                              DesktopPetActions actions, LatestFrameMailbox frames) {
        this(options, labels, DesktopInteractionProfile.DEFAULT, actions, frames);
    }

    public Win32DesktopWindow(DesktopPetOptions options, DesktopLabels labels, DesktopInteractionProfile interactionProfile,
                              DesktopPetActions actions, LatestFrameMailbox frames) {
        this(options, labels, interactionProfile, actions, frames, new Random());
    }

    Win32DesktopWindow(DesktopPetOptions options, DesktopLabels labels, DesktopInteractionProfile interactionProfile,
                       DesktopPetActions actions, LatestFrameMailbox frames, RandomGenerator random) {
        this(options, labels, interactionProfile, actions, frames, random, DesktopAwarenessNative::focusMode);
    }

    Win32DesktopWindow(DesktopPetOptions options, DesktopLabels labels, DesktopInteractionProfile interactionProfile,
                       DesktopPetActions actions, LatestFrameMailbox frames, RandomGenerator random, BooleanSupplier notificationFocus) {
        this.options = options;
        this.notificationFocus = notificationFocus;
        this.labels = labels;
        this.interactionProfile = interactionProfile;
        this.random = random;
        this.pointerBoundary = new DesktopPointerBoundary(random);
        this.cursorNudge = new DesktopCursorNudge(random);
        this.animations = new DesktopActionDirector(random);
        this.fx = new DesktopFxDirector(random, () -> java.time.LocalTime.now().getHour());
        this.interactions = new DesktopClickInteractions(animations, fx, actions, this::playSound, interactionProfile.trust());
        this.actions = actions;
        this.frames = frames;
        displayedSize = options.size();
        topmost = options.alwaysOnTop();
        walking = options.walking();
        soundEnabled = options.soundEnabled();
        allowCursorNudge = options.allowCursorNudge();
        clickThrough = options.clickThrough();
    }

    public static DesktopCrossingEdge detectExitEdge(long gameWindow, DesktopScreenAnchor anchor, int petSize) {
        return DesktopCrossingPosition.detectExitEdge(gameWindow, anchor, petSize);
    }

    public void start() {
        Thread thread = new Thread(this::run, "Herobrine desktop window");
        thread.setDaemon(true);
        thread.start();
    }

    public DesktopPose pose() { return pose; }
    @Override public DesktopPresenceContext.Body presenceBody() { return presenceBody; }
    @Override public DesktopAwarenessSource.SceneInput awarenessScene() { return awarenessScene; }
    @Override public void updateAwareness(DesktopAwarenessView view) { awarenessView.set(view); }
    @Override public boolean conversationBusy() { return conversationBusy; }
    @Override public int size() { return displayedSize; }
    public boolean isRunning() { return running && !stopping.get(); }
    public CompletableFuture<Void> terminated() { return terminated; }
    public void openChat() { openChat.set(true); }
    public void updateChat(DesktopChatUpdate update) { chatUpdate.set(update); }
    @Override public void offerDialogue(DesktopDialogueDelivery delivery) { dialogue.offer(delivery); }
    @Override public boolean dialogueSuspended() { return dialogueSuspended; }
    @Override public boolean requestedDialogueSuspended() { return requestedDialogueSuspended; }
    @Override public void visible(boolean value) { visibleRequested = value; }
    @Override public void placement(DesktopWindowPlacement value) { placement.set(value); }
    @Override public void recoverPosition() { recoverPosition.set(true); }
    @Override public void notifyWorldAlert(DesktopWorldAlert alert) { if (alert != null) worldAlert.set(alert); }
    @Override public void notifyJournalWritten(String message) { if (message != null) journalWritten.set(message); }
    @Override public void notifyExternalObservationCompleted() { externalObservation.set(true); }
    @Override public void syncClickThrough(boolean enabled) { clickThrough = enabled; }
    @Override public void syncAllowCursorNudge(boolean enabled) { allowCursorNudge = enabled; }
    @Override public void syncSoundEnabled(boolean enabled) { soundEnabled = enabled; }
    @Override public void syncGameWindow(long handle, boolean fullscreen) {
        gameWindowHandle = handle;
        gameFullscreen = fullscreen;
    }
    @Override public DesktopCrossingEdge returnEdge(long gameWindow) {
        DesktopMotion current = motion;
        if (current == null) return DesktopCrossingEdge.RIGHT;
        int size = current.size();
        return crossingPosition.detectReturnEdge(gameWindow, current.x() + size / 2, visualY() + size / 2);
    }

    private void run() {
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass windowClass = new NativeWindowClass(this::procedure);
             DesktopFramePresenter presenter = new DesktopFramePresenter(frames)) {
            motion = new DesktopMotion(DesktopDpiContext.workArea(null), options.size(), random);
            window = User32.INSTANCE.CreateWindowEx(WinUser.WS_EX_LAYERED | 0x00000080 | 0x08000000,
                    windowClass.name(), labels.title(), WinUser.WS_POPUP,
                    motion.x(), motion.y(), options.size(), options.size(), null, null, windowClass.instance(), null);
            if (window == null) throw new IllegalStateException("Cannot create desktop pet window");
            try {
                chat = new DesktopChatWindow(labels, actions, this::chatHandleCreated);
                bubble = new DesktopSpeechBubble(window, labels.dialogueButtons(), command -> {
                    if (command.equals("chat with me")) openChat();
                    else actions.dialogueControl(command);
                });
                contextMenu = new DesktopContextMenu();
                tray = new DesktopTrayIcon(window, labels.trayTooltip());
                order.update(window, topmost, false, null);
                running = true;
                pump(presenter);
            } finally {
                running = false;
                dialogue.close();
                if (tray != null) tray.close();
                tray = null;
                if (contextMenu != null) contextMenu.close();
                contextMenu = null;
                if (chat != null) chat.close();
                chat = null;
                if (bubble != null) bubble.close();
                bubble = null;
                cancelPointer();
                if (window != null) User32.INSTANCE.DestroyWindow(window);
                window = null;
            }
        } catch (RuntimeException | LinkageError error) {
            actions.failed(error);
        } finally {
            running = false;
            stopping.set(true);
            frames.close();
            terminated.complete(null);
        }
    }

    private void chatHandleCreated(long handle) {
        var excluded = new java.util.HashSet<>(awarenessScene.companionWindows());
        excluded.add(handle);
        awarenessScene = new DesktopAwarenessSource.SceneInput(awarenessScene.geometry(), excluded, handle);
    }

    private void pump(DesktopFramePresenter presenter) {
        WinUser.MSG message = new WinUser.MSG();
        long lastTick = System.nanoTime();
        while (!stopping.get()) {
            for (int count = 0; count < 64 && User32.INSTANCE.PeekMessage(message, null, 0, 0, 1); count++) {
                if (message.message == WinUser.WM_QUIT) {
                    stopping.set(true);
                    break;
                }
                if (chat.handles(message)) continue;
                User32.INSTANCE.TranslateMessage(message);
                User32.INSTANCE.DispatchMessage(message);
            }
            if (stopping.get()) break;
            DesktopAwarenessView view = awarenessView.getAndSet(null);
            if (view != null) chat.updateAwareness(view);
            long now = System.nanoTime();
            if (openChat.getAndSet(false)) chat.open(motion.x(), motion.y());
            DesktopChatUpdate update = chatUpdate.getAndSet(null);
            if (update != null) {
                chat.update(update);
                boolean quiet = motion.fullscreen() || motion.occupancy() == DesktopScene.Occupancy.MAXIMIZED;
                boolean topicGlitch = !quiet && DesktopFxDirector.isBoundaryTopic(update.text());
                if (topicGlitch) fx.notifyChatTopic(update.text());
                bubble.show(update.text(), update.finished(), !quiet && (update.glitch() || topicGlitch), false);
            }
            String topicSubmitted = chat.consumeSubmittedText();
            if (topicSubmitted != null) fx.notifyChatTopic(topicSubmitted);
            if (externalObservation.getAndSet(false)) fx.notifyExternalObservation();
            DesktopWorldAlert pendingAlert = worldAlert.getAndSet(null);
            String writtenNote = journalWritten.getAndSet(null);
            POINT cursor = new POINT();
            boolean cursorKnown = User32.INSTANCE.GetCursorPos(cursor);
            DesktopWindowPlacement crossing = placement.get();
            if (crossing != null && crossing.gameWindow() != 0) gameWindowHandle = crossing.gameWindow();
            boolean animating = crossing != null;
            updateClickThrough(clickThrough && !animating);
            boolean freshFrame = presenter.update(motion, !pointer.pressed() && (!animating || crossing.returning()));
            displayedSize = motion.size();
            motion.alwaysOnTop(topmost);
            if (shown && !animating) {
                var excluded = new java.util.HashSet<Long>();
                excluded.add(DesktopSceneSource.handle(window));
                excluded.add(chat.handle());
                excluded.add(bubble.handle());
                scene = sceneSource.poll(now, excluded, pose.action().action().peekSide() != 0
                        || pose.action().action() == DesktopAction.WINDOW_CLIMB, gameWindowHandle, gameFullscreen);
                awarenessScene = new DesktopAwarenessSource.SceneInput(scene, excluded, chat.handle());
                motion.setScene(scene);
                if (recoverPosition.getAndSet(false)) {
                    cancelPointer();
                    seating.reset();
                    pose = pose.sitting(0);
                    motion.recover(DesktopDpiContext.workArea(null));
                    fx.triggerActionSeedBump();
                    recoveryRevealUntil = now + 3_000_000_000L;
                    actions.dialogueEvent(new DesktopDialogueEvent(DesktopDialogueEvent.Kind.RECOVERED, now));
                }
            }
            if (crossing == null && previousPlacement != null && !previousPlacement.returning()) {
                POINT landed = crossingPosition.position(new DesktopWindowPlacement(previousPlacement.gameWindow(), 1, false,
                        previousPlacement.anchor(), previousPlacement.edge()), motion.size(), null);
                motion.moveTo(landed.x, landed.y);
                fx.notifyCrossingFinished();
            }
            if (crossing != null && crossing.returning() && (previousPlacement == null || !previousPlacement.returning()))
                returnOrigin = new POINT(motion.x(), visualY());
            double delta = (now - lastTick) / 1_000_000_000.0;
            boolean fullscreen = !animating && motion.fullscreen();
            long foregroundWindow = DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow());
            boolean gameForegroundFullscreen = gameFullscreen && gameWindowHandle != 0 && foregroundWindow == gameWindowHandle;
            if (fullscreen && !fullscreenLastTick) {
                revealUntil = 0;
                worldAlertRevealUntil = 0;
                bubble.hide();
            }
            fullscreenLastTick = fullscreen;
            if (gameForegroundFullscreen) {
                worldAlertRevealUntil = worldAlertLookUntil = 0;
            }
            if (pendingAlert != null && DesktopWorldAlertPolicy.shouldNotify(shown && visibleRequested, animating,
                    gameWindowHandle, gameFullscreen, foregroundWindow)) {
                motion.suspendSpatialInteractions();
                animations.reactToWorldAlert();
                worldAlertLookUntil = now + 4_500_000_000L;
                worldAlertMenuUntil = now + 20_000_000_000L;
                worldAlertRevealUntil = now + 2_500_000_000L;
                bubble.show(pendingAlert.message(), true, !fullscreen, true);
                playSound(DesktopPetActions.SoundCue.WORLD_ALERT);
            }
            if (writtenNote != null && shown && visibleRequested && !animating && !fullscreen) {
                animations.reactToJournalWrite();
                if (!chat.thinking() && !writtenNote.isBlank()) bubble.show(writtenNote, true, true, false);
                playSound(DesktopPetActions.SoundCue.JOURNAL_WRITE);
            }
            boolean alertRevealed = now < worldAlertRevealUntil;
            boolean interactive = shown && visibleRequested && !animating && (!motion.hiddenByFullscreen()
                    || alertRevealed || now < recoveryRevealUntil || dragging);
            if (now >= nextNotificationCheck) {
                notificationQuiet = notificationFocus.getAsBoolean();
                nextNotificationCheck = now + 500_000_000L;
            }
            requestedDialogueSuspended = !interactive || fullscreen;
            dialogueSuspended = requestedDialogueSuspended || notificationQuiet;
            if (!interactive) {
                cancelPointer();
                motion.suspendSpatialInteractions();
            }
            DesktopAction boundaryReaction = pointerBoundary.advance(delta, interactionProfile.trust(),
                    interactive && !fullscreen && !dragging && !pointer.pressed() && !chat.visible() && !chat.thinking() && !motion.riftTeleporting(),
                    !pose.walking() && !pose.action().active() && !pointer.pressed(),
                    cursor.x, cursor.y, motion.x(), visualY(), motion.size());
            if (boundaryReaction != DesktopAction.NONE && animations.reactToPointer(boundaryReaction)) {
                if (boundaryReaction.dodgeSide() != 0) {
                    cancelPointer();
                    motion.moveTo(motion.x(), visualY());
                    seating.reset();
                    pose = pose.sitting(0);
                    motion.dodge(boundaryReaction.dodgeSide());
                    revealUntil = Math.max(revealUntil, now + 1_200_000_000L);
                } else pointingHand = cursor.x < motion.feetX() ? -1 : 1;
            }
            if (interactive && bodyPressed && !dragging && clicks.held(now / 1_000_000)) moveDrag();
            if (interactive && !dragging && pointer.advance(delta)) interactions.headPat();
            DesktopPose movement = motion.advance(delta, walking && !animating && shown && !animations.holdingPosition()
                    && !seating.holdingPosition() && !pointer.pressed(), dragging,
                    chat.visible() || !shown, cursor.x, cursor.y - DesktopSeating.windowOffset(motion.size(), pose.sitting()),
                    DesktopSeating.windowOffset(motion.size(), pose.sitting()));
            if (!motion.standingOnWindow() && pose.sitting() > 0) seating.reset();
            boolean cursorNear = Math.abs(cursor.x - motion.feetX()) < motion.size() * .3
                    && Math.abs(cursor.y - visualY() - motion.size() * .3) < motion.size() * .3;
            var observation = activity.observe(scene, cursor.x, cursor.y);
            float previousCrackLife = pose.fx().crackLife();
            var previousAction = pose.action();
            DesktopScene.WindowId support = motion.standingOnWindow() ? motion.supportingWindow() : null;
            boolean gameEdge = support != null && gameWindowHandle != 0 && support.handle() == gameWindowHandle && !gameFullscreen;
            pose = animations.advance(delta, movement.sitting(pose.sitting()), new DesktopBehaviorContext(interactive,
                    support, chat.visible(), chat.thinking(), cursorNear, observation.cursorActive(), observation.sceneChanged(),
                    motion.occupancy(), gameEdge, !movement.walking() && !dragging && !motion.riftTeleporting()
                    && DesktopTaskbarClock.near(scene, motion.feetX(), motion.feetY(), motion.size(), motion.occupancy())));
            if (dragging) {
                if (dragMood.hold(now / 1_000_000)) dragComplaint(now, true);
                pose = pose.action(dragMood.wriggle(now / 1_000_000));
            }
            pose = pose.sitting(seating.advance(delta, animations.sitting(), motion.standingOnWindow(), !interactive || dragging));
            pose = interactions.aim(pose, (cursor.x - (float) motion.x()) / motion.size(), (cursor.y - (float) visualY()) / motion.size(), pointingHand);
            if (now < worldAlertLookUntil && !animating && !dragging && gameWindowHandle != 0) {
                RECT gameRect = new RECT();
                HWND gameHwnd = new HWND(Pointer.createConstant(gameWindowHandle));
                if (User32.INSTANCE.IsWindow(gameHwnd) && User32.INSTANCE.GetWindowRect(gameHwnd, gameRect)
                        && gameRect.right > gameRect.left && gameRect.bottom > gameRect.top) {
                    float cx = (gameRect.left + gameRect.right) * 0.5F;
                    float cy = (gameRect.top + gameRect.bottom) * 0.5F;
                    float alertYaw = clamp((cx - (float) motion.feetX()) / motion.size() * 26F, -35F, 35F);
                    float alertPitch = clamp((cy - (float) visualY() - motion.size() * .28F) / motion.size() * 22F, -25F, 25F);
                    pose = pose.withLook(alertYaw, alertPitch);
                }
            }
            if (motion.consumeLandedPulse() && !fullscreen) fx.notifyLanded();
            boolean riftTeleporting = motion.riftTeleporting();
            if (!wasRiftTeleporting && riftTeleporting && (!fullscreen || now < recoveryRevealUntil))
                playSound(DesktopPetActions.SoundCue.RIFT);
            wasRiftTeleporting = riftTeleporting;
            boolean actionJustStarted = pose.action().active() && (pose.action().action() != previousAction.action()
                    || pose.action().progress() < previousAction.progress());
            if (actionJustStarted) {
                fx.triggerActionSeedBump();
                if (pose.action().action() == DesktopAction.KNOCK) interactions.knocked(now);
            }
            if (actionJustStarted && pose.action().action() == DesktopAction.VOID_CATCH)
                revealUntil = Math.max(revealUntil, now + 2_600_000_000L);
            DesktopAction completedAction = animations.consumeCompleted();
            if (interactive && !fullscreen && !chat.thinking())
                actions.dialogueEvent(DesktopDialogueObservations.completed(completedAction, now));
            if (dragReleasedAt != Long.MIN_VALUE && !motion.dropping() && now - dragReleasedAt >= 800_000_000L) {
                if (!dragging && interactive && !fullscreen && !pose.floating()) actions.dragCompleted(now);
                dragReleasedAt = Long.MIN_VALUE;
            }
            boolean quietEffects = !interactive || fullscreen || motion.occupancy() == DesktopScene.Occupancy.MAXIMIZED;
            boolean trackButtons = allowCursorNudge || (previousCrackLife > .08F && previousCrackLife < .88F);
            boolean buttonsDown = interactive && trackButtons && mouseButtonsDown();
            if (crackWipe.advance(previousCrackLife, cursorKnown && !quietEffects && !dragging && !pointer.pressed()
                    && !buttonsDown && !riftTeleporting, cursor.x, cursor.y, motion.x(), visualY(), motion.size())
                    && fx.wipeCracks()) actions.dialogueEvent(new DesktopDialogueEvent(DesktopDialogueEvent.Kind.CRACK_WIPED, now));
            updateCursorNudge(delta, cursor, cursorKnown && !quietEffects && !gameForegroundFullscreen, buttonsDown, now);
            if (quietEffects) {
                DesktopVisualFx arrival = pose.fx();
                pose = fx.quiet(pose);
                if (riftTeleporting && now < recoveryRevealUntil) pose = pose.fx(arrival);
            } else pose = fx.apply(delta, pose, motion.x(), visualY(), animations.quietSeconds(), chat.thinking(), riftTeleporting);
            if (fx.consumeDismissGesture()) animations.reactToHologramDismiss();
            if (!fullscreen && interactive) updateActionSounds();
            else { lastSoundAction = DesktopAction.NONE; knockTap1 = knockTap2 = false; }
            boolean reveal = animating || dragging || alertRevealed || now < recoveryRevealUntil || (!fullscreen && now < revealUntil);
            order.update(window, topmost, reveal, motion.supportingWindow(), !fullscreen, now);
            POINT screenPosition = animating ? crossingPosition.position(crossing, motion.size(), returnOrigin) : new POINT(motion.x(), visualY());
            if (animating && crossing.progress() >= 1) motion.moveTo(screenPosition.x, screenPosition.y);
            previousPlacement = crossing;
            presenceBody = DesktopPresenceContext.locate(scene, pose, motion.feetX(), motion.feetY(),
                    motion.standingOnWindow() ? motion.supportingWindow() : null, now);
            boolean canShowDialogue = interactive && !fullscreen && !notificationQuiet && !gameForegroundFullscreen && !alertRevealed
                    && pendingAlert == null && writtenNote == null && update == null && !chat.thinking() && !bubble.visible();
            DesktopDialogueDelivery dialogueDelivery = dialogue.take(canShowDialogue && !chat.visible(),
                    !requestedDialogueSuspended && !alertRevealed && pendingAlert == null && !chat.thinking(), dragging);
            if (dialogueDelivery != null) bubble.showDialogue(dialogueDelivery.text());
            lastTick = now;
            if (!visibleRequested && shown) { User32.INSTANCE.ShowWindow(window, WinUser.SW_HIDE); shown = false; }
            if (freshFrame) {
                presenter.present(window, screenPosition.x, screenPosition.y);
                if (!shown && visibleRequested) {
                    User32.INSTANCE.ShowWindow(window, WinUser.SW_SHOWNOACTIVATE);
                    shown = true;
                }
            } else if (shown) {
                User32.INSTANCE.SetWindowPos(window, null, screenPosition.x, screenPosition.y, 0, 0,
                        WinUser.SWP_NOSIZE | WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE);
            }
            // The shell can hide/minimize our HWND without changing the requested visibility.
            // Restore the last presented frame even if Minecraft has not produced a new one.
            if (shown && visibleRequested && interactive
                    && (!User32.INSTANCE.IsWindowVisible(window) || DesktopUser32.INSTANCE.IsIconic(window))) {
                User32.INSTANCE.ShowWindow(window, WinUser.SW_SHOWNOACTIVATE);
                order.recover(now);
            }
            if (shown && !animating) {
                if (!interactive || (gameForegroundFullscreen && !chat.visible())) bubble.hide();
                bubble.tick(now);
                bubble.place(screenPosition.x, screenPosition.y, motion.size(), topmost || alertRevealed,
                        DesktopDpiContext.workAreaAt((int) motion.feetX(), (int) motion.feetY()));
            }
            if (dialogueDelivery != null) {
                String displayed = dialogueDelivery.complete(bubble.displayedText());
                if (displayed.isBlank()) bubble.hide();
                else chat.notice(displayed);
            }
            conversationBusy = chat.visible() || chat.thinking() || bubble.visible();
            LockSupport.parkNanos(16_000_000L);
        }
    }

    private void updateClickThrough(boolean enabled) {
        if (enabled == transparentStyle) return;
        int style = User32.INSTANCE.GetWindowLong(window, WinUser.GWL_EXSTYLE);
        int next = enabled ? style | WinUser.WS_EX_TRANSPARENT : style & ~WinUser.WS_EX_TRANSPARENT;
        User32.INSTANCE.SetWindowLong(window, WinUser.GWL_EXSTYLE, next);
        transparentStyle = (User32.INSTANCE.GetWindowLong(window, WinUser.GWL_EXSTYLE) & WinUser.WS_EX_TRANSPARENT) != 0;
        User32.INSTANCE.SetWindowPos(window, null, 0, 0, 0, 0, WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE
                | WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE | WinUser.SWP_FRAMECHANGED);
    }

    private LRESULT procedure(HWND hwnd, int message, WPARAM wParam, LPARAM lParam) {
        try {
            if (tray != null && tray.handleShellRestart(message)) return new LRESULT(0);
            if (message == DesktopTrayIcon.CALLBACK) {
                if (tray != null && (lParam.intValue() == WM_LBUTTONUP || lParam.intValue() == WM_RBUTTONUP)) {
                    User32.INSTANCE.SetForegroundWindow(hwnd);
                    try { menu(); }
                    finally { User32.INSTANCE.PostMessage(hwnd, 0, new WPARAM(0), new LPARAM(0)); }
                }
                return new LRESULT(0);
            }
            if (message == WM_MOUSEACTIVATE) return new LRESULT(3);
            if (message == WinUser.WM_CLOSE) {
                stopping.set(true);
                actions.closePet();
                return new LRESULT(0);
            }
            if (message == WM_LBUTTONDOWN) {
                if (!pointerAvailable()) return new LRESULT(0);
                long now = System.nanoTime();
                POINT p = messagePoint(hwnd, lParam);
                int localX = p.x - motion.x(), localY = p.y - visualY();
                clicks.onPress(p.x, p.y, localX, localY, motion.size(), now / 1_000_000);
                bodyPressed = pointer.press(localX, localY, motion.size());
                actions.dialogueInteraction(now);
                DesktopUser32.INSTANCE.SetCapture(hwnd);
                return new LRESULT(0);
            }
            if (message == WM_MOUSEMOVE && pointer.pressed()) {
                POINT p = messagePoint(hwnd, lParam);
                if (clicks.onDragMove(p.x, p.y)) moveDrag();
                return new LRESULT(0);
            }
            if (message == WM_LBUTTONUP && pointer.pressed()) {
                POINT p = messagePoint(hwnd, lParam);
                releasePointer(hwnd, p, System.nanoTime());
                return new LRESULT(0);
            }
            if (message == WM_CAPTURECHANGED && pointer.pressed()) {
                clearGesture();
                return new LRESULT(0);
            }
            if ((message == WM_MBUTTONUP || message == WM_MOUSEWHEEL) && pointerAvailable() && !pointer.pressed()) {
                POINT p = message == WM_MOUSEWHEEL ? new POINT((short) lParam.intValue(), (short) (lParam.intValue() >>> 16)) : messagePoint(hwnd, lParam);
                float u = (p.x - (float) motion.x()) / motion.size(), v = (p.y - (float) visualY()) / motion.size();
                long now = System.nanoTime();
                if (message == WM_MBUTTONUP && interactions.middleCall(pose, u, v, now)) return new LRESULT(0);
                if (message == WM_MOUSEWHEEL) {
                    int next = DesktopPetOptions.scrollSize(motion.size(), wParam.intValue(), DesktopClickInteractions.visibleBody(pose, u, v));
                    if (next != 0) {
                        if (next != motion.size() && now >= nextResize) {
                            actions.resize(next);
                            nextResize = now + 120_000_000L;
                        }
                        return new LRESULT(0);
                    }
                }
            }
            if (message == WM_RBUTTONUP) {
                cancelPointer();
                menu();
                return new LRESULT(0);
            }
            if (message == WM_MEASUREITEM && contextMenu != null && contextMenu.measureItem(hwnd, lParam)) {
                return new LRESULT(1);
            }
            if (message == WM_DRAWITEM && contextMenu != null && contextMenu.drawItem(hwnd, lParam)) {
                return new LRESULT(1);
            }
            if (message == 0x007E || message == 0x001A || message == 0x02E0) {
                sceneSource.invalidate();
                return new LRESULT(0);
            }
        } catch (RuntimeException | LinkageError error) {
            stopping.set(true);
            actions.failed(error);
            return new LRESULT(0);
        }
        return User32.INSTANCE.DefWindowProc(hwnd, message, wParam, lParam);
    }

    private void menu() {
        if (contextMenu == null) return;
        HMENU menu = DesktopUser32.INSTANCE.CreatePopupMenu();
        if (menu == null) return;
        try {
            buildStyledMenu(menu);
            POINT point = new POINT();
            User32.INSTANCE.GetCursorPos(point);
            int selected = DesktopUser32.INSTANCE.TrackPopupMenuEx(menu, 0x0100 | 0x0002,
                    point.x, point.y, window, null);
            if (selected == 1) chat.open(motion.x(), motion.y());
            else if (selected == 2) walking = !walking;
            else if (selected == 4) recoverPosition.set(true);
            else if (selected == 5 || selected == 8) actions.closePet();
            else if (selected == 7) actions.companionSettings();
            else if (selected == 9) actions.resize(motion.size() - DesktopPetOptions.SIZE_STEP);
            else if (selected == 10) actions.resize(motion.size() + DesktopPetOptions.SIZE_STEP);
            else if (selected == 11) {
                soundEnabled = !soundEnabled;
                actions.toggleSound(soundEnabled);
            }
            else if (selected == 15) {
                clickThrough = !clickThrough;
                updateClickThrough(clickThrough && placement.get() == null);
                actions.toggleClickThrough(clickThrough);
            }
            else if (selected == 12) actions.dialogueControl("pause auto chat");
            else if (selected == 13) actions.dialogueControl("resume auto chat");
            else if (selected == 14) actions.dialogueControl("say something");
        } finally {
            DesktopUser32.INSTANCE.DestroyMenu(menu);
        }
    }

    private void updateCursorNudge(double dt, POINT cursor, boolean interactive, boolean buttonsDown, long now) {
        var area = scene == null ? null : scene.workAreas().get(scene.displayIndexAt(cursor.x, cursor.y));
        boolean busy = chat.visible() || chat.thinking() || dragging || pointer.pressed() || motion.riftTeleporting()
                || pose.walking() || placement.get() != null || now < worldAlertLookUntil;
        var update = cursorNudge.advance(dt, allowCursorNudge, interactive, motion.occupancyAt(cursor.x, cursor.y), busy, buttonsDown,
                pose.action().action(), cursor.x, cursor.y, motion.x(), visualY(), motion.size(), area);
        if (update.cancelled()) animations.cancelCursorNudge();
        if (update.announce()) {
            if (animations.reactToPointer(DesktopAction.CURSOR_NUDGE)) pointingHand = cursor.x < motion.feetX() ? -1 : 1;
            else cursorNudge.cancel();
        }
        var next = update.nextCursorPos();
        if (next == null) return;
        POINT actual = new POINT();
        if (!allowCursorNudge || placement.get() != null || !User32.INSTANCE.GetCursorPos(actual)
                || !cursorNudge.matchesExpected(actual.x, actual.y) || mouseButtonsDown()
                || !DesktopUser32.INSTANCE.SetCursorPos(next.x(), next.y())) {
            cursorNudge.cancel();
            animations.cancelCursorNudge();
            return;
        }
        cursorNudge.moved(update);
        if (update.last()) {
            fx.notifyCursorNudge();
            actions.dialogueEvent(new DesktopDialogueEvent(DesktopDialogueEvent.Kind.CURSOR_NUDGED, now));
        }
    }

    private static boolean mouseButtonsDown() {
        var api = DesktopUser32.INSTANCE;
        return api.GetKeyState(1) < 0 || api.GetKeyState(2) < 0 || api.GetAsyncKeyState(1) < 0 || api.GetAsyncKeyState(2) < 0;
    }

    private int visualY() { return motion.y() + DesktopSeating.windowOffset(motion.size(), pose.sitting()); }

    private boolean pointerAvailable() {
        return shown && visibleRequested && placement.get() == null && !clickThrough && !motion.hiddenByFullscreen();
    }

    private static POINT messagePoint(HWND hwnd, LPARAM packed) {
        POINT point = new POINT((short) packed.intValue(), (short) (packed.intValue() >>> 16));
        DesktopUser32.INSTANCE.ClientToScreen(hwnd, point);
        return point;
    }

    private void moveDrag() {
        if (!dragging) {
            dragReleasedAt = Long.MIN_VALUE;
            seating.reset();
            pose = pose.sitting(0);
            interactions.interrupt();
            dragMood.begin(clicks.pressedAtMs());
            motion.beginDrag();
            dragging = true;
        }
        motion.moveTo(clicks.windowX(), clicks.windowY());
    }

    private void releasePointer(HWND hwnd, POINT p, long now) {
        if (clicks.onDragMove(p.x, p.y) || bodyPressed && clicks.held(now / 1_000_000)) moveDrag();
        var release = clicks.onRelease(p.x, p.y, motion.size(), now / 1_000_000);
        boolean heldPat = pointer.release();
        boolean wasDrag = dragging;
        dragging = bodyPressed = false;
        DesktopUser32.INSTANCE.ReleaseCapture();
        if (release.tap() && pointerAvailable()) {
            // Sub-threshold motion is never committed to physics, so a tap retains its window attachment.
            User32.INSTANCE.SetWindowPos(hwnd, null, release.originX(), release.originY(), 0, 0,
                    WinUser.SWP_NOSIZE | WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE);
            if (!interactions.tap(release, pose, motion, now)) clicks.forgetTap();
        } else if (wasDrag) {
            dragReleasedAt = now;
            if (dragMood.release(now / 1_000_000, motion.releaseHeight())) dragComplaint(now, false);
        } else if (heldPat && pointerAvailable()) interactions.headPat();
    }

    private void dragComplaint(long now, boolean held) {
        actions.dialogueEvent(new DesktopDialogueEvent(DesktopDialogueEvent.Kind.DRAG_HOLD_COMPLAINT, now).withDetail(held ? "held" : "drop"));
    }

    private void clearGesture() {
        dragMood.cancel();
        pointer.cancel();
        clicks.cancel();
        bodyPressed = dragging = false;
    }

    private void cancelPointer() {
        boolean captured = pointer.pressed();
        clearGesture();
        interactions.interrupt();
        if (captured) DesktopUser32.INSTANCE.ReleaseCapture();
    }

    private void playSound(DesktopPetActions.SoundCue cue) {
        if (soundEnabled) actions.playSound(cue);
    }

    private void updateActionSounds() {
        var state = pose.action();
        DesktopAction active = state.active() ? state.action() : DesktopAction.NONE;
        if (active == DesktopAction.RIFT && lastSoundAction != DesktopAction.RIFT) {
            playSound(DesktopPetActions.SoundCue.RIFT);
        }
        if (active == DesktopAction.KNOCK) {
            float sec = state.seconds();
            if (sec >= .18F && !knockTap1) {
                knockTap1 = true;
                playSound(DesktopPetActions.SoundCue.KNOCK);
            }
            if (sec >= .96F && !knockTap2) {
                knockTap2 = true;
                playSound(DesktopPetActions.SoundCue.KNOCK);
            }
        } else {
            knockTap1 = false;
            knockTap2 = false;
        }
        lastSoundAction = active;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private void buildStyledMenu(HMENU menu) {
        contextMenu.begin(window, menu);
        contextMenu.addHeader(window, menu, "HEROBRINE // DESKTOP");
        if (System.nanoTime() < worldAlertMenuUntil && placement.get() == null) {
            contextMenu.addCommand(window, menu, 8, labels.supportReturn(), false, true);
            contextMenu.addSeparator(window, menu);
        }
        contextMenu.addCommand(window, menu, 1, labels.chat(), false, false);
        contextMenu.addCommand(window, menu, 2, labels.walking(), walking, false);
        contextMenu.addCommand(window, menu, 4, labels.recover(), false, false);
        contextMenu.addCommand(window, menu, 15, labels.clickThrough(), clickThrough, false);
        if (placement.get() == null) {
            contextMenu.addSeparator(window, menu);
            contextMenu.addCommand(window, menu, 9, labels.smaller(), false, false);
            contextMenu.addCommand(window, menu, 10, labels.larger(), false, false);
        }
        contextMenu.addSeparator(window, menu);
        contextMenu.addCommand(window, menu, 11, labels.soundEffects(), soundEnabled, false);
        contextMenu.addCommand(window, menu, 12, labels.dialoguePause(), false, false);
        contextMenu.addCommand(window, menu, 13, labels.dialogueResume(), false, false);
        contextMenu.addCommand(window, menu, 14, labels.dialogueMore(), false, false);
        contextMenu.addCommand(window, menu, 7, labels.companionSettings(), false, false);
        contextMenu.addCommand(window, menu, 5, labels.close(), false, true);
    }

    @Override
    public void close() {
        stopping.set(true);
        HWND current = window;
        if (current != null) {
            // End a native popup's modal loop before the owner thread tears its windows down.
            User32.INSTANCE.PostMessage(current, 0x001F, new WPARAM(0), new LPARAM(0));
        }
        chatUpdate.set(null);
        dialogue.close();
        frames.close();
    }
}
