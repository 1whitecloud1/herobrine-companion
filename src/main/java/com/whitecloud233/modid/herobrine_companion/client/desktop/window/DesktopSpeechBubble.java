package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopMotion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopLabels;
import java.util.function.Consumer;

/**
 * Neo-Constructivist layered Win32 speech callout attached to desktop Herobrine.
 */
final class DesktopSpeechBubble implements AutoCloseable {
    private static final int WM_PAINT = 0x000F;
    private static final int WM_ERASEBKGND = 0x0014;

    private final NativeWindowClass windowClass;
    private final DesktopWin32Theme.Palette palette;
    private DesktopWin32Theme.Fonts fonts;
    private int fontDpi;
    private final HWND window;
    private String message = "";
    private boolean streaming;
    private boolean glitch;
    private boolean urgent;
    private long shownAtNanos;
    private int lastGlitchStep = Integer.MAX_VALUE;
    private boolean pointerOnTop;
    private int anchorOffsetX = 140;
    private long expiresAt;
    private boolean visible;
    private final DesktopLabels.DialogueButtons labels;
    private final Consumer<String> command;
    private boolean controls;

    DesktopSpeechBubble(HWND owner) {
        this(owner, DesktopLabels.DialogueButtons.DEFAULT, null);
    }

    DesktopSpeechBubble(HWND owner, DesktopLabels.DialogueButtons labels, Consumer<String> command) {
        this.labels = labels;
        this.command = command;
        windowClass = new NativeWindowClass(this::procedure);
        palette = new DesktopWin32Theme.Palette();
        HWND created = null;
        try {
            created = User32.INSTANCE.CreateWindowEx(
                    WinUser.WS_EX_LAYERED | 0x08000000 | 0x80,
                    windowClass.name(), "", WinUser.WS_POPUP,
                    0, 0, 280, 86, owner, null, windowClass.instance(), null);
            if (created == null) {
                throw new IllegalStateException("Cannot create desktop speech bubble");
            }
            if (!User32.INSTANCE.SetLayeredWindowAttributes(created, 0, (byte) 244, 2)) {
                throw new IllegalStateException("Cannot set desktop speech bubble opacity");
            }
            window = created;
            fontDpi = DesktopDpiContext.dpi(window);
            fonts = new DesktopWin32Theme.Fonts(fontDpi);
            DesktopWin32Theme.applyDarkWindowChrome(window, true);
        } catch (RuntimeException | LinkageError error) {
            if (created != null) User32.INSTANCE.DestroyWindow(created);
            closeResources();
            throw error;
        }
    }

    void show(String text, boolean finished) {
        show(text, finished, false, false);
    }

    void show(String text, boolean finished, boolean glitch, boolean urgent) {
        controls = false;
        String clean = text.replace('\r', ' ').replace('\n', ' ').trim();
        if (clean.isEmpty()) return;
        if (clean.codePointCount(0, clean.length()) > 110) {
            clean = clean.substring(0, clean.offsetByCodePoints(0, 110)) + "…";
        }
        message = clean;
        streaming = !finished;
        this.glitch = glitch;
        this.urgent = urgent;
        long now = System.nanoTime();
        shownAtNanos = now;
        lastGlitchStep = glitch ? -1 : Integer.MAX_VALUE;
        DesktopUser32.INSTANCE.SetWindowText(window, clean);
        expiresAt = now + (finished ? 8_000_000_000L : 20_000_000_000L);
        visible = true;
        DesktopUser32.INSTANCE.InvalidateRect(window, null, false);
    }

    void showDialogue(String text) {
        show(text, true);
        controls = command != null;
    }

    boolean visible() { return visible; }
    String displayedText() { return visible && User32.INSTANCE.IsWindowVisible(window) ? message : ""; }

    void hide() {
        if (visible) User32.INSTANCE.ShowWindow(window, WinUser.SW_HIDE);
        visible = false;
    }

    void tick(long now) {
        if (!visible || !glitch) return;
        long elapsed = now - shownAtNanos;
        if (DesktopBubbleGlitch.isActive(elapsed)) {
            int step = (int) (elapsed / DesktopBubbleGlitch.STEP_NANOS);
            if (step != lastGlitchStep) {
                lastGlitchStep = step;
                DesktopUser32.INSTANCE.InvalidateRect(window, null, false);
            }
        } else if (lastGlitchStep != Integer.MAX_VALUE) {
            lastGlitchStep = Integer.MAX_VALUE;
            DesktopUser32.INSTANCE.InvalidateRect(window, null, false);
        }
    }

    void place(int x, int y, int petSize, boolean topmost, DesktopMotion.Area area) {
        if (!visible) return;
        if (System.nanoTime() >= expiresAt) {
            User32.INSTANCE.ShowWindow(window, WinUser.SW_HIDE);
            visible = false;
            return;
        }
        int dpi = DesktopDpiContext.dpi(window);
        ensureFonts(dpi);

        int areaW = Math.max(120, area.right() - area.left());
        int areaH = Math.max(80, area.bottom() - area.top());
        int maxWidth = Math.min(areaW, DesktopWin32Theme.scale(308, dpi));
        int minWidth = Math.min(maxWidth, DesktopWin32Theme.scale(196, dpi));
        int headerH = DesktopWin32Theme.scale(22, dpi);
        int padX = DesktopWin32Theme.scale(10, dpi);
        int padY = DesktopWin32Theme.scale(8, dpi);
        int pylonW = DesktopWin32Theme.scale(4, dpi);
        int textMaxW = Math.max(60, maxWidth - padX * 2 - pylonW);

        RECT measured = measureMessage(textMaxW);
        int textW = Math.max(0, measured.right - measured.left);
        int textH = Math.max(DesktopWin32Theme.scale(18, dpi), measured.bottom - measured.top);

        int width = Math.max(minWidth, Math.min(maxWidth, textW + padX * 2 + pylonW + 4));
        int height = Math.min(areaH, Math.max(DesktopWin32Theme.scale(62, dpi), headerH + padY * 2 + textH + footerHeight()));

        int left = Math.max(area.left(), Math.min(area.right() - width, x + (petSize - width) / 2));
        int preferredTop = y + petSize / 8 - height;
        int belowTop = y + petSize + DesktopWin32Theme.scale(4, dpi);
        int top;
        if (preferredTop < area.top() && belowTop + height <= area.bottom()) {
            top = belowTop;
            pointerOnTop = true;
        } else {
            top = Math.max(area.top(), Math.min(area.bottom() - height, preferredTop));
            pointerOnTop = false;
        }
        int petCenterX = x + petSize / 2;
        anchorOffsetX = Math.max(16, Math.min(width - 16, petCenterX - left));

        User32.INSTANCE.SetWindowPos(window, new HWND(Pointer.createConstant(topmost ? -1 : -2)),
                left, top, width, height, WinUser.SWP_NOACTIVATE | WinUser.SWP_SHOWWINDOW);
        DesktopUser32.INSTANCE.InvalidateRect(window, null, false);
    }

    private void ensureFonts(int dpi) {
        if (dpi == fontDpi && fonts != null) return;
        if (fonts != null) fonts.close();
        fontDpi = dpi;
        fonts = new DesktopWin32Theme.Fonts(dpi);
    }

    private RECT measureMessage(int maxWidth) {
        HDC hdc = User32.INSTANCE.GetDC(window);
        if (hdc == null) return new RECT();
        try {
            return DesktopWin32Theme.measureText(hdc, message, fonts.body, maxWidth);
        } finally {
            User32.INSTANCE.ReleaseDC(window, hdc);
        }
    }

    private LRESULT procedure(HWND hwnd, int message, WPARAM wParam, LPARAM lParam) {
        if (message == 0x0021) return new LRESULT(3); // MA_NOACTIVATE, including footer clicks.
        if (message == 0x0084) { // Only the footer receives input; the rest remains click-through.
            RECT bounds = new RECT();
            User32.INSTANCE.GetWindowRect(hwnd, bounds);
            int x = (short) (lParam.longValue() & 0xffff) - bounds.left;
            int y = (short) ((lParam.longValue() >>> 16) & 0xffff) - bounds.top;
            return new LRESULT(buttonAt(hwnd, x, y) >= 0 ? 1 : -1);
        }
        if (message == 0x0202) {
            int index = buttonAt(hwnd, (short) (lParam.longValue() & 0xffff), (short) ((lParam.longValue() >>> 16) & 0xffff));
            if (index >= 0) {
                hide();
                command.accept(switch (index) { case 0 -> "chat with me"; case 1 -> "another topic"; default -> "pause auto chat"; });
            }
            return new LRESULT(0);
        }
        if (message == WM_ERASEBKGND) {
            return new LRESULT(1);
        }
        if (message == WM_PAINT) {
            paint(hwnd);
            return new LRESULT(0);
        }
        return User32.INSTANCE.DefWindowProc(hwnd, message, wParam, lParam);
    }

    private int footerHeight() { return controls ? DesktopWin32Theme.scale(26, fontDpi > 0 ? fontDpi : 96) : 0; }
    private int buttonAt(HWND hwnd, int x, int y) {
        if (!visible || !controls || command == null) return -1;
        RECT bounds = new RECT();
        if (!User32.INSTANCE.GetClientRect(hwnd, bounds) || x < 0 || x >= bounds.right
                || y < bounds.bottom - footerHeight() || y >= bounds.bottom) return -1;
        return Math.min(2, x * 3 / Math.max(1, bounds.right));
    }

    private void paint(HWND hwnd) {
        DesktopWin32Theme.PAINTSTRUCT ps = new DesktopWin32Theme.PAINTSTRUCT();
        HDC screen = DesktopUser32.INSTANCE.BeginPaint(hwnd, ps);
        if (screen == null) return;
        try {
            RECT client = new RECT();
            if (!User32.INSTANCE.GetClientRect(hwnd, client) || fonts == null) return;
            int w = Math.max(1, client.right - client.left);
            int h = Math.max(1, client.bottom - client.top);

            HDC memDc = GDI32.INSTANCE.CreateCompatibleDC(screen);
            HBITMAP buffer = GDI32.INSTANCE.CreateCompatibleBitmap(screen, w, h);
            HANDLE prevBitmap = buffer != null ? GDI32.INSTANCE.SelectObject(memDc, buffer) : null;
            try {
                drawBubble(memDc, w, h);
                GDI32.INSTANCE.BitBlt(screen, 0, 0, w, h, memDc, 0, 0, 0x00CC0020);
            } finally {
                if (prevBitmap != null) GDI32.INSTANCE.SelectObject(memDc, prevBitmap);
                if (buffer != null) GDI32.INSTANCE.DeleteObject(buffer);
                if (memDc != null) GDI32.INSTANCE.DeleteDC(memDc);
            }
        } finally {
            DesktopUser32.INSTANCE.EndPaint(hwnd, ps);
        }
    }

    private void drawBubble(HDC hdc, int w, int h) {
        int dpi = fontDpi > 0 ? fontDpi : 96;
        int headerH = DesktopWin32Theme.scale(22, dpi);
        int padX = DesktopWin32Theme.scale(10, dpi);
        int padY = DesktopWin32Theme.scale(8, dpi);
        int pylonW = DesktopWin32Theme.scale(3, dpi);

        // Background + header band
        DesktopWin32Theme.fillRect(hdc, 0, 0, w, h, palette.bgMain);
        DesktopWin32Theme.fillRect(hdc, 0, 0, w, headerH, palette.bgSide);
        DesktopWin32Theme.fillRect(hdc, 0, headerH - 1, w, headerH, palette.border);

        // Sharp Neo-Constructivist outer border & left pylon
        DesktopWin32Theme.outlineRect(hdc, 0, 0, w, h, palette.brightBorder);
        DesktopWin32Theme.fillRect(hdc, 1, 1, 1 + pylonW, h - 1, urgent ? palette.warn : palette.accent);

        // Stepped telemetry anchor tick aligned toward Herobrine
        int notchW = DesktopWin32Theme.scale(14, dpi);
        int notchLeft = Math.max(6, Math.min(w - notchW - 6, anchorOffsetX - notchW / 2));
        if (pointerOnTop) {
            DesktopWin32Theme.fillRect(hdc, notchLeft, 0, notchLeft + notchW, 3, palette.label);
        } else {
            DesktopWin32Theme.fillRect(hdc, notchLeft, h - 3, notchLeft + notchW, h, palette.label);
        }

        // Header status dot + speaker label
        int dotSize = Math.max(4, DesktopWin32Theme.scale(4, dpi));
        int dotX = 1 + pylonW + 6;
        int dotY = (headerH - dotSize) / 2;
        DesktopWin32Theme.fillRect(hdc, dotX, dotY, dotX + dotSize, dotY + dotSize,
                urgent ? palette.warn : (streaming ? palette.caution : palette.good));

        int labelLeft = dotX + dotSize + 5;
        DesktopWin32Theme.drawText(hdc, "HEROBRINE //", fonts.badge, DesktopWin32Theme.LABEL,
                labelLeft, 0, w - 48, headerH,
                DesktopWin32Theme.DT_LEFT | DesktopWin32Theme.DT_VCENTER | DesktopWin32Theme.DT_SINGLELINE);
        String badgeText = urgent ? "ALT" : (streaming ? "..." : "MSG");
        int badgeColor = urgent ? DesktopWin32Theme.WARN : (streaming ? DesktopWin32Theme.CAUTION : DesktopWin32Theme.GOOD);
        DesktopWin32Theme.drawText(hdc, badgeText, fonts.badge, badgeColor,
                w - 52, 0, w - 8, headerH,
                DesktopWin32Theme.DT_RIGHT | DesktopWin32Theme.DT_VCENTER | DesktopWin32Theme.DT_SINGLELINE);

        // Message body
        String rendered = glitch ? DesktopBubbleGlitch.apply(message, System.nanoTime() - shownAtNanos) : message;
        DesktopWin32Theme.drawText(hdc, rendered, fonts.body, DesktopWin32Theme.TEXT,
                1 + pylonW + padX, headerH + padY, w - padX, h - padY - footerHeight(),
                DesktopWin32Theme.DT_LEFT | DesktopWin32Theme.DT_WORDBREAK);
        if (controls) {
            int top = h - footerHeight();
            DesktopWin32Theme.fillRect(hdc, 1, top, w - 1, top + 1, palette.border);
            String[] captions = { labels.chat(), labels.more(), labels.quiet() };
            for (int i = 0; i < captions.length; i++) {
                int left = i * w / 3, right = (i + 1) * w / 3;
                if (i > 0) DesktopWin32Theme.fillRect(hdc, left, top, left + 1, h - 1, palette.border);
                DesktopWin32Theme.drawText(hdc, captions[i], fonts.badge, DesktopWin32Theme.LABEL, left + 3, top, right - 3, h - 2,
                        DesktopWin32Theme.DT_CENTER | DesktopWin32Theme.DT_VCENTER | DesktopWin32Theme.DT_SINGLELINE);
            }
        }
    }

    long handle() { return DesktopSceneSource.handle(window); }

    private void closeResources() {
        if (fonts != null) {
            fonts.close();
            fonts = null;
        }
        palette.close();
        windowClass.close();
    }

    @Override
    public void close() {
        User32.INSTANCE.DestroyWindow(window);
        closeResources();
    }
}
