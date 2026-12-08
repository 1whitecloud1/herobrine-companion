package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinGDI;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.ptr.PointerByReference;

final class LayeredFramePresenter implements AutoCloseable {
    private final int size;
    private HDC memoryDc;
    private HBITMAP bitmap;
    private HANDLE previous;
    private Pointer pixels;
    private boolean hasFrame;

    LayeredFramePresenter(int size) {
        this.size = size;
        HDC screen = User32.INSTANCE.GetDC(null);
        try {
            memoryDc = GDI32.INSTANCE.CreateCompatibleDC(screen);
            if (memoryDc == null) throw failure("CreateCompatibleDC");
            WinGDI.BITMAPINFO info = new WinGDI.BITMAPINFO();
            info.bmiHeader.biWidth = size;
            info.bmiHeader.biHeight = -size;
            info.bmiHeader.biPlanes = 1;
            info.bmiHeader.biBitCount = 32;
            info.bmiHeader.biCompression = WinGDI.BI_RGB;
            PointerByReference address = new PointerByReference();
            bitmap = GDI32.INSTANCE.CreateDIBSection(screen, info, WinGDI.DIB_RGB_COLORS, address, null, 0);
            if (bitmap == null || address.getValue() == null) throw failure("CreateDIBSection");
            pixels = address.getValue();
            previous = GDI32.INSTANCE.SelectObject(memoryDc, bitmap);
            if (previous == null || Pointer.nativeValue(previous.getPointer()) == -1) throw failure("SelectObject");
        } catch (RuntimeException | LinkageError error) {
            close();
            throw error;
        } finally {
            if (screen != null) User32.INSTANCE.ReleaseDC(null, screen);
        }
    }

    void copy(int[] frame) {
        if (frame.length != size * size) throw new IllegalArgumentException("Wrong desktop frame size");
        pixels.write(0, frame, 0, frame.length);
        hasFrame = true;
    }

    boolean hasFrame() { return hasFrame; }

    void present(HWND window, int x, int y) {
        if (!hasFrame) return;
        WinUser.BLENDFUNCTION blend = new WinUser.BLENDFUNCTION();
        blend.BlendOp = WinUser.AC_SRC_OVER;
        blend.SourceConstantAlpha = (byte) 255;
        blend.AlphaFormat = WinUser.AC_SRC_ALPHA;
        if (!User32.INSTANCE.UpdateLayeredWindow(window, null, new POINT(x, y),
                new WinUser.SIZE(size, size), memoryDc, new POINT(0, 0), 0, blend, WinUser.ULW_ALPHA))
            throw failure("UpdateLayeredWindow");
    }

    @Override
    public void close() {
        if (memoryDc != null && previous != null && Pointer.nativeValue(previous.getPointer()) != -1)
            GDI32.INSTANCE.SelectObject(memoryDc, previous);
        previous = null;
        if (bitmap != null) GDI32.INSTANCE.DeleteObject(bitmap);
        bitmap = null;
        if (memoryDc != null) GDI32.INSTANCE.DeleteDC(memoryDc);
        memoryDc = null;
        pixels = null;
        hasFrame = false;
    }

    private static IllegalStateException failure(String operation) {
        return new IllegalStateException(operation + " failed: " + Kernel32.INSTANCE.GetLastError());
    }
}
