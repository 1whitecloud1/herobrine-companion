package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

interface DesktopUxTheme extends StdCallLibrary {
    DesktopUxTheme INSTANCE = load();

    int SetWindowTheme(HWND hwnd, String subAppName, String subIdList);

    private static DesktopUxTheme load() {
        try {
            return Native.load("uxtheme", DesktopUxTheme.class, W32APIOptions.UNICODE_OPTIONS);
        } catch (LinkageError unavailable) {
            return null;
        }
    }

    static void applyDarkScrollbar(HWND hwnd) {
        if (INSTANCE == null || hwnd == null) return;
        try {
            INSTANCE.SetWindowTheme(hwnd, "DarkMode_Explorer", null);
        } catch (RuntimeException | LinkageError ignored) { }
    }
}
