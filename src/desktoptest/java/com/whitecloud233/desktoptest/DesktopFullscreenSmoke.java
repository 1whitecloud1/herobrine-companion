package com.whitecloud233.desktoptest;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.HeroScreenAnchors;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.init.ModEntities;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

@Mod.EventBusSubscriber(modid = HerobrineCompanion.MODID, value = Dist.CLIENT)
public final class DesktopFullscreenSmoke {
    private enum Stage { WORLD, HERO, DEPART, RECOVER, FULLSCREEN, QUIET, RESTORE, RESUME, RETURN }
    private record Position(int x, int y) { }
    private static final AtomicReference<Throwable> FAILURE = new AtomicReference<>();
    private static final AtomicInteger HERO = new AtomicInteger(-1);
    private static final AtomicInteger RIFTS = new AtomicInteger();
    private static final AtomicInteger ALERTS = new AtomicInteger();
    private static Stage stage;
    private static long deadline, stageStarted, settledAt;
    private static long framesBefore, nextDiagnostic;
    private static UUID heroId;
    private static int cycle, riftsBefore, alertsBefore;
    private static DesktopPetWindow nativePet;
    private static HWND petWindow;
    private static long gameHandle;
    private static DesktopMotion.Area workArea;
    private static Position before, previous;
    private static double pausedClock, previousSample;
    private static boolean sawRetreat, wasFullscreen, gameWasTopmost, duplicateAlertChecked;
    private static DesktopPetOptions savedOptions;

    private DesktopFullscreenSmoke() { }

    static void start(Minecraft mc) throws Exception {
        savedOptions = DesktopPetSettings.get();
        wasFullscreen = mc.getWindow().isFullscreen();
        if (wasFullscreen) f11(mc);
        DesktopAwarenessSettings.save(com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy.Options.DEFAULT.withEnabled(false));
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        enter(Stage.WORLD, 150);
        log("Starting isolated Minecraft F11 verification; application observation is disabled.");
        mc.createWorldOpenFlows().createFreshLevel("desktop_fullscreen_" + System.currentTimeMillis(),
                new LevelSettings("Desktop fullscreen smoke", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                        true, rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(0, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getOrThrow(WorldPresets.FLAT).createWorldDimensions());
    }

    @SubscribeEvent
    public static void sound(PlaySoundEvent event) {
        if (!Boolean.getBoolean("desktop.pet.smoke.fullscreen")) return;
        if (event.getName().equals("item.chorus_fruit.teleport")) RIFTS.incrementAndGet();
        if (event.getName().equals("block.note_block.bell")) ALERTS.incrementAndGet();
    }

    static boolean tick(Minecraft mc) throws Exception {
        if (FAILURE.get() != null) throw new AssertionError("Fullscreen fixture failed", FAILURE.get());
        long now = System.nanoTime();
        require(now <= deadline, "Timed out in " + stage + ", cycle=" + cycle + ", fullscreen=" + mc.getWindow().isFullscreen());
        if (mc.level == null || mc.player == null || mc.getOverlay() != null) return false;
        var controller = DesktopPetController.get();
        switch (stage) {
            case WORLD -> {
                UUID owner = mc.player.getUUID();
                mc.getSingleplayerServer().execute(() -> {
                    try {
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(owner);
                        var hero = ModEntities.HERO.get().create(player.serverLevel());
                        hero.setOwnerUUID(owner);
                        hero.setNoAi(true);
                        hero.setPos(player.getX(), player.getY(), player.getZ() + 3);
                        player.serverLevel().setBlockAndUpdate(hero.blockPosition().below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                        hero.setOnGround(true);
                        player.serverLevel().addFreshEntity(hero);
                        HERO.set(hero.getId());
                    } catch (Throwable failure) { FAILURE.set(failure); }
                });
                enter(Stage.HERO, 45);
            }
            case HERO -> {
                mc.player.setYRot(0); mc.player.setXRot(0);
                if (!(mc.level.getEntity(HERO.get()) instanceof HeroEntity hero) || HeroScreenAnchors.find(hero.getUUID()) == null) return false;
                heroId = hero.getUUID();
                DesktopPetSettings.save(new DesktopPetOptions(256, 20, cycle == 1, true, true));
                controller.start(hero.getId());
                require(controller.active(), "Desktop departure failed: " + controller.statusKey());
                enter(Stage.DEPART, 30);
            }
            case DEPART -> {
                require(controller.active(), "Desktop stopped during departure: " + controller.statusKey());
                if (!controller.away() || controller.renderedFrames() < 5) return false;
                nativePet = (DesktopPetWindow) field(controller, "window");
                petWindow = (HWND) field(nativePet, "window");
                gameHandle = GLFWNativeWin32.glfwGetWin32Window(mc.getWindow().getWindow());
                HWND game = new HWND(Pointer.createConstant(gameHandle));
                gameWasTopmost = (User32.INSTANCE.GetWindowLong(game, -20) & User32.WS_EX_TOPMOST) != 0;
                controller.recoverPosition();
                enter(Stage.RECOVER, 12);
            }
            case RECOVER -> {
                require(controller.away() && nativePet.isRunning(), "Desktop stopped during recovery");
                if (seconds(now - stageStarted) < 3.5 || nativePet.pose().fx().riftPhase() != DesktopVisualFx.RIFT_NONE) return false;
                DesktopScene scene = scene();
                if (scene == null) return false;
                RECT game = bounds(new HWND(Pointer.createConstant(gameHandle)));
                int display = scene.displayIndexAt((game.left + game.right) * .5, (game.top + game.bottom) * .5);
                Position position = position();
                require(scene.displayIndexAt(position.x() + nativePet.size() * .5, position.y() + nativePet.size() * DesktopMotion.FOOT_HEIGHT) == display,
                        "The test companion and Minecraft must share a display");
                workArea = scene.workAreas().get(display);
                before = previous = position;
                sawRetreat = false;
                settledAt = 0;
                riftsBefore = RIFTS.get(); alertsBefore = ALERTS.get(); framesBefore = controller.renderedFrames();
                log("cycle=" + cycle + " topmost=" + (cycle == 1) + " before F11=" + position + " workArea=" + workArea);
                GLFW.glfwFocusWindow(mc.getWindow().getWindow());
                f11(mc);
                User32.INSTANCE.SetWindowPos(new HWND(Pointer.createConstant(gameHandle)), new HWND(Pointer.createConstant(-1L)),
                        0, 0, 0, 0, User32.SWP_NOMOVE | User32.SWP_NOSIZE | User32.SWP_NOACTIVATE);
                enter(Stage.FULLSCREEN, 25);
            }
            case FULLSCREEN -> {
                require(controller.away(), "F11 interrupted desktop presence");
                if (now >= nextDiagnostic) {
                    nextDiagnostic = now + 2_000_000_000L;
                    HWND foreground = User32.INSTANCE.GetForegroundWindow();
                    log("fullscreen sample: monitor=" + GLFW.glfwGetWindowMonitor(mc.getWindow().getWindow()) + ", focused=" + foregroundGame()
                            + ", occupancy=" + occupancy() + ", position=" + position() + ", game=" + gameHandle
                            + ", foreground=" + (foreground == null ? 0 : Pointer.nativeValue(foreground.getPointer())));
                }
                if (!mc.getWindow().isFullscreen() || GLFW.glfwGetWindowMonitor(mc.getWindow().getWindow()) == 0) return false;
                if (occupancy() != DesktopScene.Occupancy.FULLSCREEN) return false;
                require(RIFTS.get() == riftsBefore, "F11 started an autonomous rift sound");
                if (cycle == 0) {
                    if (seconds(now - stageStarted) < .8) return false;
                    before = previous = position();
                    pausedClock = nativePet.pose().seconds();
                    beginQuiet();
                } else {
                    Position current = position();
                    sawRetreat |= !current.equals(before);
                    if (!atBottomCorner(current) || nativePet.pose().floating() || nativePet.pose().walking()) return false;
                    before = previous = current;
                    beginQuiet();
                }
            }
            case QUIET -> {
                require(controller.away() && mc.getWindow().isFullscreen() && GLFW.glfwGetWindowMonitor(mc.getWindow().getWindow()) != 0,
                        "Actual Minecraft full screen must remain active");
                require(occupancy() == DesktopScene.Occupancy.FULLSCREEN, "Full-screen coverage was lost during quiet observation");
                if (duplicateAlertChecked) require(foregroundGame(), "Game focus was lost during duplicate-alert observation");
                var pose = nativePet.pose();
                require(position().equals(before) && !pose.walking() && !pose.action().active() && pose.fx().equals(DesktopVisualFx.NONE),
                        "Full-screen companion moved or produced an action/effect: " + position() + " / " + pose);
                if (cycle == 0) require(pose.seconds() == pausedClock, "Hidden companion accumulated simulation time");
                require(RIFTS.get() == riftsBefore && ALERTS.get() == alertsBefore, "Full-screen idle or duplicate alert played a sound");
                if (seconds(now - stageStarted) < 6) return false;
                require(controller.renderedFrames() > framesBefore + 5, "Desktop avatar rendering stopped during full screen");
                if (cycle == 1) require(sawRetreat, "Pinned full screen did not exercise the one-time retreat");
                log("cycle=" + cycle + " full-screen quiet passed; position=" + before + ", riftSounds=0, duplicateAlertChecked=" + duplicateAlertChecked
                        + ", renderedFrames=" + (controller.renderedFrames() - framesBefore));
                restoreWindowOrder();
                f11(mc);
                enter(Stage.RESTORE, 12);
            }
            case RESTORE -> {
                if (mc.getWindow().isFullscreen() || GLFW.glfwGetWindowMonitor(mc.getWindow().getWindow()) != 0
                        || occupancy() == DesktopScene.Occupancy.FULLSCREEN) return false;
                before = previous = position();
                previousSample = seconds(now);
                pausedClock = nativePet.pose().seconds();
                settledAt = now;
                enter(Stage.RESUME, 50);
            }
            case RESUME -> {
                require(controller.away() && !mc.getWindow().isFullscreen(), "Windowed desktop presence did not survive restoration");
                require(RIFTS.get() == riftsBefore, "Restoration immediately replayed a rift");
                Position current = position();
                double clock = seconds(now);
                double travel = Math.hypot(current.x() - previous.x(), current.y() - previous.y());
                require(travel <= nativePet.size() * .55 * Math.max(.1, clock - previousSample) + 3,
                        "Windowed resumption used a hard relocation instead of smooth movement");
                previous = current; previousSample = clock;
                if (seconds(now - settledAt) < 4) {
                    require(current.equals(before), "Leaving full screen skipped the fresh observation period");
                    return false;
                }
                if (current.equals(before)) return false;
                require(nativePet.pose().seconds() > pausedClock, "Simulation did not resume after full screen");
                log("cycle=" + cycle + " windowed resume passed after " + seconds(now - settledAt) + "s; first step=" + current);
                controller.requestReturn();
                enter(Stage.RETURN, 25);
            }
            case RETURN -> {
                if (controller.active()) return false;
                HeroEntity returned = null;
                for (var entity : mc.level.entitiesForRendering()) if (entity instanceof HeroEntity hero && heroId.equals(hero.getUUID())) returned = hero;
                if (returned == null) return false;
                HERO.set(returned.getId());
                log("cycle=" + cycle + " original hero returned with UUID=" + heroId);
                nativePet = null;
                if (++cycle < 2) { enter(Stage.HERO, 40); return false; }
                close(mc);
                log("PASSED: two real Minecraft fullscreen cycles, four F11 transitions, hidden pause, pinned retreat and smooth resume. Foreground-dependent alert coverage is recorded per cycle.");
                return true;
            }
        }
        return false;
    }

    private static void beginQuiet() throws Exception {
        duplicateAlertChecked = foregroundGame();
        if (duplicateAlertChecked)
            nativePet.notifyWorldAlert(new DesktopWorldAlert(DesktopWorldAlert.Kind.LOW_HEALTH, "Fullscreen duplicate alert fixture", System.nanoTime()));
        else log("SKIPPED: real foreground-game alert check; Windows denied foreground activation. The native and policy regressions cover this gate.");
        nativePet.notifyJournalWritten("Fullscreen silent journal fixture");
        nativePet.notifyExternalObservationCompleted();
        enter(Stage.QUIET, 10);
    }

    private static boolean atBottomCorner(Position position) {
        int size = nativePet.size(), margin = Math.max(12, (int) (size * .08));
        int left = workArea.clampX(workArea.left() + margin, size), right = workArea.clampX(workArea.right() - size - margin, size);
        int bottom = workArea.clampY(workArea.bottom() - size - margin, size);
        return Math.abs(position.y() - bottom) <= 1 && (Math.abs(position.x() - left) <= 1 || Math.abs(position.x() - right) <= 1);
    }

    private static DesktopScene.Occupancy occupancy() throws Exception {
        DesktopScene scene = scene();
        if (scene == null) return DesktopScene.Occupancy.OPEN;
        Position current = position();
        return scene.occupancies(nativePet.size()).get(scene.displayIndexAt(current.x() + nativePet.size() * .5,
                current.y() + nativePet.size() * DesktopMotion.FOOT_HEIGHT));
    }
    private static DesktopScene scene() throws Exception { return (DesktopScene) field(nativePet, "scene"); }
    private static boolean foregroundGame() { HWND foreground = User32.INSTANCE.GetForegroundWindow(); return foreground != null && Pointer.nativeValue(foreground.getPointer()) == gameHandle; }
    private static Position position() { RECT rect = bounds(petWindow); return new Position(rect.left, rect.top); }
    private static RECT bounds(HWND window) { RECT rect = new RECT(); require(User32.INSTANCE.GetWindowRect(window, rect), "Native window bounds unavailable"); return rect; }
    private static Object field(Object instance, String name) throws Exception { var field = instance.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(instance); }
    private static double seconds(long nanos) { return nanos / 1_000_000_000.0; }
    private static void enter(Stage next, int timeoutSeconds) { stage = next; stageStarted = System.nanoTime(); deadline = stageStarted + timeoutSeconds * 1_000_000_000L; }
    private static void f11(Minecraft mc) {
        long window = mc.getWindow().getWindow();
        mc.keyboardHandler.keyPress(window, GLFW.GLFW_KEY_F11, 0, GLFW.GLFW_PRESS, 0);
        mc.keyboardHandler.keyPress(window, GLFW.GLFW_KEY_F11, 0, GLFW.GLFW_RELEASE, 0);
    }
    private static void log(String message) throws Exception {
        Path output = Path.of(System.getProperty("desktop.pet.smoke.output"));
        Files.createDirectories(output);
        Files.writeString(output.resolve("fullscreen-smoke.txt"), message + System.lineSeparator(), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        System.out.println("DesktopFullscreenSmoke: " + message);
    }
    private static void restoreWindowOrder() {
        if (gameHandle == 0) return;
        HWND game = new HWND(Pointer.createConstant(gameHandle));
        if (User32.INSTANCE.IsWindow(game)) User32.INSTANCE.SetWindowPos(game, new HWND(Pointer.createConstant(gameWasTopmost ? -1L : -2L)),
                0, 0, 0, 0, User32.SWP_NOMOVE | User32.SWP_NOSIZE | User32.SWP_NOACTIVATE);
    }
    static void close(Minecraft mc) {
        restoreWindowOrder();
        DesktopPetController.get().stop();
        if (mc.getWindow().isFullscreen() != wasFullscreen) f11(mc);
        if (savedOptions != null) DesktopPetSettings.save(savedOptions);
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
