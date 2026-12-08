package com.whitecloud233.modid.herobrine_companion.client.companion.access;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinGDI;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.ptr.PointerByReference;
import com.sun.jna.win32.StdCallLibrary;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

public final class DesktopRegionCapture {
    public record Preview(int width, int height, int[] argb, byte[] png, long permissionRevision) { }
    interface DpiApi extends StdCallLibrary {
        DpiApi INSTANCE = Native.load("user32", DpiApi.class);
        Pointer SetThreadDpiAwarenessContext(Pointer value);
    }

    private DesktopRegionCapture() { }

    public static Preview capture(ExternalAccessPolicy policy) throws IOException {
        var snapshot = policy.snapshot();
        var region = snapshot.captureRegion();
        if (region == null) throw new IOException("No screen region was approved");
        if (!System.getProperty("os.name", "").startsWith("Windows")) throw new IOException("Screen capture requires Windows");
        Pointer previous = null;
        HDC screen = null;
        HDC memory = null;
        HBITMAP bitmap = null;
        HANDLE old = null;
        try {
            previous = DpiApi.INSTANCE.SetThreadDpiAwarenessContext(Pointer.createConstant(-4));
            int left = User32.INSTANCE.GetSystemMetrics(76), top = User32.INSTANCE.GetSystemMetrics(77);
            int width = User32.INSTANCE.GetSystemMetrics(78), height = User32.INSTANCE.GetSystemMetrics(79);
            if (region.x() < left || region.y() < top || (long) region.x() + region.width() > (long) left + width
                    || (long) region.y() + region.height() > (long) top + height) throw new IOException("Region lies outside current displays");
            screen = User32.INSTANCE.GetDC(null);
            memory = GDI32.INSTANCE.CreateCompatibleDC(screen);
            if (screen == null || memory == null) throw new IOException("Cannot access screen device context");
            WinGDI.BITMAPINFO info = new WinGDI.BITMAPINFO();
            info.bmiHeader.biWidth = region.width(); info.bmiHeader.biHeight = -region.height();
            info.bmiHeader.biPlanes = 1; info.bmiHeader.biBitCount = 32; info.bmiHeader.biCompression = WinGDI.BI_RGB;
            PointerByReference pointer = new PointerByReference();
            bitmap = GDI32.INSTANCE.CreateDIBSection(screen, info, WinGDI.DIB_RGB_COLORS, pointer, null, 0);
            if (bitmap == null || pointer.getValue() == null) throw new IOException("Cannot allocate capture bitmap");
            old = GDI32.INSTANCE.SelectObject(memory, bitmap);
            if (old == null || Pointer.nativeValue(old.getPointer()) == -1) throw new IOException("Cannot select capture bitmap");
            if (!policy.current(snapshot.revision())) throw new IOException("Capture permission revoked");
            if (!GDI32.INSTANCE.BitBlt(memory, 0, 0, region.width(), region.height(), screen, region.x(), region.y(), 0x00CC0020 | 0x40000000))
                throw new IOException("The selected region cannot be captured");
            int[] pixels = pointer.getValue().getIntArray(0, region.width() * region.height());
            if (!policy.current(snapshot.revision())) throw new IOException("Capture permission revoked");
            return encode(pixels, region.width(), region.height(), snapshot.revision());
        } catch (LinkageError error) { throw new IOException("Windows capture API unavailable", error); }
        finally {
            if (memory != null && old != null && Pointer.nativeValue(old.getPointer()) != -1) GDI32.INSTANCE.SelectObject(memory, old);
            if (bitmap != null) GDI32.INSTANCE.DeleteObject(bitmap);
            if (memory != null) GDI32.INSTANCE.DeleteDC(memory);
            if (screen != null) User32.INSTANCE.ReleaseDC(null, screen);
            if (previous != null) DpiApi.INSTANCE.SetThreadDpiAwarenessContext(previous);
        }
    }

    public static Preview encode(int[] source, int width, int height, long revision) throws IOException {
        if (width <= 0 || height <= 0 || (long) width * height > 20_000_000 || source.length != width * height)
            throw new IOException("Invalid captured pixels");
        double scale = Math.min(1.0, 1280.0 / Math.max(width, height));
        int w = Math.max(1, (int) (width * scale)), h = Math.max(1, (int) (height * scale));
        int[] output = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) output[y * w + x] =
                source[Math.min(height - 1, (int) (y / scale)) * width + Math.min(width - 1, (int) (x / scale))] | 0xFF000000;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, w, h, output, 0, w);
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", encoded) || encoded.size() > 3_000_000) throw new IOException("Capture is too large to share");
        return new Preview(w, h, output, encoded.toByteArray(), revision);
    }
}
