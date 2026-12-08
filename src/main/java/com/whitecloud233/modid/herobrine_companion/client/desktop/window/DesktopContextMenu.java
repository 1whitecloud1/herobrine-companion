package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.BaseTSD.ULONG_PTR;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Neo-Constructivist owner-drawn styling and GDI resource lifecycle for the pet's Win32 context menu.
 */
final class DesktopContextMenu implements AutoCloseable {
    static final int MF_POPUP = 0x0010;
    static final int MF_OWNERDRAW = 0x0100;
    static final int MF_SEPARATOR = 0x0800;
    static final int MF_DISABLED = 0x0002;
    static final int MF_CHECKED = 0x0008;

    private final DesktopWin32Theme.Palette palette = new DesktopWin32Theme.Palette();
    private DesktopWin32Theme.Fonts fonts;
    private int fontDpi;
    private final Map<Integer, Entry> entries = new HashMap<>();
    private int nextSyntheticId = 900;
    private int menuDpi = 96;

    void begin(HWND owner, HMENU rootMenu) {
        entries.clear();
        nextSyntheticId = 900;
        menuDpi = DesktopDpiContext.dpi(owner);
        ensureFonts(menuDpi);
        applyMenuBackground(rootMenu);
    }

    void applyMenuBackground(HMENU menu) {
        if (menu == null) return;
        DesktopWin32Theme.MENUINFO info = new DesktopWin32Theme.MENUINFO();
        info.fMask = DesktopWin32Theme.MIM_BACKGROUND | DesktopWin32Theme.MIM_APPLYTOSUBMENUS;
        info.hbrBack = palette.bgMain;
        DesktopUser32.INSTANCE.SetMenuInfo(menu, info);
    }

    void addHeader(HWND owner, HMENU menu, String text) {
        int id = nextSyntheticId++;
        register(owner, id, text, false, false, false, true, false);
        DesktopUser32.INSTANCE.AppendMenu(menu, MF_OWNERDRAW | MF_DISABLED, new ULONG_PTR(id), (String) null);
    }

    void addSeparator(HWND owner, HMENU menu) {
        int id = nextSyntheticId++;
        register(owner, id, "", false, false, false, false, true);
        DesktopUser32.INSTANCE.AppendMenu(menu, MF_OWNERDRAW | MF_SEPARATOR, new ULONG_PTR(id), (String) null);
    }

    void addCommand(HWND owner, HMENU menu, int id, String text, boolean checked, boolean danger) {
        register(owner, id, text, checked, danger, false, false, false);
        int flags = MF_OWNERDRAW | (checked ? MF_CHECKED : 0);
        DesktopUser32.INSTANCE.AppendMenu(menu, flags, new ULONG_PTR(id), (String) null);
    }

    boolean addSubmenu(HWND owner, HMENU parent, HMENU submenu, String text) {
        int key = (int) Pointer.nativeValue(submenu.getPointer());
        register(owner, key, text, false, false, true, false, false);
        applyMenuBackground(submenu);
        return DesktopUser32.INSTANCE.AppendMenu(parent, MF_POPUP | MF_OWNERDRAW,
                new ULONG_PTR(Pointer.nativeValue(submenu.getPointer())), (String) null);
    }

    boolean measureItem(HWND hwnd, LPARAM lParam) {
        if (lParam == null || lParam.longValue() == 0) return false;
        DesktopWin32Theme.MEASUREITEMSTRUCT item = new DesktopWin32Theme.MEASUREITEMSTRUCT(new Pointer(lParam.longValue()));
        if (item.CtlType != DesktopWin32Theme.ODT_MENU) return false;
        Entry entry = entries.get(item.itemID);
        if (entry == null) return false;
        if (entry.separator) {
            item.itemWidth = DesktopWin32Theme.scale(96, menuDpi);
            item.itemHeight = DesktopWin32Theme.scale(7, menuDpi);
        } else if (entry.header) {
            item.itemWidth = Math.max(DesktopWin32Theme.scale(150, menuDpi), entry.measuredWidth);
            item.itemHeight = DesktopWin32Theme.scale(24, menuDpi);
        } else {
            item.itemWidth = Math.max(DesktopWin32Theme.scale(150, menuDpi), entry.measuredWidth);
            item.itemHeight = DesktopWin32Theme.scale(26, menuDpi);
        }
        item.write();
        return true;
    }

    boolean drawItem(HWND hwnd, LPARAM lParam) {
        if (lParam == null || lParam.longValue() == 0) return false;
        DesktopWin32Theme.DRAWITEMSTRUCT item = new DesktopWin32Theme.DRAWITEMSTRUCT(new Pointer(lParam.longValue()));
        if (item.CtlType != DesktopWin32Theme.ODT_MENU || item.hDC == null) return false;
        ensureFonts(DesktopDpiContext.dpi(hwnd));
        Entry entry = entries.get(item.itemID);
        if (entry == null) return false;

        int left = item.rcItem.left;
        int top = item.rcItem.top;
        int right = item.rcItem.right;
        int bottom = item.rcItem.bottom;
        HDC hdc = item.hDC;

        if (entry.separator) {
            DesktopWin32Theme.fillRect(hdc, left, top, right, bottom, palette.bgMain);
            int ruleY = top + (bottom - top) / 2;
            DesktopWin32Theme.fillRect(hdc, left + 8, ruleY, right - 8, ruleY + 1, palette.border);
            return true;
        }

        if (entry.header) {
            DesktopWin32Theme.fillRect(hdc, left, top, right, bottom, palette.bgSide);
            DesktopWin32Theme.fillRect(hdc, left, top, left + 3, bottom, palette.accent);
            DesktopWin32Theme.fillRect(hdc, left, bottom - 1, right, bottom, palette.border);
            int dotSize = Math.max(4, DesktopWin32Theme.scale(4, menuDpi));
            int dotX = left + DesktopWin32Theme.scale(10, menuDpi);
            int dotY = top + (bottom - top - dotSize) / 2;
            DesktopWin32Theme.fillRect(hdc, dotX, dotY, dotX + dotSize, dotY + dotSize, palette.good);
            DesktopWin32Theme.drawText(hdc, entry.label, fonts.badge, DesktopWin32Theme.LABEL,
                    dotX + dotSize + 6, top, right - 8, bottom,
                    DesktopWin32Theme.DT_LEFT | DesktopWin32Theme.DT_VCENTER | DesktopWin32Theme.DT_SINGLELINE | DesktopWin32Theme.DT_END_ELLIPSIS);
            return true;
        }

        boolean hovered = (item.itemState & DesktopWin32Theme.ODS_SELECTED) != 0;
        boolean checked = entry.checked || (item.itemState & DesktopWin32Theme.ODS_CHECKED) != 0;

        HBRUSH bg;
        if (entry.danger) {
            bg = hovered ? palette.dangerHover : palette.bgMain;
        } else if (hovered) {
            bg = palette.hover;
        } else {
            bg = palette.bgMain;
        }
        DesktopWin32Theme.fillRect(hdc, left, top, right, bottom, bg);

        if (hovered) {
            HBRUSH pylon = entry.danger ? palette.warn : palette.label;
            DesktopWin32Theme.fillRect(hdc, left, top + 1, left + 3, bottom - 1, pylon);
            DesktopWin32Theme.fillRect(hdc, left, top, Math.min(right, left + 22), top + 1,
                    entry.danger ? palette.warn : palette.brightBorder);
        } else if (entry.danger) {
            DesktopWin32Theme.fillRect(hdc, left, top + 4, left + 2, bottom - 4, palette.warn);
        } else if (checked) {
            DesktopWin32Theme.fillRect(hdc, left, top + 3, left + 2, bottom - 3, palette.good);
        }

        int indicatorSize = Math.max(6, DesktopWin32Theme.scale(6, menuDpi));
        int indicatorX = left + DesktopWin32Theme.scale(10, menuDpi);
        int indicatorY = top + (bottom - top - indicatorSize) / 2;
        if (checked) {
            DesktopWin32Theme.fillRect(hdc, indicatorX, indicatorY, indicatorX + indicatorSize, indicatorY + indicatorSize, palette.good);
        } else if (hovered) {
            DesktopWin32Theme.outlineRect(hdc, indicatorX, indicatorY, indicatorX + indicatorSize, indicatorY + indicatorSize,
                    entry.danger ? palette.warn : palette.brightBorder);
        }

        int textLeft = indicatorX + indicatorSize + DesktopWin32Theme.scale(8, menuDpi);
        int textRight = entry.submenu ? right - DesktopWin32Theme.scale(20, menuDpi) : right - DesktopWin32Theme.scale(10, menuDpi);
        int textColor = hovered ? DesktopWin32Theme.TEXT_BRIGHT : (entry.danger ? DesktopWin32Theme.VALUE : DesktopWin32Theme.TEXT);
        if (checked && !hovered) textColor = DesktopWin32Theme.TEXT_BRIGHT;

        DesktopWin32Theme.drawText(hdc, entry.label, fonts.body, textColor, textLeft, top, textRight, bottom,
                DesktopWin32Theme.DT_LEFT | DesktopWin32Theme.DT_VCENTER | DesktopWin32Theme.DT_SINGLELINE | DesktopWin32Theme.DT_END_ELLIPSIS);

        if (entry.submenu) {
            // High-contrast light-blue right tab ensures system submenu arrow reads crisply over dark chrome
            int tabLeft = right - DesktopWin32Theme.scale(18, menuDpi);
            DesktopWin32Theme.fillRect(hdc, tabLeft, top + 3, right - 2, bottom - 3, palette.label);
        }
        return true;
    }

    private void register(HWND owner, int id, String label, boolean checked, boolean danger,
                          boolean submenu, boolean header, boolean separator) {
        int measuredWidth = 0;
        if (!separator && owner != null) {
            HDC hdc = User32.INSTANCE.GetDC(owner);
            if (hdc != null) {
                try {
                    RECT rect = DesktopWin32Theme.measureText(hdc, label, header ? fonts.badge : fonts.body, 420);
                    int extra = header ? 28 : (submenu ? 52 : 42);
                    measuredWidth = (rect.right - rect.left) + DesktopWin32Theme.scale(extra, menuDpi);
                } finally {
                    User32.INSTANCE.ReleaseDC(owner, hdc);
                }
            }
        }
        entries.put(id, new Entry(label, checked, danger, submenu, header, separator, measuredWidth));
    }

    private void ensureFonts(int dpi) {
        if (dpi <= 0) dpi = 96;
        if (fonts == null || dpi != fontDpi) {
            if (fonts != null) fonts.close();
            fontDpi = dpi;
            fonts = new DesktopWin32Theme.Fonts(dpi);
        }
    }

    @Override
    public void close() {
        entries.clear();
        if (fonts != null) {
            fonts.close();
            fonts = null;
        }
        palette.close();
    }

    private record Entry(String label, boolean checked, boolean danger, boolean submenu,
                         boolean header, boolean separator, int measuredWidth) { }
}
