package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.Tlhelp32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.IntByReference;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.BooleanSupplier;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessSnapshot.*;

public final class Win32DesktopAwarenessSource implements DesktopAwarenessSource {
    private static final long SCAN_BUDGET_NANOS = 250_000_000L;
    private final long ownPid = Integer.toUnsignedLong(Kernel32.INSTANCE.GetCurrentProcessId());

    @Override public long ownPid() { return ownPid; }

    @Override public ProcessSample processes(SceneInput scene, BooleanSupplier allowed) {
        long started = System.nanoTime();
        long deadline = started + SCAN_BUDGET_NANOS;
        if (!allowed.getAsBoolean()) return new ProcessSample(Status.DISABLED, started, false, List.of(), List.of(), false);
        List<ProcessEntry> processes = new ArrayList<>();
        char[] ownName = new char[81];
        int ownLength = DesktopAwarenessNative.ProcessNames.INSTANCE.GetModuleBaseName(Kernel32.INSTANCE.GetCurrentProcess(), null, ownName, ownName.length);
        processes.add(new ProcessEntry(ownPid, creationTime((int) ownPid), ownLength > 0 ? Native.toString(ownName) : ""));
        HANDLE snapshot = Kernel32.INSTANCE.CreateToolhelp32Snapshot(Tlhelp32.TH32CS_SNAPPROCESS, new DWORD(0));
        if (snapshot == null || WinBase.INVALID_HANDLE_VALUE.equals(snapshot))
            return new ProcessSample(Status.PARTIAL, started, true, processes, List.of(), false);
        boolean truncated = false, complete = true;
        try {
            Tlhelp32.PROCESSENTRY32 entry = new Tlhelp32.PROCESSENTRY32();
            boolean more = Kernel32.INSTANCE.Process32First(snapshot, entry);
            if (!more) complete = false;
            while (more) {
                if (!allowed.getAsBoolean() || System.nanoTime() >= deadline || processes.size() >= PROCESS_LIMIT) {
                    truncated = true;
                    break;
                }
                long pid = entry.th32ProcessID.longValue();
                if (pid != ownPid) processes.add(new ProcessEntry(pid, creationTime((int) pid), Native.toString(entry.szExeFile)));
                more = Kernel32.INSTANCE.Process32Next(snapshot, entry);
            }
            if (!more && Kernel32.INSTANCE.GetLastError() != 18) complete = false;
        } finally { Kernel32.INSTANCE.CloseHandle(snapshot); }
        var windows = new ArrayList<WindowEntry>();
        var visited = new HashSet<Long>();
        HWND window = DesktopUser32.INSTANCE.GetTopWindow(null);
        int count = 0;
        while (window != null && count++ < WINDOW_LIMIT && System.nanoTime() < deadline && allowed.getAsBoolean()) {
            long id = DesktopSceneSource.handle(window);
            if (id == 0 || !visited.add(id)) break;
            if (!scene.companionWindows().contains(id)) {
                IntByReference process = new IntByReference();
                if (User32.INSTANCE.GetWindowThreadProcessId(window, process) != 0) {
                    var windowId = new DesktopScene.WindowId(id, process.getValue());
                    boolean visible = scene.geometry() != null && scene.geometry().windows().stream().anyMatch(w -> w.id().equals(windowId));
                    windows.add(new WindowEntry(windowId, visible, DesktopUser32.INSTANCE.IsIconic(window)));
                } else complete = false;
            }
            window = User32.INSTANCE.GetWindow(window, new DWORD(2));
        }
        boolean windowsComplete = window == null;
        truncated |= !windowsComplete;
        return new ProcessSample(complete && !truncated ? Status.OBSERVED : Status.PARTIAL,
                started, truncated, processes, windows, windowsComplete);
    }

    @Override public FocusSample focus(SceneInput scene) {
        long now = System.nanoTime();
        HWND window = User32.INSTANCE.GetForegroundWindow();
        long id = DesktopSceneSource.handle(window);
        if (id == 0) return new FocusSample(Status.UNAVAILABLE, now, 0, 0, 0, FocusKind.UNKNOWN, true);
        FocusKind kind = FocusKind.APPLICATION;
        HWND owner = window;
        for (int i = 0; owner != null && i < 8; i++) {
            long handle = DesktopSceneSource.handle(owner);
            if (handle == scene.chatWindow()) { kind = FocusKind.COMPANION_CHAT; break; }
            if (scene.companionWindows().contains(handle)) { kind = FocusKind.COMPANION_UI; break; }
            owner = User32.INSTANCE.GetWindow(owner, new DWORD(4));
        }
        IntByReference process = new IntByReference();
        if (User32.INSTANCE.GetWindowThreadProcessId(window, process) == 0)
            return new FocusSample(Status.UNAVAILABLE, now, id, 0, 0, FocusKind.UNKNOWN, true);
        return new FocusSample(Status.OBSERVED, now, id, Integer.toUnsignedLong(process.getValue()),
                creationTime(process.getValue()), kind, fullscreen(window) || DesktopAwarenessNative.focusMode());
    }

    private static long creationTime(int pid) {
        HANDLE process = Kernel32.INSTANCE.OpenProcess(0x1000, false, pid);
        if (process == null || Pointer.nativeValue(process.getPointer()) == 0) return 0;
        try {
            var created = new WinBase.FILETIME();
            if (!Kernel32.INSTANCE.GetProcessTimes(process, created, new WinBase.FILETIME(), new WinBase.FILETIME(), new WinBase.FILETIME())) return 0;
            return (Integer.toUnsignedLong(created.dwHighDateTime) << 32) | Integer.toUnsignedLong(created.dwLowDateTime);
        } finally { Kernel32.INSTANCE.CloseHandle(process); }
    }

    private static boolean fullscreen(HWND window) {
        RECT bounds = new RECT();
        var info = new WinUser.MONITORINFO();
        if (!User32.INSTANCE.GetWindowRect(window, bounds)
                || !User32.INSTANCE.GetMonitorInfo(User32.INSTANCE.MonitorFromWindow(window, WinUser.MONITOR_DEFAULTTONEAREST), info).booleanValue()) return true;
        return bounds.left <= info.rcMonitor.left && bounds.top <= info.rcMonitor.top
                && bounds.right >= info.rcMonitor.right && bounds.bottom >= info.rcMonitor.bottom;
    }
}
