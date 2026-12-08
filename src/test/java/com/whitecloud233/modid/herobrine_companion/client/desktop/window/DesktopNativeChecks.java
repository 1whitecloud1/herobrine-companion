package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.*;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class DesktopNativeChecks {
    private static int checks;
    interface GuiResources extends StdCallLibrary {
        GuiResources INSTANCE = Native.load("user32", GuiResources.class);
        int GetGuiResources(HANDLE process, int kind);
    }

    interface MenuInspection extends StdCallLibrary {
        MenuInspection INSTANCE = Native.load("user32", MenuInspection.class);
        int GetMenuItemCount(HMENU menu);
        HMENU GetSubMenu(HMENU menu, int position);
        int GetMenuItemID(HMENU menu, int position);
    }

    public static void main(String[] args) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            System.out.println("DesktopNativeChecks: skipped (requires Windows)");
            return;
        }
        lifecycle();
        resizedFrames();
        chatControls();
        dialogueBubble();
        crossingGeometry();
        System.out.println("DesktopNativeChecks: " + checks + " checks passed");
    }

    private static void lifecycle() throws Exception {
        int baseline = -1, userBaseline = -1, registered = 0;
        boolean shellAvailable = User32.INSTANCE.FindWindow("Shell_TrayWnd", null) != null;
        for (int cycle = 0; cycle < 51; cycle++) {
            try (DesktopDpiContext dpi = new DesktopDpiContext();
                 NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l));
                 LayeredFramePresenter presenter = new LayeredFramePresenter(64)) {
                HWND window = User32.INSTANCE.CreateWindowEx(WinUser.WS_EX_LAYERED | 0x08000000 | 0x80,
                        type.name(), "Herobrine native verification", WinUser.WS_POPUP, 32, 32, 64, 64,
                        null, null, type.instance(), null);
                check(window != null, "Native window was created");
                try (var tray = new DesktopTrayIcon(window, "Herobrine · 托盘测试")) {
                    if (tray.registered()) registered++;
                    check(tray.registered() || !shellAvailable, "Shell accepts the icon when Explorer has a tray");
                    tray.updateTooltip("Desktop test");
                    if (cycle == 0 && tray.registered()) {
                        var id = new DesktopShell32.NOTIFYICONDATA();
                        id.hWnd = window;
                        id.uID = 1;
                        check(DesktopShell32.INSTANCE.Shell_NotifyIconW(DesktopShell32.NIM_DELETE, id),
                                "Remove the fixture icon to simulate shell registration loss");
                        check(tray.handleShellRestart(User32.INSTANCE.RegisterWindowMessage("TaskbarCreated"))
                                && tray.registered(), "TaskbarCreated re-registers the owned icon");
                    }
                    tray.close();
                    check(!tray.registered(), "Closing the icon releases its registration");
                    int[] pixels = new int[4096];
                    for (int y = 16; y < 48; y++) for (int x = 16; x < 48; x++) pixels[y * 64 + x] = 0xFF48BBDA;
                    presenter.copy(pixels);
                    presenter.present(window, 32, 32);
                    IntByReference process = new IntByReference();
                    User32.INSTANCE.GetWindowThreadProcessId(window, process);
                    check(process.getValue() == Kernel32.INSTANCE.GetCurrentProcessId(), "Window belongs to the calling JVM");
                    check(User32.INSTANCE.IsWindow(window), "Window remains valid after alpha presentation");
                } finally { User32.INSTANCE.DestroyWindow(window); }
            }
            int resources = GuiResources.INSTANCE.GetGuiResources(Kernel32.INSTANCE.GetCurrentProcess(), 0);
            int users = GuiResources.INSTANCE.GetGuiResources(Kernel32.INSTANCE.GetCurrentProcess(), 1);
            if (cycle == 0) { baseline = resources; userBaseline = users; }
            check(users <= userBaseline + 1, "Repeated icon and window destruction releases USER handles");
            check(resources <= baseline + 1, "Repeated native window creation does not leak GDI resources");
        }
        System.out.println("DesktopTrayIcon: " + registered + "/51 shell registrations, 50 post-warmup GDI/USER cycles");
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((hwnd, msg, w, l) -> User32.INSTANCE.DefWindowProc(hwnd, msg, w, l))) {
            var area = DesktopDpiContext.workArea(null);
            HWND host = User32.INSTANCE.CreateWindowEx(User32.WS_EX_TOPMOST, type.name(), "Desktop session fixture",
                    WinUser.WS_OVERLAPPEDWINDOW, area.left() + 50, area.top() + 180, 380, 240,
                    null, null, type.instance(), null);
            try {
                User32.INSTANCE.ShowWindow(host, WinUser.SW_SHOWNOACTIVATE);
                productionLoop();
            } finally { User32.INSTANCE.DestroyWindow(host); }
        }
    }

    private static void productionLoop() throws Exception {
        AtomicBoolean notificationFocus = new AtomicBoolean();
        AtomicReference<Throwable> error = new AtomicReference<>();
        LatestFrameMailbox frames = new LatestFrameMailbox(192);
        DesktopLabels labels = new DesktopLabels("桌宠测试", "聊天", "关闭", "恢复", "置顶", "行走", "发送", "取消", "你", "等待", "已取消", "测试窗口");
        var lines = new java.util.concurrent.CopyOnWriteArrayList<DesktopDialogueEvent.Kind>();
        var sizes = new java.util.concurrent.CopyOnWriteArrayList<Integer>();
        var commands = new java.util.concurrent.CopyOnWriteArrayList<String>();
        var drags = new java.util.concurrent.atomic.AtomicInteger();
        DesktopPetActions actions = new DesktopPetActions() {
            @Override public void dialogueEvent(DesktopDialogueEvent event) { if (event != null) lines.add(event.kind()); }
            @Override public void dragCompleted(long now) { drags.incrementAndGet(); }
            @Override public void dialogueControl(String command) { commands.add(command); }
            @Override public void resize(int size) { sizes.add(size); }
            @Override public void chat(UUID id, String text) { }
            @Override public void cancelChat() { }
            @Override public void closePet() { }
            @Override public void failed(Throwable failure) { error.compareAndSet(null, failure); }
        };
        Win32DesktopWindow window = new Win32DesktopWindow(new DesktopPetOptions(192, 15, false, false), labels,
                DesktopInteractionProfile.DEFAULT, actions, frames, new java.util.Random(0) {
            @Override public double nextDouble() { return 0; }
            @Override public int nextInt(int bound) { return 0; }
        }, notificationFocus::get);
        window.start();
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (!window.isRunning() && !window.terminated().isDone() && System.nanoTime() < deadline) Thread.sleep(10);
            check(window.isRunning(), "Production window loop starts: " + error.get());
            var frame = frames.beginWrite();
            java.util.Arrays.fill(frame.pixels(), 0);
            for (int y = 64; y < 128; y++) for (int x = 64; x < 128; x++) frame.pixels()[y * 192 + x] = 0xFF48BBDA;
            frames.publish(frame);
            deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while ((window.awarenessScene().geometry() == null || window.dialogueSuspended())
                    && System.nanoTime() < deadline) Thread.sleep(10);
            check(window.awarenessScene().geometry() != null && !window.dialogueSuspended(), "First frame is visible and interactive");
            check(!window.pose().action().active(), "Native appearance does not force a greeting");
            var delivery = new DesktopDialogueDelivery("A real automatic line", false, () -> !window.dialogueSuspended());
            window.offerDialogue(delivery);
            check(delivery.result().get(3, TimeUnit.SECONDS).equals("A real automatic line"),
                    "Production loop acknowledges an ordinary bubble while it occupies its own presentation slot");
            requestedDialogueInQuietMode(window, notificationFocus);
            actionMenus(window);
            clickThrough(window, labels.title());
            long actionDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(12);
            while (!window.pose().action().active() && System.nanoTime() < actionDeadline) Thread.sleep(10);
            var selected = window.pose().action().action();
            check(selected == com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction.THINK
                            || selected == com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction.LOOK_AROUND,
                    "The real native loop chooses a calm action without a command");
            mouseMessages(labels.title(), lines, sizes, commands, drags);
            check(window.awarenessScene().chatWindow() == 0, "Clicking the pet never creates a chat window");
            window.visible(false);
            actionDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (window.pose().action().active() && System.nanoTime() < actionDeadline) Thread.sleep(10);
            check(!window.pose().action().active(), "Hidden native window cancels actions");
        } finally {
            window.close();
            window.terminated().get(5, TimeUnit.SECONDS);
        }
        check(error.get() == null && !window.isRunning(), "Production loop closes without native failure: " + error.get());
    }

    private static void mouseMessages(String title, java.util.List<DesktopDialogueEvent.Kind> lines, java.util.List<Integer> sizes,
                                      java.util.List<String> commands, java.util.concurrent.atomic.AtomicInteger drags) throws Exception {
        var api = User32.INSTANCE;
        HWND pet = api.FindWindow(null, title);
        RECT before = new RECT(); api.GetWindowRect(pet, before);
        WPARAM zero = new WPARAM(0);
        int w = before.right - before.left, x = w / 2, y = w * 3 / 5;
        var body = packed(x, y);
        api.SendMessage(pet, 0x0208, zero, packed(2, 2));
        check(!lines.contains(DesktopDialogueEvent.Kind.MIDDLE_CLICK_CALL), "Off-body middle button is not a call");
        api.SendMessage(pet, 0x0208, zero, body); api.SendMessage(pet, 0x0208, zero, body);
        check(java.util.Collections.frequency(lines, DesktopDialogueEvent.Kind.MIDDLE_CLICK_CALL) == 1, "WM_MBUTTONUP calls only once without capture");
        var screen = packed(before.left + x, before.top + y);
        api.SendMessage(pet, 0x020A, new WPARAM(120 << 16), screen);
        api.SendMessage(pet, 0x020A, new WPARAM(120 << 16 | 8), packed(before.left + 2, before.top + 2));
        check(sizes.isEmpty(), "Plain wheel and Ctrl+wheel outside the hero pass through unchanged");
        api.SendMessage(pet, 0x020A, new WPARAM(120 << 16 | 8), screen);
        check(sizes.equals(java.util.List.of(256)), "Ctrl-wheel uses screen coordinates and requests the next preset");
        api.SendMessage(pet, 0x0201, new WPARAM(1), body);
        api.SendMessage(pet, 0x0200, new WPARAM(1), packed(x + 5, y + 2));
        api.SendMessage(pet, 0x0202, zero, packed(x + 5, y + 2));
        RECT after = new RECT(); api.GetWindowRect(pet, after);
        check(before.left == after.left && before.top == after.top && commands.isEmpty(), "Sub-threshold motion restores the native origin, first torso tap is silent");
        api.SendMessage(pet, 0x0201, new WPARAM(1), body); api.SendMessage(pet, 0x0202, zero, body);
        check(commands.isEmpty(), "Two native button releases do not request chat");
        api.SendMessage(pet, 0x0201, new WPARAM(1), body); api.SendMessage(pet, 0x0215, zero, new LPARAM(0));
        api.SendMessage(pet, 0x0202, zero, body);
        Thread.sleep(850);
        check(drags.get() == 0 && commands.isEmpty() && !lines.contains(DesktopDialogueEvent.Kind.DRAG_HOLD_COMPLAINT), "Neither jitter taps nor cancelled capture report a completed drag");
    }

    private static LPARAM packed(int x, int y) { return new LPARAM((long) (y & 0xffff) << 16 | (x & 0xffff)); }

    private static void clickThrough(Win32DesktopWindow window, String fixtureTitle) throws Exception {
        HWND pet = User32.INSTANCE.FindWindow(null, fixtureTitle);
        check(pet != null, "Locate the production fixture HWND");
        window.syncClickThrough(true);
        awaitTransparency(pet, true);
        try (NativeWindowClass type = new NativeWindowClass((hwnd, msg, w, l) -> User32.INSTANCE.DefWindowProc(hwnd, msg, w, l))) {
            HWND game = User32.INSTANCE.CreateWindowEx(0, type.name(), "Crossing fixture", WinUser.WS_OVERLAPPEDWINDOW,
                    20, 20, 600, 400, null, null, type.instance(), null);
            try {
                window.placement(new DesktopWindowPlacement(DesktopSceneSource.handle(game), .5F, true));
                awaitTransparency(pet, false);
                window.placement(null);
                awaitTransparency(pet, true);
            } finally { User32.INSTANCE.DestroyWindow(game); }
        }
        window.syncClickThrough(false);
        awaitTransparency(pet, false);
    }

    private static void awaitTransparency(HWND hwnd, boolean expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        boolean transparent;
        do {
            transparent = (User32.INSTANCE.GetWindowLong(hwnd, WinUser.GWL_EXSTYLE) & WinUser.WS_EX_TRANSPARENT) != 0;
            if (transparent == expected) break;
            Thread.sleep(10);
        } while (System.nanoTime() < deadline);
        check(transparent == expected, "The live extended style follows the preference and crossing state");
    }

    private static void resizedFrames() {
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l));
             LatestFrameMailbox frames = new LatestFrameMailbox(192);
             DesktopFramePresenter presenter = new DesktopFramePresenter(frames)) {
            HWND window = User32.INSTANCE.CreateWindowEx(WinUser.WS_EX_LAYERED | 0x08000000 | 0x80,
                    type.name(), "Desktop live resize verification", WinUser.WS_POPUP, 32, 32, 192, 192,
                    null, null, type.instance(), null);
            check(window != null, "Live resize fixture window was created");
            try {
                DesktopMotion motion = new DesktopMotion(new DesktopMotion.Area(0, 0, 1600, 1000), 192);
                int baseline = -1;
                for (int cycle = 0; cycle < 30; cycle++) {
                    int size = cycle % 2 == 0 ? 192 : 512;
                    frames.resize(size);
                    var frame = frames.beginWrite();
                    java.util.Arrays.fill(frame.pixels(), 0xFF48BBDA);
                    frames.publish(frame);
                    double feetX = motion.feetX(), feetY = motion.feetY();
                    if (motion.size() != size) {
                        check(!presenter.update(motion, false), "Dragging/crossing defers the frame-size swap");
                        check(motion.size() != size, "Deferred resize leaves motion unchanged");
                    }
                    check(presenter.update(motion, true), "Resized frame is accepted");
                    presenter.present(window, motion.x(), motion.y());
                    RECT bounds = new RECT();
                    User32.INSTANCE.GetWindowRect(window, bounds);
                    check(bounds.right - bounds.left == size && bounds.bottom - bounds.top == size, "Native window follows the presented frame dimensions");
                    check(Math.abs(feetX - motion.feetX()) < .01 && Math.abs(feetY - motion.feetY()) < .01, "Live native resize preserves feet position");
                    int resources = GuiResources.INSTANCE.GetGuiResources(Kernel32.INSTANCE.GetCurrentProcess(), 0);
                    if (cycle == 0) baseline = resources;
                    check(resources <= baseline + 1, "Repeated live resize releases old native bitmaps");
                }
            } finally { User32.INSTANCE.DestroyWindow(window); }
        }
    }

    private static void chatControls() throws Exception {
        AtomicReference<String> submitted = new AtomicReference<>();
        AtomicReference<UUID> request = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        DesktopLabels labels = new DesktopLabels("桌宠输入测试", "聊天", "关闭", "恢复", "置顶", "行走", "发送", "取消", "你", "等待", "已取消", "测试");
        DesktopPetActions actions = new DesktopPetActions() {
            @Override public void chat(UUID id, String text) { request.set(id); submitted.set(text); }
            @Override public void cancelChat() { }
            @Override public void closePet() { }
            @Override public void failed(Throwable error) { failure.set(error); }
        };
        try (DesktopDpiContext dpi = new DesktopDpiContext(); DesktopChatWindow chat = new DesktopChatWindow(labels, actions)) {
            var create = DesktopChatWindow.class.getDeclaredMethod("create", int.class, int.class);
            create.setAccessible(true); create.invoke(chat, 20, 20);
            var windowField = DesktopChatWindow.class.getDeclaredField("window"); windowField.setAccessible(true);
            HWND window = (HWND) windowField.get(chat);
            HWND input = DesktopUser32.INSTANCE.GetDlgItem(window, 104);
            check(input != null, "Unicode chat input is created");
            DesktopUser32.INSTANCE.SetWindowText(input, "桌面聊天测试 😀");
            User32.INSTANCE.SendMessage(window, 0x0111, new WPARAM(101), new LPARAM(0));
            check("桌面聊天测试 😀".equals(submitted.get()), "Native chat submits complete Unicode text");
            chat.update(new DesktopChatUpdate(request.get(), "你好，我在桌面上。", true, false));
            HWND history = DesktopUser32.INSTANCE.GetDlgItem(window, 103);
            char[] buffer = new char[1024];
            int length = User32.INSTANCE.GetWindowText(history, buffer, buffer.length);
            check(new String(buffer, 0, length).contains("你好，我在桌面上。"), "Native chat displays the AI reply");
            try (DesktopSpeechBubble bubble = new DesktopSpeechBubble(window)) {
                bubble.show("桌面气泡测试", true);
                bubble.place(20, 20, 192, false, DesktopDpiContext.workArea(window));
            }
            check(failure.get() == null, "Native controls and bubble completed without callback errors");
        }
    }

    private static void actionMenus(Win32DesktopWindow window) throws Exception {
        HMENU menu = DesktopUser32.INSTANCE.CreatePopupMenu();
        check(menu != null, "Context menu can be allocated");
        try {
            var builder = Win32DesktopWindow.class.getDeclaredMethod("buildStyledMenu", HMENU.class);
            builder.setAccessible(true);
            builder.invoke(window, menu);
            int count = MenuInspection.INSTANCE.GetMenuItemCount(menu);
            check(count > 0, "The production styled menu contains session and display controls");
            var permitted = java.util.Set.of(1, 2, 4, 5, 7, 9, 10, 11, 12, 13, 14, 15);
            boolean chatAvailable = false;
            for (int i = 0; i < count; i++) {
                check(MenuInspection.INSTANCE.GetSubMenu(menu, i) == null, "There is no action-selection submenu");
                int id = MenuInspection.INSTANCE.GetMenuItemID(menu, i);
                if (id == 1) chatAvailable = true;
                check(id != 3, "Always-on-top is removed from the native context menu");
                check(id < 0 || id >= 900 || permitted.contains(id), "The native menu contains no stand, sit or animation command");
            }
            check(chatAvailable, "The native menu still offers an explicit chat action");
        } finally { DesktopUser32.INSTANCE.DestroyMenu(menu); }
    }

    private static void requestedDialogueInQuietMode(Win32DesktopWindow window, AtomicBoolean notificationFocus) throws Exception {
        try {
            notificationFocus.set(true);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (!window.dialogueSuspended() && System.nanoTime() < deadline) Thread.sleep(10);
            check(window.dialogueSuspended() && !window.requestedDialogueSuspended(),
                    "Focus quiet mode suppresses automatic speech while allowing a user-requested reply");
            var automatic = new DesktopDialogueDelivery("Do not interrupt", false, () -> true);
            window.offerDialogue(automatic);
            check(automatic.result().get(3, TimeUnit.SECONDS).isEmpty(), "Quiet mode still discards an automatic bubble");
            var requested = new DesktopDialogueDelivery("You asked me to say something", true, () -> true);
            window.offerDialogue(requested);
            check(requested.result().get(3, TimeUnit.SECONDS).equals(requested.text()),
                    "An explicit reply is displayed even during focus quiet mode and replaces the previous bubble");
        } finally { notificationFocus.set(false); }
    }

    private static void dialogueBubble() {
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l))) {
            HWND owner = User32.INSTANCE.CreateWindowEx(0x08000000 | 0x80, type.name(), "Dialogue verification", WinUser.WS_POPUP,
                    32, 32, 64, 64, null, null, type.instance(), null);
            check(owner != null, "Dialogue fixture owner exists");
            var commands = new java.util.ArrayList<String>();
            try (DesktopSpeechBubble bubble = new DesktopSpeechBubble(owner, DesktopLabels.DialogueButtons.DEFAULT, commands::add)) {
                long foreground = DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow());
                User32.INSTANCE.ShowWindow(owner, WinUser.SW_SHOWNOACTIVATE);
                bubble.show("Then what? A door waited. " + "故事".repeat(80), true);
                check(bubble.displayedText().isEmpty(), "Prepared bubble is not yet acknowledged as displayed");
                bubble.place(200, 200, 192, false, DesktopDpiContext.workArea(owner));
                String displayed = bubble.displayedText();
                check(!displayed.isEmpty() && displayed.endsWith("…") && displayed.codePointCount(0, displayed.length()) == 111,
                        "Acknowledgement uses the exact visible truncated text");
                check(DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow()) == foreground, "Automatic bubble never takes foreground focus");
                bubble.hide();
                check(bubble.displayedText().isEmpty(), "Hidden bubble provides no displayed text");
                HWND handle = new HWND(Pointer.createConstant(bubble.handle()));
                for (int index = 0; index < 3; index++) {
                    bubble.showDialogue("A thought to continue");
                    bubble.place(200, 200, 192, false, DesktopDpiContext.workArea(owner));
                    RECT bounds = new RECT(); User32.INSTANCE.GetWindowRect(handle, bounds);
                    int x = (bounds.right - bounds.left) * (2 * index + 1) / 6;
                    int y = bounds.bottom - bounds.top - 8;
                    long screenPoint = ((long) (bounds.top + y) & 0xffff) << 16 | (bounds.left + x) & 0xffff;
                    check(User32.INSTANCE.SendMessage(handle, 0x0084, new WPARAM(0), new LPARAM(screenPoint)).longValue() == 1,
                            "Dialogue footer accepts pointer input");
                    check(User32.INSTANCE.SendMessage(handle, 0x0021, new WPARAM(0), new LPARAM(0)).longValue() == 3,
                            "Footer clicks explicitly decline window activation");
                    User32.INSTANCE.SendMessage(handle, 0x0202, new WPARAM(0), new LPARAM((long) y << 16 | x));
                    check(!bubble.visible(), "A handled shortcut closes its bubble");
                    check(DesktopSceneSource.handle(User32.INSTANCE.GetForegroundWindow()) == foreground, "Quiet and new-topic buttons do not take focus");
                }
                check(commands.equals(java.util.List.of("chat with me", "another topic", "pause auto chat")),
                        "Three footer buttons dispatch distinct local actions");
                bubble.show("Ordinary status", true); bubble.place(200, 200, 192, false, DesktopDpiContext.workArea(owner));
                RECT bounds = new RECT(); User32.INSTANCE.GetWindowRect(handle, bounds);
                long point = ((long) (bounds.bottom - 8) & 0xffff) << 16 | (bounds.left + 20) & 0xffff;
                check(User32.INSTANCE.SendMessage(handle, 0x0084, new WPARAM(0), new LPARAM(point)).longValue() == -1,
                        "Status bubbles without shortcuts remain click-through");
            } finally { User32.INSTANCE.DestroyWindow(owner); }
        }
    }

    private static void crossingGeometry() {
        try (DesktopDpiContext dpi = new DesktopDpiContext();
             NativeWindowClass type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l))) {
            HWND game = User32.INSTANCE.CreateWindowEx(0, type.name(), "Crossing geometry verification", WinUser.WS_OVERLAPPEDWINDOW,
                    40, 40, 800, 600, null, null, type.instance(), null);
            check(game != null, "Crossing geometry fixture created");
            try {
                long handle = Pointer.nativeValue(game.getPointer());
                DesktopCrossingPosition positions = new DesktopCrossingPosition();
                POINT normal = positions.position(new DesktopWindowPlacement(handle, 1, false), 192, null);
                User32.INSTANCE.ShowWindow(game, WinUser.SW_MINIMIZE);
                POINT minimized = positions.position(new DesktopWindowPlacement(handle, 1, false), 192, null);
                check(normal.x == minimized.x && normal.y == minimized.y, "Final crossing placement survives Minecraft minimizing during handoff");
                POINT returnOrigin = new POINT(220, 160);
                POINT returning = positions.position(new DesktopWindowPlacement(handle, 0, true), 192, returnOrigin);
                check(returning.x == returnOrigin.x && returning.y == returnOrigin.y, "Return begins at current desktop position");
            } finally { User32.INSTANCE.DestroyWindow(game); }
        }
    }

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
