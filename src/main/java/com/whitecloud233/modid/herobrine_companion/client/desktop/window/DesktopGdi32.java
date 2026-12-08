package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Native;
import com.sun.jna.platform.win32.WinDef.HBRUSH;
import com.sun.jna.platform.win32.WinDef.HDC;
import com.sun.jna.platform.win32.WinDef.HFONT;
import com.sun.jna.platform.win32.WinDef.HPEN;
import com.sun.jna.platform.win32.WinDef.POINT;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;

interface DesktopGdi32 extends StdCallLibrary {
    DesktopGdi32 INSTANCE = Native.load("gdi32", DesktopGdi32.class, W32APIOptions.UNICODE_OPTIONS);

    com.sun.jna.platform.win32.WinDef.HBITMAP CreateBitmap(int width, int height, int planes, int bitsPerPixel, byte[] pixels);
    HBRUSH CreateSolidBrush(int color);
    HPEN CreatePen(int style, int width, int color);
    HFONT CreateFont(int height, int width, int escapement, int orientation, int weight,
                     int italic, int underline, int strikeOut, int charSet,
                     int outPrecision, int clipPrecision, int quality, int pitchAndFamily, String faceName);
    int SetTextColor(HDC hdc, int color);
    int SetBkColor(HDC hdc, int color);
    int SetBkMode(HDC hdc, int mode);
    boolean MoveToEx(HDC hdc, int x, int y, POINT point);
    boolean LineTo(HDC hdc, int x, int y);
}
