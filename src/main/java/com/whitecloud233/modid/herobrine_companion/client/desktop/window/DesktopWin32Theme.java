package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Memory;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.WinDef.HBRUSH;
import com.sun.jna.platform.win32.WinDef.HDC;
import com.sun.jna.platform.win32.WinDef.HFONT;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.RECT;
import com.sun.jna.platform.win32.WinNT.HANDLE;

/**
 * Neo-Constructivist Win32 visual palette, typography, DWM chrome, and GDI drawing helpers.
 * All color constants use Win32 BGR COLORREF layout (0x00BBGGRR) matching HeroTheme.
 */
final class DesktopWin32Theme {
    // Win32 BGR COLORREF equivalents of HeroTheme
    static final int BG_MAIN = 0x00180B06;       // #060B18 Obsidian primary surface
    static final int BG_SIDE = 0x002B150C;       // #0C152B Navy title / telemetry strip
    static final int BG_SUNKEN = 0x00120703;     // #030712 Recessed well
    static final int BG_BUTTON = 0x0024120A;     // #0A1224 Button fill
    static final int BORDER = 0x00783F23;        // #233F78 Structural framing
    static final int BORDER_BRIGHT = 0x00FF723E; // #3E72FF Electric blue rim
    static final int ACCENT = 0x00FF4814;        // #1448FF Klein-blue active core
    static final int LABEL = 0x00FFD870;         // #70D8FF Cyan telemetry label
    static final int VALUE = 0x00FFAE8A;         // #8AAEFF Cool light blue readout
    static final int TEXT = 0x00F7E6DC;          // #DCE6F7 Primary crisp text
    static final int TEXT_BRIGHT = 0x00FFF6F2;   // #F2F6FF High-contrast highlight
    static final int MUTED = 0x00966B56;         // #566B96 Subdued slate / hint
    static final int HOVER = 0x004A2413;         // #13244A Focused / hover background
    static final int SELECTED = 0x0078371A;      // #1A3778 Active fill
    static final int GOOD = 0x009AE24A;          // #4AE29A Online emerald dot
    static final int CAUTION = 0x004AD8FF;       // #FFD84A Thinking / processing amber
    static final int WARN = 0x005846FF;          // #FF4658 Crimson exit / alert
    static final int DANGER_BG = 0x00181028;     // #281018 Danger button surface
    static final int DANGER_HOVER = 0x0024183E;  // #3E1824 Danger hover surface

    static final int DT_LEFT = 0x0000;
    static final int DT_CENTER = 0x0001;
    static final int DT_RIGHT = 0x0002;
    static final int DT_VCENTER = 0x0004;
    static final int DT_WORDBREAK = 0x0010;
    static final int DT_SINGLELINE = 0x0020;
    static final int DT_NOCLIP = 0x0100;
    static final int DT_CALCRECT = 0x0400;
    static final int DT_NOPREFIX = 0x0800;
    static final int DT_END_ELLIPSIS = 0x8000;

    static final int ODT_MENU = 1;
    static final int ODT_BUTTON = 4;
    static final int ODS_SELECTED = 0x0001;
    static final int ODS_DISABLED = 0x0004;
    static final int ODS_CHECKED = 0x0008;
    static final int ODS_FOCUS = 0x0010;

    static final int TRANSPARENT = 1;
    static final int OPAQUE = 2;

    static final int MIM_BACKGROUND = 0x00000002;
    static final int MIM_APPLYTOSUBMENUS = 0x80000000;
    static final int TME_LEAVE = 0x00000002;
    static final int HOVER_DEFAULT = 0xFFFFFFFF;

    private static final int DWMWA_USE_IMMERSIVE_DARK_MODE = 20;
    private static final int DWMWA_WINDOW_CORNER_PREFERENCE = 33;
    private static final int DWMWA_BORDER_COLOR = 34;
    private static final int DWMWA_CAPTION_COLOR = 35;
    private static final int DWMWA_TEXT_COLOR = 36;
    private static final int DWMWCP_DONOTROUND = 1;

    private DesktopWin32Theme() { }

    static int scale(int px, int dpi) {
        int safeDpi = dpi > 0 ? dpi : 96;
        return Math.max(1, Math.round(px * (safeDpi / 96F)));
    }

    static void applyDarkWindowChrome(HWND window, boolean sharpCorners) {
        if (window == null) return;
        setDwmInt(window, DWMWA_USE_IMMERSIVE_DARK_MODE, 1);
        if (sharpCorners) {
            setDwmInt(window, DWMWA_WINDOW_CORNER_PREFERENCE, DWMWCP_DONOTROUND);
        }
        setDwmInt(window, DWMWA_BORDER_COLOR, BORDER_BRIGHT);
        setDwmInt(window, DWMWA_CAPTION_COLOR, BG_SIDE);
        setDwmInt(window, DWMWA_TEXT_COLOR, TEXT_BRIGHT);
    }

    private static void setDwmInt(HWND window, int attribute, int value) {
        try {
            Memory mem = new Memory(4);
            mem.setInt(0, value);
            DesktopDwm.INSTANCE.DwmSetWindowAttribute(window, attribute, mem, 4);
        } catch (RuntimeException | LinkageError ignored) { }
    }

    static void fillRect(HDC hdc, int left, int top, int right, int bottom, HBRUSH brush) {
        if (hdc == null || brush == null || right <= left || bottom <= top) return;
        RECT rect = rect(left, top, right, bottom);
        DesktopUser32.INSTANCE.FillRect(hdc, rect, brush);
    }

    static void outlineRect(HDC hdc, int left, int top, int right, int bottom, HBRUSH brush) {
        if (hdc == null || brush == null || right <= left || bottom <= top) return;
        RECT rect = rect(left, top, right, bottom);
        DesktopUser32.INSTANCE.FrameRect(hdc, rect, brush);
    }

    static void drawConstructivistHeader(HDC hdc, int width, int headerHeight, HBRUSH bgSide,
                                         HBRUSH border, HBRUSH brightBorder, HBRUSH accent, HBRUSH dotBrush,
                                         HFONT tagFont, HFONT titleFont, String tag, String title,
                                         HFONT badgeFont, String badge, int badgeColor) {
        fillRect(hdc, 0, 0, width, headerHeight, bgSide);
        // Bottom rule + left electric accent line
        fillRect(hdc, 0, headerHeight - 1, width, headerHeight, border);
        fillRect(hdc, 0, 0, Math.min(84, Math.max(40, width / 5)), 1, brightBorder);
        fillRect(hdc, 0, 0, 3, headerHeight, accent);

        int padX = 12;
        if (dotBrush != null) {
            int dotY = (headerHeight - 6) / 2;
            fillRect(hdc, padX, dotY, padX + 6, dotY + 6, dotBrush);
            padX += 12;
        }
        if (tag != null && !tag.isEmpty()) {
            drawText(hdc, tag, tagFont, LABEL, padX, 0, padX + 120, headerHeight, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
            RECT measure = measureText(hdc, tag, tagFont, 200);
            padX += Math.max(0, measure.right - measure.left) + 6;
        }
        int rightReserve = badge != null && !badge.isEmpty() ? 116 : 12;
        if (title != null && !title.isEmpty() && padX < width - rightReserve) {
            drawText(hdc, title, titleFont, TEXT_BRIGHT, padX, 0, width - rightReserve, headerHeight,
                    DT_LEFT | DT_VCENTER | DT_SINGLELINE | DT_END_ELLIPSIS);
        }
        if (badge != null && !badge.isEmpty()) {
            drawText(hdc, badge, badgeFont, badgeColor, width - rightReserve, 0, width - 12, headerHeight,
                    DT_RIGHT | DT_VCENTER | DT_SINGLELINE);
        }
    }

    static void drawButton(HDC hdc, RECT rc, String text, HFONT font, boolean hovered, boolean pressed,
                           boolean focused, boolean disabled, boolean danger, boolean primary, Palette palette) {
        int left = rc.left;
        int top = rc.top;
        int right = rc.right;
        int bottom = rc.bottom;

        HBRUSH fill;
        HBRUSH border;
        HBRUSH pylon;
        int textColor;
        if (disabled) {
            fill = palette.sunken;
            border = palette.border;
            pylon = null;
            textColor = MUTED;
        } else if (danger) {
            fill = pressed || hovered ? palette.dangerHover : palette.dangerBg;
            border = hovered || focused ? palette.warn : palette.border;
            pylon = palette.warn;
            textColor = hovered ? TEXT_BRIGHT : TEXT;
        } else if (primary) {
            fill = pressed ? palette.selected : (hovered ? palette.hover : palette.bgSide);
            border = hovered || focused ? palette.label : palette.brightBorder;
            pylon = palette.accent;
            textColor = TEXT_BRIGHT;
        } else {
            fill = pressed ? palette.selected : (hovered ? palette.hover : palette.button);
            border = hovered || focused ? palette.brightBorder : palette.border;
            pylon = hovered ? palette.label : palette.border;
            textColor = hovered ? TEXT_BRIGHT : TEXT;
        }

        fillRect(hdc, left, top, right, bottom, fill);
        outlineRect(hdc, left, top, right, bottom, border);
        if (pylon != null) {
            fillRect(hdc, left + 1, top + 1, left + 4, bottom - 1, pylon);
        }
        if (!disabled && (hovered || primary)) {
            fillRect(hdc, left + 1, top + 1, Math.min(right - 1, left + 18), top + 2,
                    danger ? palette.warn : palette.label);
        }
        drawText(hdc, text, font, textColor, left + 6, top, right - 4, bottom,
                DT_CENTER | DT_VCENTER | DT_SINGLELINE | DT_END_ELLIPSIS);
    }

    static void drawText(HDC hdc, String text, HFONT font, int color, int left, int top, int right, int bottom, int flags) {
        if (hdc == null || text == null || text.isEmpty()) return;
        HANDLE prevFont = font != null ? GDI32.INSTANCE.SelectObject(hdc, font) : null;
        int prevMode = DesktopGdi32.INSTANCE.SetBkMode(hdc, TRANSPARENT);
        int prevColor = DesktopGdi32.INSTANCE.SetTextColor(hdc, color);
        RECT rect = rect(left, top, right, bottom);
        DesktopUser32.INSTANCE.DrawText(hdc, text, -1, rect, flags | DT_NOPREFIX);
        DesktopGdi32.INSTANCE.SetTextColor(hdc, prevColor);
        if (prevMode != 0) DesktopGdi32.INSTANCE.SetBkMode(hdc, prevMode);
        if (prevFont != null) GDI32.INSTANCE.SelectObject(hdc, prevFont);
    }

    static RECT measureText(HDC hdc, String text, HFONT font, int maxWidth) {
        RECT rect = rect(0, 0, Math.max(16, maxWidth), 0);
        if (hdc == null || text == null || text.isEmpty()) return rect;
        HANDLE prevFont = font != null ? GDI32.INSTANCE.SelectObject(hdc, font) : null;
        DesktopUser32.INSTANCE.DrawText(hdc, text, -1, rect, DT_WORDBREAK | DT_CALCRECT | DT_NOPREFIX);
        if (prevFont != null) GDI32.INSTANCE.SelectObject(hdc, prevFont);
        return rect;
    }

    private static RECT rect(int left, int top, int right, int bottom) {
        RECT rect = new RECT();
        rect.left = left;
        rect.top = top;
        rect.right = right;
        rect.bottom = bottom;
        return rect;
    }

    /**
     * Pre-allocated GDI solid brushes for Neo-Constructivist surfaces; dispose in close().
     */
    static final class Palette implements AutoCloseable {
        final HBRUSH bgMain = brush(BG_MAIN);
        final HBRUSH bgSide = brush(BG_SIDE);
        final HBRUSH sunken = brush(BG_SUNKEN);
        final HBRUSH button = brush(BG_BUTTON);
        final HBRUSH border = brush(BORDER);
        final HBRUSH brightBorder = brush(BORDER_BRIGHT);
        final HBRUSH accent = brush(ACCENT);
        final HBRUSH label = brush(LABEL);
        final HBRUSH hover = brush(HOVER);
        final HBRUSH selected = brush(SELECTED);
        final HBRUSH good = brush(GOOD);
        final HBRUSH caution = brush(CAUTION);
        final HBRUSH warn = brush(WARN);
        final HBRUSH dangerBg = brush(DANGER_BG);
        final HBRUSH dangerHover = brush(DANGER_HOVER);
        final HBRUSH muted = brush(MUTED);

        private static HBRUSH brush(int color) {
            return DesktopGdi32.INSTANCE.CreateSolidBrush(color);
        }

        @Override public void close() {
            delete(bgMain, bgSide, sunken, button, border, brightBorder, accent, label,
                    hover, selected, good, caution, warn, dangerBg, dangerHover, muted);
        }

        private static void delete(HBRUSH... brushes) {
            for (HBRUSH brush : brushes) {
                if (brush != null) GDI32.INSTANCE.DeleteObject(brush);
            }
        }
    }

    /**
     * DPI-scaled ClearType fonts for Neo-Constructivist native windows; dispose in close().
     */
    static final class Fonts implements AutoCloseable {
        final HFONT header;
        final HFONT badge;
        final HFONT body;
        final HFONT small;

        Fonts(int dpi) {
            header = font(scale(15, dpi), 700, "Microsoft YaHei UI");
            badge = font(scale(12, dpi), 700, "Consolas");
            body = font(scale(14, dpi), 400, "Microsoft YaHei UI");
            small = font(scale(12, dpi), 400, "Microsoft YaHei UI");
        }

        private static HFONT font(int heightPx, int weight, String face) {
            return DesktopGdi32.INSTANCE.CreateFont(
                    -Math.max(10, heightPx), 0, 0, 0, weight,
                    0, 0, 0, 1, 0, 0, 5, 0, face);
        }

        @Override public void close() {
            delete(header, badge, body, small);
        }

        private static void delete(HFONT... fonts) {
            for (HFONT font : fonts) {
                if (font != null) GDI32.INSTANCE.DeleteObject(font);
            }
        }
    }

    @Structure.FieldOrder({"hdc", "fErase", "rcPaint", "fRestore", "fIncUpdate", "rgbReserved"})
    public static final class PAINTSTRUCT extends Structure {
        public HDC hdc;
        public boolean fErase;
        public RECT rcPaint = new RECT();
        public boolean fRestore;
        public boolean fIncUpdate;
        public byte[] rgbReserved = new byte[32];
    }

    @Structure.FieldOrder({"cbSize", "fMask", "dwStyle", "cyMax", "hbrBack", "dwContextHelpID", "dwMenuData"})
    public static final class MENUINFO extends Structure {
        public int cbSize = size();
        public int fMask;
        public int dwStyle;
        public int cyMax;
        public HBRUSH hbrBack;
        public int dwContextHelpID;
        public ULONG_PTR dwMenuData = new ULONG_PTR(0);
    }

    @Structure.FieldOrder({"cbSize", "dwFlags", "hwndTrack", "dwHoverTime"})
    public static final class TRACKMOUSEEVENT extends Structure {
        public int cbSize = size();
        public int dwFlags;
        public HWND hwndTrack;
        public int dwHoverTime;
    }

    @Structure.FieldOrder({"CtlType", "CtlID", "itemID", "itemWidth", "itemHeight", "itemData"})
    public static final class MEASUREITEMSTRUCT extends Structure {
        public int CtlType;
        public int CtlID;
        public int itemID;
        public int itemWidth;
        public int itemHeight;
        public ULONG_PTR itemData = new ULONG_PTR(0);

        MEASUREITEMSTRUCT(Pointer pointer) {
            super(pointer);
            read();
        }
    }

    @Structure.FieldOrder({"CtlType", "CtlID", "itemID", "itemAction", "itemState", "hwndItem", "hDC", "rcItem", "itemData"})
    public static final class DRAWITEMSTRUCT extends Structure {
        public int CtlType;
        public int CtlID;
        public int itemID;
        public int itemAction;
        public int itemState;
        public HWND hwndItem;
        public HDC hDC;
        public RECT rcItem = new RECT();
        public ULONG_PTR itemData = new ULONG_PTR(0);

        DRAWITEMSTRUCT(Pointer pointer) {
            super(pointer);
            read();
        }
    }
}
