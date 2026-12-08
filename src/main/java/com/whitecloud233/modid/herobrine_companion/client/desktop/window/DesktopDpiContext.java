package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopMotion;

final class DesktopDpiContext implements AutoCloseable {
    private final Pointer previous;

    DesktopDpiContext() {
        Pointer saved;
        try {
            saved = DesktopUser32.INSTANCE.SetThreadDpiAwarenessContext(Pointer.createConstant(-4));
        } catch (UnsatisfiedLinkError unsupported) {
            saved = null;
        }
        previous = saved;
    }

    static DesktopMotion.Area workArea(HWND window) {
        WinUser.HMONITOR monitor;
        if (window != null) monitor = User32.INSTANCE.MonitorFromWindow(window, WinUser.MONITOR_DEFAULTTONEAREST);
        else {
            POINT cursor = new POINT();
            User32.INSTANCE.GetCursorPos(cursor);
            POINT.ByValue point = new POINT.ByValue();
            point.x = cursor.x;
            point.y = cursor.y;
            monitor = User32.INSTANCE.MonitorFromPoint(point, WinUser.MONITOR_DEFAULTTONEAREST);
        }
        WinUser.MONITORINFO info = new WinUser.MONITORINFO();
        if (!User32.INSTANCE.GetMonitorInfo(monitor, info).booleanValue())
            throw new IllegalStateException("Cannot query desktop work area");
        return new DesktopMotion.Area(info.rcWork.left, info.rcWork.top, info.rcWork.right, info.rcWork.bottom);
    }

    static DesktopMotion.Area workAreaAt(int x, int y) {
        POINT.ByValue point = new POINT.ByValue();
        point.x = x; point.y = y;
        WinUser.MONITORINFO info = new WinUser.MONITORINFO();
        if (!User32.INSTANCE.GetMonitorInfo(User32.INSTANCE.MonitorFromPoint(point, WinUser.MONITOR_DEFAULTTONEAREST), info).booleanValue())
            return workArea(null);
        return new DesktopMotion.Area(info.rcWork.left, info.rcWork.top, info.rcWork.right, info.rcWork.bottom);
    }

    record Display(DesktopMotion.Area bounds, DesktopMotion.Area workArea) { }

    static java.util.List<DesktopMotion.Area> displays() {
        return monitors().stream().map(Display::bounds).toList();
    }

    static java.util.List<Display> monitors() {
        java.util.List<Display> result = new java.util.ArrayList<>();
        boolean ok = User32.INSTANCE.EnumDisplayMonitors(null, null, (monitor, dc, rectangle, data) -> {
            if (rectangle.right > rectangle.left && rectangle.bottom > rectangle.top) {
                var bounds = new DesktopMotion.Area(rectangle.left, rectangle.top, rectangle.right, rectangle.bottom);
                var work = bounds;
                WinUser.MONITORINFO info = new WinUser.MONITORINFO();
                if (User32.INSTANCE.GetMonitorInfo(monitor, info).booleanValue()) {
                    bounds = new DesktopMotion.Area(info.rcMonitor.left, info.rcMonitor.top, info.rcMonitor.right, info.rcMonitor.bottom);
                    if (info.rcWork.right > info.rcWork.left && info.rcWork.bottom > info.rcWork.top)
                        work = new DesktopMotion.Area(info.rcWork.left, info.rcWork.top, info.rcWork.right, info.rcWork.bottom);
                    else work = bounds;
                }
                result.add(new Display(bounds, work));
            }
            return result.size() < 32 ? 1 : 0;
        }, new com.sun.jna.platform.win32.WinDef.LPARAM(0)).booleanValue();
        if (!ok && result.isEmpty()) {
            int x = User32.INSTANCE.GetSystemMetrics(76), y = User32.INSTANCE.GetSystemMetrics(77);
            int width = User32.INSTANCE.GetSystemMetrics(78), height = User32.INSTANCE.GetSystemMetrics(79);
            if (width <= 0 || height <= 0) throw new IllegalStateException("Cannot query desktop displays");
            var bounds = new DesktopMotion.Area(x, y, x + width, y + height);
            result.add(new Display(bounds, bounds));
        }
        if (result.isEmpty()) {
            var work = workArea(null);
            result.add(new Display(work, work));
        }
        result.sort(java.util.Comparator.comparingInt((Display display) -> display.bounds().left())
                .thenComparingInt(display -> display.bounds().top()));
        return java.util.List.copyOf(result);
    }

    static int dpi(HWND window) {
        try { return Math.max(96, DesktopUser32.INSTANCE.GetDpiForWindow(window)); }
        catch (UnsatisfiedLinkError unsupported) { return 96; }
    }

    @Override
    public void close() {
        if (previous != null) DesktopUser32.INSTANCE.SetThreadDpiAwarenessContext(previous);
    }
}
