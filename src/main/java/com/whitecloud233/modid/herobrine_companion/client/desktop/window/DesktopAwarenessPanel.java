package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessView;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessView.AppDetail;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.window.DesktopWin32Theme.scale;

/** Read-only native controls; application strings never enter markup or a command parser. */
final class DesktopAwarenessPanel {
    static final int PAUSE = 111;
    static final int SWITCH_PAGE = 112;
    static final int APPS = 113;
    private static final int LB_ADDSTRING = 0x0180, LB_RESETCONTENT = 0x0184, LB_SETCURSEL = 0x0186, LB_GETCURSEL = 0x0188;
    private static final int LB_GETTOPINDEX = 0x018E, LB_SETTOPINDEX = 0x0197;
    private static final int EM_GETFIRSTVISIBLELINE = 0x00CE, EM_LINESCROLL = 0x00B6;

    private final HWND owner;
    private final HWND summary;
    private final HWND pause;
    private final HWND navigation;
    private final HWND appsLabel;
    private final HWND apps;
    private final HWND reader;
    private DesktopAwarenessView view;
    private boolean reading;
    private String displayedText = "";

    DesktopAwarenessPanel(HWND owner, HINSTANCE instance) {
        this.owner = owner;
        summary = child(instance, "STATIC", 114, 0x0080);
        pause = child(instance, "BUTTON", PAUSE, 0x000B | WinUser.WS_TABSTOP);
        navigation = child(instance, "BUTTON", SWITCH_PAGE, 0x000B | WinUser.WS_TABSTOP);
        appsLabel = child(instance, "STATIC", 116, 0x0080);
        apps = child(instance, "LISTBOX", APPS, 0x0001 | 0x0100 | WinUser.WS_VSCROLL | WinUser.WS_TABSTOP);
        reader = child(instance, "EDIT", 115, 0x0800 | 0x0004 | 0x0040 | WinUser.WS_VSCROLL | WinUser.WS_TABSTOP);
        DesktopUxTheme.applyDarkScrollbar(apps);
        DesktopUxTheme.applyDarkScrollbar(reader);
    }

    private HWND child(HINSTANCE instance, String type, int id, int style) {
        HWND control = User32.INSTANCE.CreateWindowEx(0, type, "", WinUser.WS_CHILD | style,
                0, 0, 1, 1, owner, new HMENU(Pointer.createConstant(id)), instance, null);
        if (control == null) throw new IllegalStateException("Cannot create desktop awareness control");
        return control;
    }

    void fonts(DesktopWin32Theme.Fonts fonts) {
        for (HWND control : new HWND[]{summary, pause, navigation, appsLabel, apps, reader}) {
            HFONT font = control.equals(summary) || control.equals(appsLabel) ? fonts.small : fonts.body;
            message(control, 0x0030, Pointer.nativeValue(font.getPointer()), 1);
        }
        int margin = scale(8, DesktopDpiContext.dpi(owner));
        message(reader, 0x00D3, 3, (long) margin << 16 | margin);
    }

    boolean update(DesktopAwarenessView next) {
        var previous = view;
        boolean reset = previous == null || previous.policyVersion() != next.policyVersion();
        AppDetail selected = reset ? null : selectedApp();
        boolean rebuild = reset || !previous.apps().equals(next.apps()) || !previous.overviewLabel().equals(next.overviewLabel());
        view = next;
        if (previous == null || !previous.summary().equals(next.summary())) DesktopUser32.INSTANCE.SetWindowText(summary, next.summary());
        if (previous == null || !previous.toggle().equals(next.toggle())) DesktopUser32.INSTANCE.SetWindowText(pause, next.toggle());
        if (previous == null || !previous.appsLabel().equals(next.appsLabel())) DesktopUser32.INSTANCE.SetWindowText(appsLabel, next.appsLabel());
        if (previous == null || !previous.detailsLabel().equals(next.detailsLabel()) || !previous.backLabel().equals(next.backLabel())) updateNavigation();
        if (rebuild) {
            int scroll = reset ? 0 : message(apps, LB_GETTOPINDEX, 0, 0);
            message(apps, LB_RESETCONTENT, 0, 0);
            if (!next.apps().isEmpty()) {
                DesktopUser32.INSTANCE.SendMessage(apps, LB_ADDSTRING, new WPARAM(0), next.overviewLabel());
                int index = 0;
                for (int i = 0; i < next.apps().size(); i++) {
                    var app = next.apps().get(i);
                    DesktopUser32.INSTANCE.SendMessage(apps, LB_ADDSTRING, new WPARAM(0), app.label());
                    if (selected != null && app.id().equals(selected.id())) index = i + 1;
                }
                message(apps, LB_SETCURSEL, index, 0);
                message(apps, LB_SETTOPINDEX, Math.min(scroll, next.apps().size()), 0);
            }
        }
        AppDetail current = selectedApp();
        String selectedId = selected == null ? null : selected.id();
        boolean keepScroll = !reset && (current == null ? selectedId == null : current.id().equals(selectedId));
        updateReader(current, keepScroll);
        return previous == null || (reading && previous.apps().isEmpty() != next.apps().isEmpty());
    }

    void selectApp() { updateReader(selectedApp(), false); }

    private AppDetail selectedApp() {
        int index = message(apps, LB_GETCURSEL, 0, 0) - 1;
        return view == null || index < 0 || index >= view.apps().size() ? null : view.apps().get(index);
    }

    private void updateReader(AppDetail app, boolean keepScroll) {
        String text = app == null ? view.details() : app.details();
        if (keepScroll && text.equals(displayedText)) return;
        int line = keepScroll ? message(reader, EM_GETFIRSTVISIBLELINE, 0, 0) : 0;
        DesktopUser32.INSTANCE.SetWindowText(reader, text);
        message(reader, EM_LINESCROLL, 0, line - message(reader, EM_GETFIRSTVISIBLELINE, 0, 0));
        displayedText = text;
    }

    boolean setReading(boolean next) {
        if (view == null || reading == next) return false;
        reading = next;
        if (reading) {
            if (!view.apps().isEmpty()) {
                message(apps, LB_SETCURSEL, 0, 0);
                message(apps, LB_SETTOPINDEX, 0, 0);
            }
            updateReader(null, false);
        }
        updateNavigation();
        return true;
    }

    private void updateNavigation() { DesktopUser32.INSTANCE.SetWindowText(navigation, buttonText(SWITCH_PAGE)); }

    int layout(int left, int top, int width, int height, int dpi) {
        if (view == null) return 0;
        int row = scale(26, dpi), gap = scale(6, dpi), button = scale(136, dpi);
        show(summary, left, top, width - button - gap, row);
        show(pause, left + width - button, top, button, row);
        show(navigation, left, top + row + gap, width, row);
        int used = 2 * (row + gap);
        int y = top + used, remaining = height - used;
        if (reading && !view.apps().isEmpty()) {
            int heading = scale(20, dpi);
            show(appsLabel, left, y, width, heading);
            y += heading + gap;
            remaining -= heading + gap;
            if (width >= scale(620, dpi)) {
                int listWidth = Math.min(width / 3, scale(320, dpi));
                show(apps, left, y, listWidth, remaining);
                show(reader, left + listWidth + gap, y, width - listWidth - gap, remaining);
            } else {
                int listHeight = (remaining - gap) / 3;
                show(apps, left, y, width, listHeight);
                show(reader, left, y + listHeight + gap, width, remaining - listHeight - gap);
            }
        } else {
            User32.INSTANCE.ShowWindow(appsLabel, WinUser.SW_HIDE);
            User32.INSTANCE.ShowWindow(apps, WinUser.SW_HIDE);
            if (reading) show(reader, left, y, width, remaining);
            else User32.INSTANCE.ShowWindow(reader, WinUser.SW_HIDE);
        }
        return used;
    }

    private static void show(HWND control, int x, int y, int width, int height) {
        User32.INSTANCE.MoveWindow(control, x, y, Math.max(1, width), Math.max(1, height), true);
        User32.INSTANCE.ShowWindow(control, WinUser.SW_SHOW);
    }

    private static int message(HWND control, int message, long w, long l) {
        return User32.INSTANCE.SendMessage(control, message, new WPARAM(w), new LPARAM(l)).intValue();
    }

    void focusReading() { User32.INSTANCE.SetFocus(view.apps().isEmpty() ? reader : apps); }
    boolean reading() { return reading; }
    String title() { return view.detailsLabel(); }
    String phase() { return view == null ? "" : view.phase(); }
    String buttonText(int id) {
        if (view == null) return "";
        if (id == PAUSE) return view.toggle();
        return reading ? "← " + view.backLabel() : view.detailsLabel() + "  ›";
    }
    boolean owns(HWND control) {
        return summary.equals(control) || pause.equals(control) || navigation.equals(control)
                || appsLabel.equals(control) || apps.equals(control) || reader.equals(control);
    }
}
