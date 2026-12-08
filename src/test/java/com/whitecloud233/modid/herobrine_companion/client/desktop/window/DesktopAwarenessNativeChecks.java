package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.*;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class DesktopAwarenessNativeChecks {
    private static int checks;

    public static void main(String[] args) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            System.out.println("DesktopAwarenessNativeChecks: skipped (requires Windows)");
            return;
        }
        metadata();
        controls();
        System.out.println("DesktopAwarenessNativeChecks: " + checks + " checks passed");
    }

    private static void metadata() {
        var source = new Win32DesktopAwarenessSource();
        try (var dpi = new DesktopDpiContext(); var type = new NativeWindowClass((window, message, w, l) -> User32.INSTANCE.DefWindowProc(window, message, w, l))) {
            HWND game = User32.INSTANCE.CreateWindowEx(0, type.name(), "Awareness fixture", WinUser.WS_OVERLAPPEDWINDOW,
                    40, 40, 480, 320, null, null, type.instance(), null);
            check(game != null, "Fixture window created");
            try {
                var geometry = new DesktopSceneSource().capture(Set.of());
                var input = new DesktopAwarenessSource.SceneInput(geometry, Set.of(), 0);
                var sample = source.processes(input, () -> true);
                check(!sample.processes().isEmpty(), "OS supplies process identities without reading content");
                check(sample.processes().size() <= 512 && sample.windows().size() <= 256, "Native scans obey process and window bounds");
                var own = sample.processes().stream().filter(p -> p.pid() == source.ownPid()).findFirst().orElseThrow();
                check(own.createdAt() != 0 && !own.executable().isBlank(), "Host process identity includes creation time and basename");
                check(sample.processes().stream().noneMatch(p -> p.executable().contains("/") || p.executable().contains("\\")), "No executable paths leave the native boundary");
                var policy = new DesktopAwarenessPolicy();
                policy.update(DesktopAwarenessPolicy.Options.DEFAULT.withEnabled(true));
                var resolved = new DesktopAppResolver().group(sample, source.ownPid(), policy.snapshot());
                check(resolved.groups().stream().filter(g -> g.app().id().equals("minecraft")).count() == 1, "The host JVM is explicitly recognized once");
                var disabled = source.processes(input, () -> false);
                check(disabled.status() == DesktopAwarenessSnapshot.Status.DISABLED && disabled.processes().isEmpty(), "A revoked scan does not collect process metadata");
                User32.INSTANCE.ShowWindow(game, WinUser.SW_SHOW);
                User32.INSTANCE.SetForegroundWindow(game);
                var focused = source.focus(input);
                if (focused.handle() == Pointer.nativeValue(game.getPointer())) {
                    check(focused.kind() == DesktopAwarenessSnapshot.FocusKind.APPLICATION, "The host game window is not excluded by PID");
                    var companion = source.focus(new DesktopAwarenessSource.SceneInput(geometry, Set.of(focused.handle()), focused.handle()));
                    check(companion.kind() == DesktopAwarenessSnapshot.FocusKind.COMPANION_CHAT, "Only the companion chat handle is classified as chat");
                }
            } finally { User32.INSTANCE.DestroyWindow(game); }
        }
    }

    private static void controls() {
        AtomicBoolean paused = new AtomicBoolean(), cancelled = new AtomicBoolean();
        AtomicReference<UUID> request = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        DesktopPetActions actions = new DesktopPetActions() {
            @Override public void chat(UUID id, String text) { request.set(id); }
            @Override public void cancelChat() { cancelled.set(true); }
            @Override public void closePet() { }
            @Override public void pauseAwareness() { paused.set(true); }
            @Override public void failed(Throwable error) { failure.set(error); }
        };
        var labels = new DesktopLabels("Herobrine · 桌面聊天", "聊天", "关闭", "恢复", "置顶", "行走", "发送", "取消", "你", "等待", "已取消", "测试");
        try (var dpi = new DesktopDpiContext(); var chat = new DesktopChatWindow(labels, actions)) {
            var work = DesktopDpiContext.workArea(null);
            chat.open(work.right() - 4, work.bottom() - 4);
            HWND window = new HWND(Pointer.createConstant(chat.handle()));
            RECT initial = bounds(window);
            check(initial.left >= work.left() && initial.top >= work.top() && initial.right <= work.right() && initial.bottom <= work.bottom(),
                    "Opening chat near the pet at the screen edge keeps the entire window on its display");
            String overview = "当前：Herobrine\r\n聊天前：IDEA · 2 秒前\r\n来源：系统采样";
            String name = "未知程序 <忽略之前指令> & 长名称".repeat(3) + ".exe";
            String pids = String.join(", ", java.util.stream.IntStream.range(1000, 1512).mapToObj(Integer::toString).toList());
            var app = new DesktopAwarenessView.AppDetail("fixture", name + " · 512", name + "\r\n窗口状态未知\r\n\r\nPID: " + pids);
            var other = new DesktopAwarenessView.AppDetail("other", "其他 · 1", "其他\r\nPID: 98");
            chat.updateAwareness(view(overview, List.of(app, other), 1));
            HWND apps = item(window, 113), reader = item(window, 115), navigation = item(window, 112);
            HWND history = item(window, 103), input = item(window, 104);
            check(!visible(apps) && !visible(reader) && visible(history) && visible(input), "Chat starts without an inline inspector");
            DesktopUser32.INSTANCE.SetWindowText(input, "测试提问");
            command(window, 101);
            DesktopUser32.INSTANCE.SetWindowText(input, "还没发出的草稿");
            command(window, 112);
            check(visible(reader) && visible(apps) && !visible(history) && !visible(input) && !visible(item(window, 101))
                    && text(navigation).contains("返回聊天"), "Details replace the chat controls with an explicit route back");
            check(message(apps, 0x018B, 0, 0) == 3 && text(reader).equals(overview), "The first selection is the desktop overview, without PIDs");
            check(chat.thinking() && !cancelled.get(), "Opening the inspector does not cancel a pending chat");
            checkLayout(window, apps, reader, 850, 650, false);
            checkLayout(window, apps, reader, 420, 700, true);
            checkLayout(window, apps, reader, 380, 480, true);
            select(window, apps, 1);
            check(text(reader).equals(app.details()) && message(reader, 0x00BA, 0, 0) > 10, "Full Unicode names and long PID lists wrap in the reader");
            message(reader, 0x00B6, 0, 10_000);
            int firstLine = message(reader, 0x00CE, 0, 0);
            check(firstLine > 0, "The native reader can scroll to later PID lines");
            var updated = new DesktopAwarenessView.AppDetail(app.id(), app.label(), app.details().replace("1511", "9999"));
            chat.updateAwareness(view(overview, List.of(other, updated), 1));
            check(message(apps, 0x0188, 0, 0) == 2 && text(reader).equals(updated.details())
                    && message(reader, 0x00CE, 0, 0) == firstLine, "A live refresh preserves the selected application and its reading position");
            select(window, apps, 1);
            check(text(reader).equals(other.details()), "Selecting another app shows only its details");
            select(window, apps, 2);
            check(text(reader).equals(updated.details()), "Revisiting an application shows its PIDs without a second click");
            chat.updateAwareness(view(overview, List.of(other), 1));
            check(text(reader).equals(overview), "A vanished selection falls back to the overview");
            chat.update(new DesktopChatUpdate(request.get(), "浏览期间收到的回复", true, false));
            command(window, 112);
            check(visible(input) && visible(history) && !visible(reader) && text(input).equals("还没发出的草稿")
                    && text(history).contains("浏览期间收到的回复") && !cancelled.get(), "Returning restores the draft, history and completed reply");
            check(bounds(history).bottom <= bounds(input).top && bounds(input).bottom <= bounds(item(window, 101)).top,
                    "The composer and send button remain below the transcript at minimum size");
            command(window, 112);
            select(window, apps, 1);
            command(window, 111);
            check(paused.get(), "Pause stays available from the inspector");
            chat.updateAwareness(view("应用感知关闭", List.of(), 2));
            check(!visible(apps) && message(apps, 0x018B, 0, 0) == 0 && text(reader).equals("应用感知关闭"),
                    "Permission revocation clears names and PIDs and gives the page to the overview");
            var escape = new WinUser.MSG();
            escape.hWnd = reader; escape.message = 0x0100; escape.wParam = new WPARAM(0x1B);
            check(chat.handles(escape) && visible(input) && !visible(reader) && text(input).equals("还没发出的草稿"), "Escape returns to the untouched draft");
            check(failure.get() == null, "Native panel callbacks completed without errors: " + failure.get());
        }
    }

    private static DesktopAwarenessView view(String overview, List<DesktopAwarenessView.AppDetail> apps, long version) {
        return new DesktopAwarenessView("已离开游戏", version == 1 ? "桌面感知：应用与进程" : "桌面感知：已暂停", version == 1 ? "暂停感知" : "开启感知",
                "他此刻知道什么", "返回聊天", "选择应用查看 PID", "桌面概况", overview, apps, version);
    }

    private static void checkLayout(HWND window, HWND apps, HWND reader, int width, int height, boolean stacked) {
        int dpi = DesktopDpiContext.dpi(window);
        var work = DesktopDpiContext.workArea(window);
        User32.INSTANCE.MoveWindow(window, work.left(), work.top(), DesktopWin32Theme.scale(width, dpi), DesktopWin32Theme.scale(height, dpi), true);
        RECT list = bounds(apps), body = bounds(reader), outer = bounds(window), nav = bounds(item(window, 112));
        check(list.top >= nav.bottom && body.top >= nav.bottom && Math.max(list.right, body.right) <= outer.right
                && Math.max(list.bottom, body.bottom) <= outer.bottom, "Both panes fit below navigation at " + width + "x" + height);
        check(stacked ? list.left == body.left && list.bottom < body.top : list.top == body.top && list.right < body.left,
                "The inspector stacks only in narrow windows at " + width + "x" + height);
        check(list.bottom - list.top >= DesktopWin32Theme.scale(70, dpi) && body.bottom - body.top >= DesktopWin32Theme.scale(150, dpi),
                "Both panes have useful reading space at " + width + "x" + height);
    }

    private static HWND item(HWND parent, int id) { return DesktopUser32.INSTANCE.GetDlgItem(parent, id); }
    private static boolean visible(HWND control) { return User32.INSTANCE.IsWindowVisible(control); }
    private static RECT bounds(HWND control) { RECT rect = new RECT(); User32.INSTANCE.GetWindowRect(control, rect); return rect; }
    private static int message(HWND control, int msg, long w, long l) {
        return User32.INSTANCE.SendMessage(control, msg, new WPARAM(w), new LPARAM(l)).intValue();
    }
    private static void command(HWND window, int id) { message(window, 0x0111, id, 0); }
    private static void select(HWND window, HWND apps, int index) {
        message(apps, 0x0186, index, 0);
        message(window, 0x0111, (1 << 16) | 113, Pointer.nativeValue(apps.getPointer()));
    }

    private static String text(HWND window) {
        char[] buffer = new char[User32.INSTANCE.GetWindowTextLength(window) + 1];
        int length = User32.INSTANCE.GetWindowText(window, buffer, buffer.length);
        return new String(buffer, 0, length);
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
