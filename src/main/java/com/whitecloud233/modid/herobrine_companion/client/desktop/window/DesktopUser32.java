package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinUser.MSG;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

interface DesktopUser32 extends StdCallLibrary {
    DesktopUser32 INSTANCE = Native.load("user32", DesktopUser32.class, W32APIOptions.UNICODE_OPTIONS);

    boolean SetWindowText(HWND window, String text);
    LRESULT SendMessage(HWND window, int message, WPARAM wParam, String text);
    boolean EnableWindow(HWND window, boolean enabled);
    HWND GetDlgItem(HWND window, int identifier);
    HCURSOR LoadCursor(HINSTANCE instance, Pointer name);
    HWND SetCapture(HWND window);
    boolean ReleaseCapture();
    HMENU CreatePopupMenu();
    boolean AppendMenu(HMENU menu, int flags, ULONG_PTR identifier, String text);
    int TrackPopupMenuEx(HMENU menu, int flags, int x, int y, HWND window, Pointer parameters);
    boolean DestroyMenu(HMENU menu);
    boolean IsDialogMessage(HWND window, MSG message);
    Pointer SetThreadDpiAwarenessContext(Pointer context);
    int GetDpiForWindow(HWND window);
    boolean ClientToScreen(HWND window, POINT point);
    boolean IsIconic(HWND window);
    boolean IsZoomed(HWND window);
    HWND GetTopWindow(HWND parent);
    HWND GetShellWindow();
    HDC BeginPaint(HWND window, DesktopWin32Theme.PAINTSTRUCT paint);
    boolean EndPaint(HWND window, DesktopWin32Theme.PAINTSTRUCT paint);
    int FillRect(HDC hdc, RECT rect, HBRUSH brush);
    int FrameRect(HDC hdc, RECT rect, HBRUSH brush);
    int DrawText(HDC hdc, String text, int count, RECT rect, int format);
    boolean SetMenuInfo(HMENU menu, DesktopWin32Theme.MENUINFO info);
    HWND GetFocus();
    short GetKeyState(int vKey);
    short GetAsyncKeyState(int vKey);
    HICON CreateIconIndirect(com.sun.jna.platform.win32.WinGDI.ICONINFO info);
    boolean SetCursorPos(int x, int y);
    boolean TrackMouseEvent(DesktopWin32Theme.TRACKMOUSEEVENT event);
    boolean InvalidateRect(HWND window, RECT rect, boolean erase);
}
