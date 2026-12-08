package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

final class DesktopSceneSource {
    private static final long POLL_NANOS = 250_000_000L;
    private static final long FOLLOW_NANOS = 50_000_000L;
    private long nextPoll;
    private DesktopScene latest;
    private boolean dwmAvailable = true;
    private boolean followingBorder;
    private long fullscreenForeground;

    DesktopScene poll(long now, Set<Long> excluded) {
        return poll(now, excluded, false);
    }

    DesktopScene poll(long now, Set<Long> excluded, boolean following) {
        return poll(now, excluded, following, 0, false);
    }

    DesktopScene poll(long now, Set<Long> excluded, boolean following, long gameWindow, boolean gameFullscreen) {
        long foreground = gameFullscreen && handle(User32.INSTANCE.GetForegroundWindow()) == gameWindow ? gameWindow : 0;
        if (latest == null || now >= nextPoll || following != followingBorder || foreground != fullscreenForeground) {
            followingBorder = following;
            fullscreenForeground = foreground;
            nextPoll = now + (following ? FOLLOW_NANOS : POLL_NANOS);
            latest = capture(excluded, foreground);
        }
        return latest;
    }

    void invalidate() { nextPoll = 0; }

    DesktopScene capture(Set<Long> excluded) { return capture(excluded, 0); }

    DesktopScene capture(Set<Long> excluded, long fullscreenWindow) {
        var windows = new ArrayList<DesktopScene.Window>();
        var visited = new HashSet<Long>();
        long desktop = handle(User32.INSTANCE.GetDesktopWindow());
        HWND shellWindow = DesktopUser32.INSTANCE.GetShellWindow();
        long shell = handle(shellWindow);
        IntByReference shellProcess = new IntByReference();
        if (shellWindow != null) User32.INSTANCE.GetWindowThreadProcessId(shellWindow, shellProcess);
        HWND window = DesktopUser32.INSTANCE.GetTopWindow(null);
        try (Memory bounds = new Memory(16); Memory cloaked = new Memory(4)) {
            for (int count = 0; window != null && count < 256; count++) {
                long id = handle(window);
                if (id == 0 || !visited.add(id)) break;
                if (id != desktop && id != shell && !excluded.contains(id)) {
                    DesktopScene.Window entry = geometry(window, bounds, cloaked, shellProcess.getValue());
                    if (id == fullscreenWindow) entry = fullscreenGeometry(window, entry);
                    if (entry != null) windows.add(entry);
                }
                window = User32.INSTANCE.GetWindow(window, new DWORD(2));
            }
        }
        var monitors = DesktopDpiContext.monitors();
        return new DesktopScene(windows, monitors.stream().map(DesktopDpiContext.Display::bounds).toList(),
                monitors.stream().map(DesktopDpiContext.Display::workArea).toList());
    }

    private DesktopScene.Window geometry(HWND window, Memory bounds, Memory cloaked, int shellProcess) {
        if (!User32.INSTANCE.IsWindowVisible(window) || DesktopUser32.INSTANCE.IsIconic(window)) return null;
        int style = User32.INSTANCE.GetWindowLong(window, -16);
        int extended = User32.INSTANCE.GetWindowLong(window, -20);
        if ((style & WinUser.WS_CHILD) != 0 || (extended & WinUser.WS_EX_TRANSPARENT) != 0) return null;
        RECT rectangle = new RECT();
        if (!User32.INSTANCE.GetWindowRect(window, rectangle)) return null;
        if (dwmAvailable) {
            try {
                if (DesktopDwm.INSTANCE.DwmGetWindowAttribute(window, 14, cloaked, 4) == 0 && cloaked.getInt(0) != 0) return null;
                if (DesktopDwm.INSTANCE.DwmGetWindowAttribute(window, 9, bounds, 16) == 0) {
                    rectangle.left = bounds.getInt(0); rectangle.top = bounds.getInt(4);
                    rectangle.right = bounds.getInt(8); rectangle.bottom = bounds.getInt(12);
                }
            } catch (LinkageError unavailable) { dwmAvailable = false; }
        }
        if ((long) rectangle.right - rectangle.left < 40 || (long) rectangle.bottom - rectangle.top < 24) return null;
        IntByReference process = new IntByReference();
        if (User32.INSTANCE.GetWindowThreadProcessId(window, process) == 0) return null;
        boolean standable = (extended & 0x08000080) == 0 && (style & (WinUser.WS_CAPTION | WinUser.WS_THICKFRAME)) != 0;
        // Shell-owned borderless surfaces include wallpaper hosts; Explorer's framed windows remain usable.
        if (shellProcess != 0 && process.getValue() == shellProcess && !standable) return null;
        return new DesktopScene.Window(new DesktopScene.WindowId(handle(window), process.getValue()),
                rectangle.left, rectangle.top, rectangle.right, rectangle.bottom, standable, DesktopUser32.INSTANCE.IsZoomed(window));
    }

    private DesktopScene.Window fullscreenGeometry(HWND window, DesktopScene.Window fallback) {
        if (DesktopUser32.INSTANCE.IsIconic(window) || !User32.INSTANCE.IsWindowVisible(window)) return fallback;
        WinUser.MONITORINFO info = new WinUser.MONITORINFO();
        var monitor = User32.INSTANCE.MonitorFromWindow(window, WinUser.MONITOR_DEFAULTTONEAREST);
        IntByReference process = new IntByReference();
        if (!User32.INSTANCE.GetMonitorInfo(monitor, info).booleanValue()
                || User32.INSTANCE.GetWindowThreadProcessId(window, process) == 0) return fallback;
        return new DesktopScene.Window(new DesktopScene.WindowId(handle(window), process.getValue()),
                info.rcMonitor.left, info.rcMonitor.top, info.rcMonitor.right, info.rcMonitor.bottom, false);
    }

    static long handle(HWND window) { return window == null ? 0 : Pointer.nativeValue(window.getPointer()); }
}
