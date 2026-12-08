package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.DWORD;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;

final class DesktopWindowOrder {
    private static final long RECOVERY_NANOS = 1_000_000_000L;
    private static final long RETRY_NANOS = 100_000_000L;
    private Boolean appliedTopmost;
    private DesktopScene.WindowId previousSupport;
    private long lastSupportedAt;
    private long recoveryUntil = Long.MIN_VALUE, nextRecovery = Long.MIN_VALUE;
    private boolean recoverAfterReveal;
    private boolean dwmAvailable = true;

    void update(HWND pet, boolean alwaysOnTop, boolean crossing, DesktopScene.WindowId support) {
        update(pet, alwaysOnTop, crossing, support, true, System.nanoTime());
    }

    void update(HWND pet, boolean alwaysOnTop, boolean crossing, DesktopScene.WindowId support, boolean recoveryAllowed, long now) {
        HWND host = visibleHost(support);
        boolean supportLost = false;
        if (host != null || !recoveryAllowed) {
            previousSupport = recoveryAllowed ? support : null;
            lastSupportedAt = now;
            recoveryUntil = Long.MIN_VALUE;
            recoverAfterReveal = false;
        } else if (previousSupport != null) {
            supportLost = visibleHost(previousSupport) == null;
            // Geometry can drop a platform before the shell finishes hiding/minimizing its HWND.
            if (supportLost || now - lastSupportedAt >= RECOVERY_NANOS) previousSupport = null;
        }
        boolean hostTopmost = host != null && (User32.INSTANCE.GetWindowLong(host, -20) & User32.WS_EX_TOPMOST) != 0;
        boolean topmost = alwaysOnTop || crossing || hostTopmost;
        if (supportLost) {
            recover(now);
        }
        if (topmost && now < recoveryUntil) recoverAfterReveal = true;
        if (recoverAfterReveal && !topmost) {
            recover(now);
            recoverAfterReveal = false;
        }
        int flags = WinUser.SWP_NOMOVE | WinUser.SWP_NOSIZE | WinUser.SWP_NOACTIVATE;
        if (appliedTopmost == null || appliedTopmost != topmost) {
            User32.INSTANCE.SetWindowPos(pet, new HWND(Pointer.createConstant(topmost ? -1 : -2)), 0, 0, 0, 0, flags);
            appliedTopmost = topmost;
        }
        // Minimize animations can change Z-order again after the first repair. Retry briefly,
        // then leave ordinary window ordering alone; this never enables permanent topmost.
        if (!topmost && recoveryAllowed && now < recoveryUntil && now >= nextRecovery) {
            User32.INSTANCE.SetWindowPos(pet, new HWND(Pointer.NULL), 0, 0, 0, 0, flags);
            nextRecovery = now + RETRY_NANOS;
        }
        if (!topmost && host != null) {
            HWND above = User32.INSTANCE.GetWindow(host, new DWORD(3));
            if (DesktopSceneSource.handle(above) == DesktopSceneSource.handle(pet)) return;
            if (above == null || (User32.INSTANCE.GetWindowLong(above, -20) & User32.WS_EX_TOPMOST) != 0)
                above = new HWND(Pointer.NULL);
            User32.INSTANCE.SetWindowPos(pet, above, 0, 0, 0, 0, flags);
        }
    }

    void recover(long now) {
        recoveryUntil = now + RECOVERY_NANOS;
        nextRecovery = now;
    }

    private HWND visibleHost(DesktopScene.WindowId support) {
        if (support == null) return null;
        HWND host = new HWND(Pointer.createConstant(support.handle()));
        com.sun.jna.ptr.IntByReference process = new com.sun.jna.ptr.IntByReference();
        if (!User32.INSTANCE.IsWindow(host) || !User32.INSTANCE.IsWindowVisible(host) || DesktopUser32.INSTANCE.IsIconic(host)
                || User32.INSTANCE.GetWindowThreadProcessId(host, process) == 0 || process.getValue() != support.process()) return null;
        if (dwmAvailable) {
            try (Memory cloaked = new Memory(4)) {
                if (DesktopDwm.INSTANCE.DwmGetWindowAttribute(host, 14, cloaked, 4) == 0 && cloaked.getInt(0) != 0) return null;
            } catch (LinkageError unavailable) { dwmAvailable = false; }
        }
        return host;
    }
}
