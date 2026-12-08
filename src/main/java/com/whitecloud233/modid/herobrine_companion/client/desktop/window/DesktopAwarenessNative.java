package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.WinDef.HMODULE;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

final class DesktopAwarenessNative {
    interface ProcessNames extends StdCallLibrary {
        ProcessNames INSTANCE = Native.load("psapi", ProcessNames.class, W32APIOptions.UNICODE_OPTIONS);
        int GetModuleBaseName(HANDLE process, HMODULE module, char[] name, int length);
    }

    interface Notifications extends StdCallLibrary {
        Notifications INSTANCE = Native.load("shell32", Notifications.class, W32APIOptions.UNICODE_OPTIONS);
        int SHQueryUserNotificationState(IntByReference state);
    }

    private DesktopAwarenessNative() { }

    static boolean focusMode() {
        try {
            IntByReference state = new IntByReference();
            return Notifications.INSTANCE.SHQueryUserNotificationState(state) != 0 || state.getValue() != 5;
        } catch (RuntimeException | LinkageError unavailable) { return true; }
    }
}
