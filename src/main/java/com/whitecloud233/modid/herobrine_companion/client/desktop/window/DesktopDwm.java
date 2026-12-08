package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.win32.StdCallLibrary;

interface DesktopDwm extends StdCallLibrary {
    DesktopDwm INSTANCE = Native.load("dwmapi", DesktopDwm.class);
    int DwmGetWindowAttribute(HWND window, int attribute, Memory value, int bytes);
    int DwmSetWindowAttribute(HWND window, int attribute, Memory value, int bytes);
}
