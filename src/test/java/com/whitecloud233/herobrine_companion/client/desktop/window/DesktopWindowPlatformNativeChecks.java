package com.whitecloud233.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopMotion;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPlatforms;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopScene;

import java.util.List;
import java.util.Random;
import java.util.Set;

public final class DesktopWindowPlatformNativeChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            System.out.println("DesktopWindowPlatformNativeChecks: skipped (requires Windows)");
            return;
        }
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l))) {
            DesktopMotion.Area display = DesktopDpiContext.workArea(null);
            int x = display.left() + 80;
            int y = display.top() + 260;
            HWND host = create(type, x, y, 560, 340);
            HWND cover = null;
            HWND pet = null;
            try {
                DesktopSceneSource source = new DesktopSceneSource();
                long hostId = DesktopSceneSource.handle(host);
                DesktopScene.Window first = awaitWindow(source, hostId);
                check(first.standable() && first.right() - first.left() > 400, "Visible ordinary Win32 window exposes a standable DWM frame");
                check(source.capture(Set.of(hostId)).windows().stream().noneMatch(window -> window.id().handle() == hostId),
                        "Desktop's own excluded HWNDs never become platforms");
                DesktopMotion motion = new DesktopMotion(display, 192, new Random(1));
                motion.setScene(only(source.capture(Set.of()), hostId));
                int footX = (first.left() + first.right()) / 2;
                check(motion.standNear(footX, first.top()) && motion.standingOnWindow(), "Movement controller can stand on a real native window");
                double initialX = motion.feetX();
                double initialY = motion.feetY();
                RECT before = new RECT(); User32.INSTANCE.GetWindowRect(host, before);
                User32.INSTANCE.SetWindowPos(host, null, before.left + 50, before.top - 60, 0, 0,
                        WinUser.SWP_NOSIZE | WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE);
                Thread.sleep(40);
                DesktopScene moved = only(source.capture(Set.of()), hostId);
                motion.setScene(moved);
                motion.advance(.016, false, false, true, 0, 0);
                check(Math.abs(motion.feetX() - initialX - 50) <= 1 && Math.abs(motion.feetY() - initialY + 60) <= 1,
                        "Standing feet follow actual window movement without activating it");
                RECT rect = new RECT(); User32.INSTANCE.GetWindowRect(host, rect);
                User32.INSTANCE.SetWindowPos(host, null, 0, 0, 400, 300,
                        WinUser.SWP_NOMOVE | WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE);
                Thread.sleep(40);
                DesktopScene resized = only(source.capture(Set.of()), hostId);
                var resizedHost = resized.windows().get(0);
                motion.setScene(resized);
                motion.advance(.016, false, false, true, 0, 0);
                check(Math.abs(motion.feetX() - (resizedHost.left() + resizedHost.right()) / 2.0) <= 1,
                        "Standing attachment follows a native window resize");
                cover = create(type, resizedHost.left() + 60, resizedHost.top() - 25, 160, 180);
                long coverId = DesktopSceneSource.handle(cover);
                Thread.sleep(40);
                DesktopScene overlap = source.capture(Set.of());
                var platforms = DesktopPlatforms.visible(new DesktopScene(overlap.windows().stream()
                        .filter(window -> window.id().handle() == hostId || window.id().handle() == coverId).toList(), overlap.displays()), 20);
                var coverWindow = overlap.windows().stream().filter(window -> window.id().handle() == coverId).findFirst().orElseThrow();
                check(platforms.stream().filter(platform -> platform.window().handle() == hostId).noneMatch(platform ->
                                platform.left() < coverWindow.right() && platform.right() > coverWindow.left()),
                        "Native Z-order excludes the covered span of a lower window's edge");
                User32.INSTANCE.ShowWindow(host, WinUser.SW_MINIMIZE);
                Thread.sleep(30);
                DesktopScene minimized = source.capture(Set.of());
                check(minimized.windows().stream().noneMatch(window -> window.id().handle() == hostId), "Minimized windows are excluded");
                motion.setScene(only(minimized, hostId));
                motion.advance(.05, false, false, true, 0, 0);
                check(!motion.standingOnWindow(), "A minimized support releases the character");
                User32.INSTANCE.ShowWindow(host, WinUser.SW_SHOWNOACTIVATE);
                Thread.sleep(40);
                var restored = awaitWindow(source, hostId);
                check(restored.id().equals(first.id()), "Restoring a window preserves its geometry identity");
                // Windows may demote a minimized window; establish the tested topmost support explicitly.
                User32.INSTANCE.SetWindowPos(host, new HWND(Pointer.createConstant(-1L)), 0, 0, 0, 0,
                        WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
                check((User32.INSTANCE.GetWindowLong(host, -20) & User32.WS_EX_TOPMOST) != 0, "Support fixture is topmost");
                pet = User32.INSTANCE.CreateWindowEx(0x80 | 0x08000000, type.name(), "Platform order test", WinUser.WS_POPUP,
                        restored.left(), restored.top() - 100, 100, 100, null, null, type.instance(), null);
                check(pet != null, "Test pet window created");
                new DesktopWindowOrder().update(pet, false, false, restored.id());
                check((User32.INSTANCE.GetWindowLong(pet, -20) & User32.WS_EX_TOPMOST) != 0, "Standing on a topmost host preserves host visibility");
                User32.INSTANCE.DestroyWindow(host); host = null;
                check(source.capture(Set.of()).windows().stream().noneMatch(window -> window.id().handle() == hostId), "Closed windows disappear from the scene");
                check(!DesktopDpiContext.displays().isEmpty(), "Native snapshot includes display rectangles");
                System.out.println("DesktopWindowPlatformNativeChecks: " + checks + " checks passed; no window contents or screenshots read");
            } finally {
                if (pet != null) User32.INSTANCE.DestroyWindow(pet);
                if (cover != null) User32.INSTANCE.DestroyWindow(cover);
                if (host != null) User32.INSTANCE.DestroyWindow(host);
            }
        }
        productionLoop();
        for (boolean topmost : new boolean[]{false, true}) {
            lostSupportOrder(topmost, false);
            lostSupportOrder(topmost, true);
        }
        System.out.println("DesktopWindowPlatformNativeChecks: " + checks + " total checks passed");
    }

    private static void lostSupportOrder(boolean topmost, boolean hidden) throws Exception {
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l))) {
            DesktopMotion.Area display = DesktopDpiContext.workArea(null);
            HWND background = create(type, display.left() + 120, display.top() + 180, 500, 400, false);
            HWND host = null;
            HWND pet = null;
            try {
                host = create(type, display.left() + 140, display.top() + 240, 460, 300, topmost);
                pet = User32.INSTANCE.CreateWindowEx(0x80 | 0x08000000, type.name(), "Minimized support order test", WinUser.WS_POPUP,
                        display.left() + 260, display.top() + 200, 100, 100, null, null, type.instance(), null);
                check(pet != null, "Support-loss test pet window created");
                User32.INSTANCE.ShowWindow(pet, WinUser.SW_SHOWNOACTIVATE);
                var source = new DesktopSceneSource();
                var support = awaitWindow(source, DesktopSceneSource.handle(host)).id();
                var order = new DesktopWindowOrder();
                long now = 0;
                order.update(pet, false, false, support, true, now);
                check(above(pet, host), "The character initially stays above its supporting window");
                check(User32.INSTANCE.GetWindow(pet, new DWORD(4)) == null, "The character has no owner window to minimize it");

                User32.INSTANCE.ShowWindow(host, hidden ? WinUser.SW_HIDE : WinUser.SW_MINIMIZE);
                long foreground = DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow());
                order.update(pet, false, false, support, true, now += 20_000_000L);
                check(above(pet, background), "A stale hidden/minimized support cannot drag the character behind background windows");
                check(User32.INSTANCE.IsWindowVisible(pet) && !DesktopUser32.INSTANCE.IsIconic(pet),
                        "The character stays visible when its supporting window is hidden/minimized");
                check((User32.INSTANCE.GetWindowLong(pet, -20) & User32.WS_EX_TOPMOST) == 0,
                        "Losing a topmost support does not permanently pin the character");
                check(DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow()) == foreground,
                        "Keeping the character visible does not activate a window");
                User32.INSTANCE.SetWindowPos(background, new HWND(Pointer.NULL), 0, 0, 0, 0,
                        WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
                check(above(background, pet), "The fixture reproduces a late shell Z-order change after the first repair");
                order.update(pet, false, false, null, true, now += 200_000_000L);
                check(above(pet, background), "A late minimize-animation reorder is repaired automatically");

                User32.INSTANCE.ShowWindow(host, WinUser.SW_SHOWNOACTIVATE);
                awaitWindow(source, support.handle());
                order.update(pet, false, false, support, true, now += 2_000_000_000L);
                User32.INSTANCE.ShowWindow(host, hidden ? WinUser.SW_HIDE : WinUser.SW_MINIMIZE);
                User32.INSTANCE.SetWindowPos(pet, new HWND(Pointer.createConstant(1L)), 0, 0, 0, 0,
                        WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
                order.update(pet, false, false, null, true, now += 20_000_000L);
                check(above(pet, background), "Support loss repairs a native Z-order race even after the geometry snapshot drops the host");
                User32.INSTANCE.SetWindowPos(background, new HWND(Pointer.NULL), 0, 0, 0, 0,
                        WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
                order.update(pet, false, false, null, true, now += 2_000_000_000L);
                check(above(background, pet), "The recovery grace period ends and leaves ordinary window order alone");

                User32.INSTANCE.ShowWindow(host, WinUser.SW_SHOWNOACTIVATE);
                awaitWindow(source, support.handle());
                order.update(pet, false, false, support, true, now += 2_000_000_000L);
                order.update(pet, false, false, null, true, now += 20_000_000L);
                User32.INSTANCE.ShowWindow(host, hidden ? WinUser.SW_HIDE : WinUser.SW_MINIMIZE);
                User32.INSTANCE.SetWindowPos(pet, new HWND(Pointer.createConstant(1L)), 0, 0, 0, 0,
                        WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
                order.update(pet, false, false, null, true, now += 20_000_000L);
                check(above(pet, background), "Recovery remembers the previous host when geometry detaches before native minimization completes");

                order.update(pet, false, true, null, true, now += 20_000_000L);
                order.update(pet, false, false, null, true, now += 3_000_000_000L);
                User32.INSTANCE.SetWindowPos(background, new HWND(Pointer.NULL), 0, 0, 0, 0,
                        WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
                order.update(pet, false, false, null, true, now += 200_000_000L);
                check(above(pet, background) && (User32.INSTANCE.GetWindowLong(pet, -20) & User32.WS_EX_TOPMOST) == 0,
                        "Support-loss recovery finishes after a temporary reveal without pinning the character");

                User32.INSTANCE.ShowWindow(host, WinUser.SW_SHOWNOACTIVATE);
                awaitWindow(source, support.handle());
                order.update(pet, false, false, support, true, now += 2_000_000_000L);
                User32.INSTANCE.DestroyWindow(host);
                host = null;
                order.update(pet, false, false, support, true, now += 20_000_000L);
                check(above(pet, background), "A closed supporting window leaves the character on the desktop");
                User32.INSTANCE.SetWindowPos(background, new HWND(Pointer.NULL), 0, 0, 0, 0,
                        WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
                order.update(pet, false, false, null, false, now += 200_000_000L);
                check(above(background, pet), "Entering fullscreen suppresses automatic recovery");
                order.update(pet, false, false, null, true, now += 200_000_000L);
                check(above(background, pet), "Leaving fullscreen does not replay a stale recovery");
            } finally {
                if (pet != null) User32.INSTANCE.DestroyWindow(pet);
                if (host != null) User32.INSTANCE.DestroyWindow(host);
                User32.INSTANCE.DestroyWindow(background);
            }
        }
    }

    private static boolean above(HWND upper, HWND lower) {
        HWND current = User32.INSTANCE.GetWindow(lower, new DWORD(3));
        for (int count = 0; current != null && count < 1024; count++) {
            if (DesktopSceneSource.handle(current) == DesktopSceneSource.handle(upper)) return true;
            current = User32.INSTANCE.GetWindow(current, new DWORD(3));
        }
        return false;
    }

    private static void productionLoop() throws Exception {
        var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l));
             var frames = new com.whitecloud233.herobrine_companion.client.desktop.render.LatestFrameMailbox(192)) {
            var cursor = new com.sun.jna.platform.win32.WinDef.POINT();
            User32.INSTANCE.GetCursorPos(cursor);
            var display = DesktopDpiContext.workAreaAt(cursor.x, cursor.y);
            int left = display.left() + Math.max(0, (display.right() - display.left() - 420) / 2);
            int top = Math.min(display.bottom() - 220, display.top() + (display.bottom() - display.top()) / 2);
            HWND host = create(type, left, top, 420, 220);
            var labels = new com.whitecloud233.herobrine_companion.client.desktop.DesktopLabels(
                    "Platform loop", "Chat", "Close", "Recover", "Topmost", "Walk", "Send", "Cancel", "You", "Waiting", "Cancelled", "Test");
            var actions = new com.whitecloud233.herobrine_companion.client.desktop.DesktopPetActions() {
                @Override public void chat(java.util.UUID id, String text) { }
                @Override public void cancelChat() { }
                @Override public void closePet() { }
                @Override public void failed(Throwable error) { failure.set(error); }
            };
            var pet = new Win32DesktopWindow(new com.whitecloud233.herobrine_companion.client.desktop.DesktopPetOptions(192, 15, false, true), labels,
                    com.whitecloud233.herobrine_companion.client.desktop.DesktopInteractionProfile.DEFAULT, actions, frames, new java.util.Random(0) {
                // A zero sample selects the very end of the ledge and a peek instead of the quiet seating scenario.
                @Override public double nextDouble() { return .5; }
                @Override public int nextInt(int bound) { return 0; }
            });
            pet.start();
            try {
                waitFor(() -> pet.isRunning() || failure.get() != null, "Native pet loop starts");
                if (failure.get() != null) throw new AssertionError("Native loop failed", failure.get());
                var frame = frames.beginWrite();
                for (int y = 40; y < 178; y++) for (int x = 70; x < 122; x++) frame.pixels()[y * 192 + x] = 0xFF53BFC9;
                frames.publish(frame);
                var field = Win32DesktopWindow.class.getDeclaredField("window");
                field.setAccessible(true);
                HWND petWindow = (HWND) field.get(pet);
                waitFor(() -> User32.INSTANCE.IsWindowVisible(petWindow), "Native pet frame is shown");
                var source = new DesktopSceneSource();
                long hostId = DesktopSceneSource.handle(host);
                var geometry = awaitWindow(source, hostId);
                waitFor(() -> {
                    RECT rect = new RECT();
                    User32.INSTANCE.GetWindowRect(petWindow, rect);
                    return Math.abs(rect.top + 192 * DesktopMotion.FOOT_HEIGHT - geometry.top()) <= 1;
                }, "Autonomous roaming lands the real native pet on an exposed window edge");
                waitFor(() -> pet.pose().sitting() == 1, "A quiet window edge produces a self-chosen persistent seat");
                waitFor(() -> {
                    RECT rect = new RECT();
                    User32.INSTANCE.GetWindowRect(petWindow, rect);
                    return Math.abs(rect.top + 192 * DesktopMotion.FOOT_HEIGHT
                            - com.whitecloud233.herobrine_companion.client.desktop.DesktopSeating.windowOffset(192, 1)
                            - geometry.top()) <= 1;
                }, "Seated native placement anchors the hips rather than the feet");
                RECT before = new RECT(); User32.INSTANCE.GetWindowRect(host, before);
                User32.INSTANCE.SetWindowPos(host, null, before.left + 35, before.top + 30, 0, 0,
                        WinUser.SWP_NOSIZE | WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE);
                waitFor(() -> {
                    RECT rect = new RECT();
                    User32.INSTANCE.GetWindowRect(petWindow, rect);
                    return pet.pose().sitting() == 1 && Math.abs(rect.top + 192 * DesktopMotion.FOOT_HEIGHT
                            - com.whitecloud233.herobrine_companion.client.desktop.DesktopSeating.windowOffset(192, 1)
                            - geometry.top() - 30) <= 1;
                }, "Production native loop follows a moving support window while seated");
                RECT seatBeforeLoss = new RECT(); User32.INSTANCE.GetWindowRect(petWindow, seatBeforeLoss);
                User32.INSTANCE.ShowWindow(host, WinUser.SW_MINIMIZE);
                waitFor(() -> pet.pose().floating() && pet.pose().sitting() == 0,
                        "Production loop leaves its seat when the supporting window is minimized");
                RECT afterLoss = new RECT(); User32.INSTANCE.GetWindowRect(petWindow, afterLoss);
                check(Math.abs(afterLoss.top - seatBeforeLoss.top) <= 2,
                        "Losing a seated support preserves the visible torso position");
                long foreground = DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow());
                User32.INSTANCE.ShowWindow(petWindow, WinUser.SW_HIDE);
                waitFor(() -> User32.INSTANCE.IsWindowVisible(petWindow),
                        "The production loop restores an externally hidden pet without a new rendered frame or manual recovery");
                User32.INSTANCE.ShowWindow(petWindow, WinUser.SW_MINIMIZE);
                waitFor(() -> User32.INSTANCE.IsWindowVisible(petWindow) && !DesktopUser32.INSTANCE.IsIconic(petWindow),
                        "The production loop restores an externally minimized pet automatically");
                check(DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow()) == foreground,
                        "Automatic visibility recovery does not steal focus");
                check(failure.get() == null, "Production platform loop has no native errors");
            } finally {
                pet.close();
                pet.terminated().get(5, java.util.concurrent.TimeUnit.SECONDS);
                User32.INSTANCE.DestroyWindow(host);
            }
        }
    }

    private static void waitFor(java.util.function.BooleanSupplier predicate, String message) throws InterruptedException {
        long deadline = System.nanoTime() + 15_000_000_000L;
        while (!predicate.getAsBoolean() && System.nanoTime() < deadline) Thread.sleep(20);
        check(predicate.getAsBoolean(), message);
    }

    private static HWND create(NativeWindowClass type, int x, int y, int width, int height) {
        return create(type, x, y, width, height, true);
    }

    private static HWND create(NativeWindowClass type, int x, int y, int width, int height, boolean topmost) {
        HWND window = User32.INSTANCE.CreateWindowEx(topmost ? User32.WS_EX_TOPMOST : 0, type.name(), "Herobrine window geometry fixture",
                WinUser.WS_OVERLAPPEDWINDOW, x, y, width, height, null, null, type.instance(), null);
        if (window == null) throw new AssertionError("Unable to create window geometry fixture");
        User32.INSTANCE.ShowWindow(window, WinUser.SW_SHOWNOACTIVATE);
        User32.INSTANCE.SetWindowPos(window, new HWND(Pointer.createConstant(topmost ? -1L : -2L)), 0, 0, 0, 0,
                WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE);
        return window;
    }

    private static DesktopScene.Window awaitWindow(DesktopSceneSource source, long id) throws InterruptedException {
        for (int attempt = 0; attempt < 50; attempt++) {
            var found = source.capture(Set.of()).windows().stream().filter(window -> window.id().handle() == id).findFirst();
            if (found.isPresent()) return found.get();
            Thread.sleep(20);
        }
        throw new AssertionError("Fixture window was not discoverable");
    }

    private static DesktopScene only(DesktopScene scene, long id) {
        return new DesktopScene(scene.windows().stream().filter(window -> window.id().handle() == id).toList(), scene.displays());
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
