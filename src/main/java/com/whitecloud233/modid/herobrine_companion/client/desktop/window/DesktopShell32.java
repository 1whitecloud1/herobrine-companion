package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Native;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.WinDef.HICON;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

interface DesktopShell32 extends StdCallLibrary {
    DesktopShell32 INSTANCE = Native.load("shell32", DesktopShell32.class, W32APIOptions.UNICODE_OPTIONS);
    int NIM_ADD = 0, NIM_MODIFY = 1, NIM_DELETE = 2;
    int NIF_MESSAGE = 1, NIF_ICON = 2, NIF_TIP = 4;

    boolean Shell_NotifyIconW(int message, NOTIFYICONDATA data);

    @Structure.FieldOrder({"cbSize", "hWnd", "uID", "uFlags", "uCallbackMessage", "hIcon", "szTip",
            "dwState", "dwStateMask", "szInfo", "uVersion", "szInfoTitle", "dwInfoFlags", "guidItem", "hBalloonIcon"})
    class NOTIFYICONDATA extends Structure {
        public int cbSize;
        public HWND hWnd;
        public int uID, uFlags, uCallbackMessage;
        public HICON hIcon;
        public char[] szTip = new char[128];
        public int dwState, dwStateMask;
        public char[] szInfo = new char[256];
        public int uVersion;
        public char[] szInfoTitle = new char[64];
        public int dwInfoFlags;
        public byte[] guidItem = new byte[16];
        public HICON hBalloonIcon;

        public NOTIFYICONDATA() { cbSize = size(); }
    }
}
