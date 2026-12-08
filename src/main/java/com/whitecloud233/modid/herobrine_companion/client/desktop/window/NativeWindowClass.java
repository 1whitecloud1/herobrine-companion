package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HINSTANCE;
import com.sun.jna.platform.win32.WinUser;

import java.util.UUID;

final class NativeWindowClass implements AutoCloseable {
    private final String name = "HerobrineDesktop_" + UUID.randomUUID();
    private final HINSTANCE instance = Kernel32.INSTANCE.GetModuleHandle(null);
    private final WinUser.WindowProc procedure;
    private boolean registered;

    NativeWindowClass(WinUser.WindowProc procedure) {
        this.procedure = procedure;
        WinUser.WNDCLASSEX definition = new WinUser.WNDCLASSEX();
        definition.hInstance = instance;
        definition.lpszClassName = name;
        definition.lpfnWndProc = this.procedure;
        definition.hbrBackground = new com.sun.jna.platform.win32.WinDef.HBRUSH(com.sun.jna.Pointer.createConstant(6));
        definition.hCursor = DesktopUser32.INSTANCE.LoadCursor(null, com.sun.jna.Pointer.createConstant(WinUser.IDC_ARROW));
        if (User32.INSTANCE.RegisterClassEx(definition).intValue() == 0)
            throw new IllegalStateException("RegisterClassEx failed: " + Kernel32.INSTANCE.GetLastError());
        registered = true;
    }

    String name() { return name; }
    HINSTANCE instance() { return instance; }

    @Override
    public void close() {
        if (registered) {
            User32.INSTANCE.UnregisterClass(name, instance);
            registered = false;
        }
    }
}
