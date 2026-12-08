package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HBITMAP;
import com.sun.jna.platform.win32.WinDef.HICON;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinGDI;
import com.sun.jna.ptr.PointerByReference;
import java.util.Arrays;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.window.DesktopShell32.*;

/** Owns one shell registration and icon on the HWND's message thread. */
final class DesktopTrayIcon implements AutoCloseable {
    static final int CALLBACK = 0x8001;
    private final int taskbarCreated = User32.INSTANCE.RegisterWindowMessage("TaskbarCreated");
    private final NOTIFYICONDATA data = new NOTIFYICONDATA();
    private boolean registered;

    DesktopTrayIcon(HWND window, String tooltip) {
        data.hWnd = window;
        data.uID = 1;
        data.uCallbackMessage = CALLBACK;
        updateTooltip(tooltip);
        data.hIcon = createIcon();
        try { add(); }
        catch (RuntimeException | LinkageError error) { close(); throw error; }
    }

    private void add() {
        data.uFlags = NIF_ICON | NIF_MESSAGE | NIF_TIP;
        registered = data.hIcon != null && DesktopShell32.INSTANCE.Shell_NotifyIconW(NIM_ADD, data);
    }

    boolean registered() { return registered; }

    boolean handleShellRestart(int message) {
        if (taskbarCreated == 0 || message != taskbarCreated || data.hWnd == null) return false;
        if (registered) DesktopShell32.INSTANCE.Shell_NotifyIconW(NIM_DELETE, data);
        add();
        return true;
    }

    void updateTooltip(String tooltip) {
        Arrays.fill(data.szTip, (char) 0);
        tooltip.getChars(0, Math.min(tooltip.length(), data.szTip.length - 1), data.szTip, 0);
        if (registered) {
            data.uFlags = NIF_TIP;
            DesktopShell32.INSTANCE.Shell_NotifyIconW(NIM_MODIFY, data);
        }
    }

    private static HICON createIcon() {
        final int size = 16;
        var info = new WinGDI.BITMAPINFO();
        info.bmiHeader.biWidth = size;
        info.bmiHeader.biHeight = -size;
        info.bmiHeader.biPlanes = 1;
        info.bmiHeader.biBitCount = 32;
        var pixels = new PointerByReference();
        HBITMAP color = GDI32.INSTANCE.CreateDIBSection(null, info, WinGDI.DIB_RGB_COLORS, pixels, null, 0);
        HBITMAP mask = null;
        try {
            if (color == null || pixels.getValue() == null) return null;
            int[] argb = new int[size * size];
            for (int y = 0; y < size; y++) for (int x = 0; x < size; x++) {
                boolean border = x == 0 || x == 15 || y == 0 || y == 15;
                boolean eye = (y == 7 || y == 8) && (x >= 3 && x <= 6 || x >= 9 && x <= 12);
                argb[y * size + x] = eye ? 0xFFFFFFFF : border ? 0xFF3248D9 : 0xFF13152E;
            }
            pixels.getValue().write(0, argb, 0, argb.length);
            mask = DesktopGdi32.INSTANCE.CreateBitmap(size, size, 1, 1, new byte[32]);
            if (mask == null) return null;
            var icon = new WinGDI.ICONINFO();
            icon.fIcon = true;
            icon.hbmColor = color;
            icon.hbmMask = mask;
            return DesktopUser32.INSTANCE.CreateIconIndirect(icon);
        } finally {
            if (mask != null) GDI32.INSTANCE.DeleteObject(mask);
            if (color != null) GDI32.INSTANCE.DeleteObject(color);
        }
    }

    @Override public void close() {
        try {
            if (registered) DesktopShell32.INSTANCE.Shell_NotifyIconW(NIM_DELETE, data);
        } finally {
            registered = false;
            if (data.hIcon != null) User32.INSTANCE.DestroyIcon(data.hIcon);
            data.hIcon = null;
            data.hWnd = null;
        }
    }
}
