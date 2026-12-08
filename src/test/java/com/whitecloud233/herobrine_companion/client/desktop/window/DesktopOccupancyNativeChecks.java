package com.whitecloud233.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.herobrine_companion.client.desktop.*;
import com.whitecloud233.herobrine_companion.client.desktop.animation.DesktopAction;
import com.whitecloud233.herobrine_companion.client.desktop.render.LatestFrameMailbox;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

public final class DesktopOccupancyNativeChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            System.out.println("DesktopOccupancyNativeChecks: skipped (requires Windows)");
            return;
        }
        geometry();
        production(false);
        production(true);
        System.out.println("DesktopOccupancyNativeChecks: " + checks + " checks passed");
    }

    private static void geometry() {
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l))) {
            var monitors = DesktopDpiContext.monitors();
            check(!monitors.isEmpty(), "Monitor capture returns paired display and work-area geometry");
            for (var monitor : monitors) {
                var area = monitor.bounds(); var work = monitor.workArea();
                check(work.left() >= area.left() && work.right() <= area.right() && work.top() >= area.top() && work.bottom() <= area.bottom(),
                        "Each work area belongs to its paired display");
            }
            var display = monitors.get(0);
            HWND host = create(type, display.workArea(), WinUser.WS_OVERLAPPEDWINDOW, "Desktop occupancy geometry fixture");
            try {
                var source = new DesktopSceneSource();
                long handle = DesktopSceneSource.handle(host);
                DesktopScene first = source.capture(Set.of());
                check(first.displays().size() == first.workAreas().size(), "Native scene retains aligned monitor and work-area lists");
                var fixture = first.windows().stream().filter(window -> window.id().handle() == handle).findFirst().orElseThrow();
                check(fixture.standable(), "A framed fixture remains standable");
                HWND shell = DesktopUser32.INSTANCE.GetShellWindow();
                if (shell != null) {
                    var process = new com.sun.jna.ptr.IntByReference();
                    User32.INSTANCE.GetWindowThreadProcessId(shell, process);
                    check(first.windows().stream().noneMatch(window -> window.id().process() == process.getValue() && !window.standable()),
                            "Borderless shell surfaces are omitted without excluding ordinary framed Explorer windows");
                }
                var hinted = source.capture(Set.of(), handle);
                var forced = hinted.windows().stream().filter(window -> window.id().handle() == handle).findFirst().orElseThrow();
                check(!forced.standable() && forced.left() == display.bounds().left() && forced.right() == display.bounds().right()
                                && forced.top() == display.bounds().top() && forced.bottom() == display.bounds().bottom(),
                        "An admitted game-fullscreen hint repairs discrepant native bounds");
                if (DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow()) != handle) {
                    var background = source.poll(System.nanoTime(), Set.of(), false, handle, true);
                    var unchanged = background.windows().stream().filter(window -> window.id().handle() == handle).findFirst().orElseThrow();
                    check(unchanged.standable(), "An unfocused game's fullscreen flag cannot override the actual desktop");
                }
            } finally { User32.INSTANCE.DestroyWindow(host); }
        }
    }

    private static void production(boolean topmost) throws Exception {
        var failure = new AtomicReference<Throwable>();
        var sounds = new CopyOnWriteArrayList<DesktopPetActions.SoundCue>();
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l));
             var frames = new LatestFrameMailbox(192)) {
            var work = DesktopDpiContext.workArea(null);
            var monitor = DesktopDpiContext.monitors().stream().filter(entry -> entry.workArea().equals(work)).findFirst().orElseThrow();
            HWND cover = create(type, monitor.bounds(), WinUser.WS_POPUP, "Desktop full-screen occupancy fixture");
            var labels = new DesktopLabels("Occupancy test", "Chat", "Close", "Recover", "Topmost", "Walk", "Send", "Cancel", "You", "Wait", "Cancelled", "Test");
            var actions = new DesktopPetActions() {
                @Override public void chat(UUID id, String text) { }
                @Override public void cancelChat() { }
                @Override public void closePet() { }
                @Override public void playSound(SoundCue cue) { sounds.add(cue); }
                @Override public void failed(Throwable error) { failure.set(error); }
            };
            var pet = new Win32DesktopWindow(new DesktopPetOptions(192, 15, topmost, true), labels,
                    DesktopInteractionProfile.DEFAULT, actions, frames, new Random(0) {
                        @Override public double nextDouble() { return 0; }
                        @Override public int nextInt(int bound) { return 0; }
                    });
            pet.start();
            try {
                waitFor(() -> pet.isRunning() || failure.get() != null, 5, "Native pet loop starts");
                if (failure.get() != null) throw new AssertionError("Native pet failed", failure.get());
                var frame = frames.beginWrite();
                Arrays.fill(frame.pixels(), 0);
                for (int y = 40; y < 178; y++) for (int x = 70; x < 122; x++) frame.pixels()[y * 192 + x] = 0xFF53BFC9;
                frames.publish(frame);
                HWND petWindow = (HWND) field(pet, "window");
                waitFor(() -> User32.INSTANCE.IsWindowVisible(petWindow), 5, "Fixture frame is visible");
                waitFor(() -> scene(pet) != null, 5, "Native scene polling is active");
                Thread.sleep(600);
                check(scene(pet).occupancies(192).get(scene(pet).displayIndexAt(
                        (work.left() + work.right()) * .5, (work.top() + work.bottom()) * .5)) == DesktopScene.Occupancy.FULLSCREEN,
                        "Production loop recognizes the full-screen monitor");
                if (topmost) {
                    int expectedY = work.clampY(work.bottom() - 192 - 15, 192);
                    waitFor(() -> Math.abs(bounds(petWindow).top - expectedY) <= 1 && !pet.pose().floating()
                            && !pet.pose().walking(), 20, "Pinned full-screen mode settles at a bottom corner");
                    RECT parked = bounds(petWindow);
                    Thread.sleep(4500);
                    RECT later = bounds(petWindow);
                    check(parked.left == later.left && parked.top == later.top && !pet.pose().walking() && !pet.pose().action().active(),
                            "Pinned production loop stays still after retreat");
                    check(sounds.isEmpty() && pet.pose().fx().equals(DesktopVisualFx.NONE), "Pinned full screen is free of autonomous sounds and spatial effects");
                } else {
                    RECT parked = bounds(petWindow);
                    double clock = pet.pose().seconds();
                    Thread.sleep(3300);
                    RECT later = bounds(petWindow);
                    check(parked.left == later.left && parked.top == later.top && clock == pet.pose().seconds()
                                    && sounds.isEmpty() && !pet.pose().action().active(), "Hidden native loop freezes without repeated rift sound");
                    pet.notifyWorldAlert(new DesktopWorldAlert(DesktopWorldAlert.Kind.LOW_HEALTH, "Test world warning", System.nanoTime()));
                    waitFor(() -> sounds.contains(DesktopPetActions.SoundCue.WORLD_ALERT), 3, "A background world emergency is still announced");
                    waitFor(() -> (User32.INSTANCE.GetWindowLong(petWindow, -20) & User32.WS_EX_TOPMOST) != 0, 3, "World alert briefly reveals the hidden companion");
                    waitFor(() -> (User32.INSTANCE.GetWindowLong(petWindow, -20) & User32.WS_EX_TOPMOST) == 0, 5, "World-alert elevation expires");
                    check(!sounds.contains(DesktopPetActions.SoundCue.RIFT), "An alert never starts spatial travel behind the full-screen app");
                    waitFor(() -> DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow()) != 0, 3,
                            "Foreground handle is available for duplicate-alert suppression");
                    long foreground = DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow());
                    pet.syncGameWindow(foreground, true);
                    Thread.sleep(300);
                    int count = sounds.size();
                    pet.notifyWorldAlert(new DesktopWorldAlert(DesktopWorldAlert.Kind.LOW_HEALTH, "Suppressed duplicate", System.nanoTime()));
                    Thread.sleep(600);
                    check(count == sounds.size() && pet.pose().action().action() != DesktopAction.WORLD_ALERT
                                    && (User32.INSTANCE.GetWindowLong(petWindow, -20) & User32.WS_EX_TOPMOST) == 0,
                            "The foreground game-fullscreen context suppresses duplicate desktop alerts");
                    pet.syncGameWindow(0, false);
                    pet.recoverPosition();
                    waitFor(() -> sounds.contains(DesktopPetActions.SoundCue.RIFT), 3, "Explicit recovery still has one rift entrance");
                    Thread.sleep(3500);
                    check(sounds.stream().filter(cue -> cue == DesktopPetActions.SoundCue.RIFT).count() == 1,
                            "Explicit recovery does not double-play its sound or start another teleport");
                }
                check(failure.get() == null, "Production occupancy behavior completes without native errors");
            } finally {
                pet.close();
                pet.terminated().get(5, TimeUnit.SECONDS);
                User32.INSTANCE.DestroyWindow(cover);
            }
        }
    }

    private static HWND create(NativeWindowClass type, DesktopMotion.Area area, int style, String title) {
        HWND window = User32.INSTANCE.CreateWindowEx(User32.WS_EX_TOPMOST, type.name(), title, style,
                area.left(), area.top(), area.right() - area.left(), area.bottom() - area.top(), null, null, type.instance(), null);
        if (window == null) throw new AssertionError("Cannot create native occupancy fixture");
        User32.INSTANCE.ShowWindow(window, WinUser.SW_SHOWNOACTIVATE);
        User32.INSTANCE.SetWindowPos(window, new HWND(Pointer.createConstant(-1)), 0, 0, 0, 0,
                WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
        return window;
    }

    private static DesktopScene scene(Win32DesktopWindow pet) {
        try { return (DesktopScene) field(pet, "scene"); }
        catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }
    private static Object field(Object instance, String name) throws ReflectiveOperationException {
        Field field = instance.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(instance);
    }
    private static RECT bounds(HWND window) { RECT rect = new RECT(); User32.INSTANCE.GetWindowRect(window, rect); return rect; }
    private static void waitFor(BooleanSupplier condition, int seconds, String message) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
        while (!condition.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(20);
        check(condition.getAsBoolean(), message);
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
