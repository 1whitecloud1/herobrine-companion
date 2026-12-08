package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.GDI32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.*;
import com.sun.jna.platform.win32.WinNT.HANDLE;
import com.sun.jna.platform.win32.WinUser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopChatUpdate;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopLabels;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetActions;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessView;

import java.util.UUID;

/**
 * Neo-Constructivist native Win32 conversation terminal for desktop Herobrine.
 */
final class DesktopChatWindow implements AutoCloseable {
    private static final int SEND = 101;
    private static final int CANCEL = 102;
    private static final int HISTORY = 103;
    private static final int INPUT = 104;
    private static final int STATUS = 105;

    private static final int WM_PAINT = 0x000F;
    private static final int WM_ERASEBKGND = 0x0014;
    private static final int WM_SETCURSOR = 0x0020;
    private static final int WM_GETMINMAXINFO = 0x0024;
    private static final int WM_SETFONT = 0x0030;
    private static final int WM_DRAWITEM = 0x002B;
    private static final int WM_KEYDOWN = 0x0100;
    private static final int WM_COMMAND = 0x0111;
    private static final int WM_CTLCOLOREDIT = 0x0133;
    private static final int WM_CTLCOLORSTATIC = 0x0138;
    private static final int WM_MOUSEMOVE = 0x0200;
    private static final int WM_MOUSELEAVE = 0x02A3;
    private static final int WM_DPICHANGED = 0x02E0;

    private static final int EM_SETSEL = 0x00B1;
    private static final int EM_SCROLLCARET = 0x00B7;
    private static final int EM_SETLIMITTEXT = 0x00C5;
    private static final int EM_SETMARGINS = 0x00D3;
    private static final int EN_SETFOCUS = 0x0100;
    private static final int EN_KILLFOCUS = 0x0200;
    private static final int BS_OWNERDRAW = 0x000B;

    private final DesktopLabels labels;
    private final DesktopPetActions actions;
    private final java.util.function.LongConsumer windowCreated;
    private final NativeWindowClass windowClass;
    private HWND window;
    private HWND history;
    private HWND input;
    private HWND status;
    private HWND send;
    private HWND cancelButton;
    private DesktopAwarenessPanel awarenessPanel;
    private DesktopAwarenessView awarenessView;
    private DesktopWin32Theme.Palette palette;
    private DesktopWin32Theme.Fonts fonts;
    private RECT historyFrame = new RECT();
    private RECT inputFrame = new RECT();
    private RECT statusRow = new RECT();
    private int headerHeight;
    private int hoveredButton;
    private boolean inputFocused;
    private String transcript = "";
    private String userLine = "";
    private UUID activeRequest;
    private String submittedTopicText;

    DesktopChatWindow(DesktopLabels labels, DesktopPetActions actions) {
        this(labels, actions, ignored -> { });
    }

    DesktopChatWindow(DesktopLabels labels, DesktopPetActions actions, java.util.function.LongConsumer windowCreated) {
        this.labels = labels;
        this.actions = actions;
        this.windowCreated = windowCreated;
        windowClass = new NativeWindowClass(this::procedure);
    }

    void open(int x, int y) {
        if (window == null) {
            create(x, y);
            setHistoryText(transcript);
        } else if (readingAwareness()) {
            showAwareness(false);
        }
        actions.dialogueChatOpened(System.nanoTime());
        User32.INSTANCE.ShowWindow(window, WinUser.SW_SHOW);
        User32.INSTANCE.SetForegroundWindow(window);
        User32.INSTANCE.SetFocus(input);
    }

    private void create(int x, int y) {
        palette = new DesktopWin32Theme.Palette();
        var work = DesktopDpiContext.workAreaAt(x, y);
        int workWidth = work.right() - work.left(), workHeight = work.bottom() - work.top();
        int width = Math.min(680, workWidth), height = Math.min(650, workHeight);
        window = User32.INSTANCE.CreateWindowEx(0, windowClass.name(), "Herobrine · " + labels.chat(),
                WinUser.WS_OVERLAPPEDWINDOW | WinUser.WS_CLIPCHILDREN, work.clampX(x, width), work.clampY(y, height), width, height,
                null, null, windowClass.instance(), null);
        if (window == null) {
            closeResources();
            throw new IllegalStateException("Cannot create desktop chat window");
        }
        windowCreated.accept(DesktopSceneSource.handle(window));
        DesktopWin32Theme.applyDarkWindowChrome(window, false);
        int dpi = DesktopDpiContext.dpi(window);
        width = Math.min(DesktopWin32Theme.scale(680, dpi), workWidth);
        height = Math.min(DesktopWin32Theme.scale(650, dpi), workHeight);
        User32.INSTANCE.SetWindowPos(window, null, work.clampX(x, width), work.clampY(y, height), width, height,
                WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE);
        fonts = new DesktopWin32Theme.Fonts(dpi);

        int editStyle = WinUser.WS_CHILD | WinUser.WS_VISIBLE | WinUser.WS_VSCROLL | 0x0004 | 0x0040;
        history = child("EDIT", transcript, editStyle | 0x0800, HISTORY);
        input = child("EDIT", "", editStyle | WinUser.WS_TABSTOP | 0x1000, INPUT);
        status = child("STATIC", labels.hint(), WinUser.WS_CHILD | WinUser.WS_VISIBLE, STATUS);
        send = child("BUTTON", labels.send(), WinUser.WS_CHILD | WinUser.WS_VISIBLE | WinUser.WS_TABSTOP | BS_OWNERDRAW, SEND);
        cancelButton = child("BUTTON", labels.cancel(), WinUser.WS_CHILD | WinUser.WS_VISIBLE | WinUser.WS_TABSTOP | BS_OWNERDRAW, CANCEL);
        awarenessPanel = new DesktopAwarenessPanel(window, windowClass.instance());
        if (awarenessView != null) awarenessPanel.update(awarenessView);

        DesktopUxTheme.applyDarkScrollbar(history);
        DesktopUxTheme.applyDarkScrollbar(input);
        applyFontsAndMargins();
        User32.INSTANCE.SendMessage(input, EM_SETLIMITTEXT, new WPARAM(8192), new LPARAM(0));
        layout();
    }

    private HWND child(String type, String text, int style, int id) {
        HMENU menu = new HMENU(Pointer.createConstant(id));
        HWND child = User32.INSTANCE.CreateWindowEx(0, type, text, style, 0, 0, 10, 10,
                window, menu, windowClass.instance(), null);
        if (child == null) throw new IllegalStateException("Cannot create desktop chat control");
        return child;
    }

    private void applyFontsAndMargins() {
        if (fonts == null) return;
        setFont(history, fonts.body);
        setFont(input, fonts.body);
        setFont(status, fonts.small);
        setFont(send, fonts.body);
        setFont(cancelButton, fonts.body);
        if (awarenessPanel != null) awarenessPanel.fonts(fonts);

        int margin = DesktopWin32Theme.scale(8, DesktopDpiContext.dpi(window));
        LPARAM marginParam = new LPARAM((long) margin << 16 | margin);
        User32.INSTANCE.SendMessage(history, EM_SETMARGINS, new WPARAM(3), marginParam);
        User32.INSTANCE.SendMessage(input, EM_SETMARGINS, new WPARAM(3), marginParam);
    }

    private static void setFont(HWND control, HFONT font) {
        if (control != null && font != null) {
            User32.INSTANCE.SendMessage(control, WM_SETFONT, new WPARAM(Pointer.nativeValue(font.getPointer())), new LPARAM(1));
        }
    }

    private LRESULT procedure(HWND hwnd, int message, WPARAM wParam, LPARAM lParam) {
        try {
            if (message == WM_ERASEBKGND) {
                return new LRESULT(1);
            }
            if (message == WM_PAINT) {
                paintWindow(hwnd);
                return new LRESULT(0);
            }
            if (message == WM_CTLCOLOREDIT || message == WM_CTLCOLORSTATIC || message == 0x0134) {
                return colorChild(new HDC(wParam.toPointer()), new HWND(lParam.toPointer()));
            }
            if (message == WM_DRAWITEM && lParam != null && lParam.longValue() != 0) {
                drawButtonItem(new DesktopWin32Theme.DRAWITEMSTRUCT(new Pointer(lParam.longValue())));
                return new LRESULT(1);
            }
            if (message == WM_SETCURSOR) {
                handleCursor(new HWND(wParam.toPointer()));
            }
            if (message == WM_MOUSEMOVE && hoveredButton != 0) {
                setHoveredButton(0);
            }
            if (message == WM_MOUSELEAVE && hoveredButton != 0) {
                setHoveredButton(0);
            }
            if (message == WM_GETMINMAXINFO && lParam != null && lParam.longValue() != 0) {
                int dpi = DesktopDpiContext.dpi(hwnd);
                Pointer minMax = new Pointer(lParam.longValue());
                var work = DesktopDpiContext.workArea(hwnd);
                minMax.setInt(24, Math.min(work.right() - work.left(), DesktopWin32Theme.scale(380, dpi)));
                minMax.setInt(28, Math.min(work.bottom() - work.top(), DesktopWin32Theme.scale(480, dpi)));
                return new LRESULT(0);
            }
            if (message == WM_COMMAND) {
                int cmd = wParam.intValue();
                int id = cmd & 0xFFFF;
                int notify = (cmd >>> 16) & 0xFFFF;
                if (id == SEND && notify == 0 && !readingAwareness()) submit();
                else if (id == CANCEL && notify == 0 && !readingAwareness()) cancel();
                else if (id == DesktopAwarenessPanel.PAUSE && notify == 0) actions.pauseAwareness();
                else if (id == DesktopAwarenessPanel.SWITCH_PAGE && notify == 0) showAwareness(!readingAwareness());
                else if (id == DesktopAwarenessPanel.APPS && notify == 1 && readingAwareness()) awarenessPanel.selectApp();
                else if (id == INPUT && (notify == EN_SETFOCUS || notify == EN_KILLFOCUS)) {
                    inputFocused = notify == EN_SETFOCUS;
                    DesktopUser32.INSTANCE.InvalidateRect(hwnd, inputFrame, false);
                }
                return new LRESULT(0);
            }
            if (message == WinUser.WM_SIZE) {
                if (input != null) layout();
                return new LRESULT(0);
            }
            if (message == WinUser.WM_CLOSE) {
                cancel();
                User32.INSTANCE.ShowWindow(hwnd, WinUser.SW_HIDE);
                return new LRESULT(0);
            }
            if (message == WM_DPICHANGED) {
                onDpiChanged(hwnd, lParam);
                return new LRESULT(0);
            }
        } catch (RuntimeException | LinkageError error) {
            actions.failed(error);
        }
        return User32.INSTANCE.DefWindowProc(hwnd, message, wParam, lParam);
    }

    private void onDpiChanged(HWND hwnd, LPARAM lParam) {
        if (lParam == null || lParam.longValue() == 0) return;
        Pointer pointer = new Pointer(lParam.longValue());
        int left = pointer.getInt(0);
        int top = pointer.getInt(4);
        int right = pointer.getInt(8);
        int bottom = pointer.getInt(12);
        User32.INSTANCE.SetWindowPos(hwnd, null, left, top, right - left, bottom - top,
                WinUser.SWP_NOZORDER | WinUser.SWP_NOACTIVATE);
        if (fonts != null) fonts.close();
        fonts = new DesktopWin32Theme.Fonts(DesktopDpiContext.dpi(hwnd));
        applyFontsAndMargins();
        layout();
        DesktopUser32.INSTANCE.InvalidateRect(hwnd, null, false);
    }

    private LRESULT colorChild(HDC hdc, HWND child) {
        if (palette == null) return new LRESULT(0);
        DesktopGdi32.INSTANCE.SetBkMode(hdc, DesktopWin32Theme.OPAQUE);
        if (awarenessPanel != null && awarenessPanel.owns(child)) {
            DesktopGdi32.INSTANCE.SetBkColor(hdc, DesktopWin32Theme.BG_SUNKEN);
            DesktopGdi32.INSTANCE.SetTextColor(hdc, DesktopWin32Theme.TEXT);
            return new LRESULT(Pointer.nativeValue(palette.sunken.getPointer()));
        }
        if (sameWindow(child, history)) {
            DesktopGdi32.INSTANCE.SetBkColor(hdc, DesktopWin32Theme.BG_SUNKEN);
            DesktopGdi32.INSTANCE.SetTextColor(hdc, DesktopWin32Theme.TEXT);
            return new LRESULT(Pointer.nativeValue(palette.sunken.getPointer()));
        }
        if (sameWindow(child, input)) {
            DesktopGdi32.INSTANCE.SetBkColor(hdc, DesktopWin32Theme.BG_SUNKEN);
            DesktopGdi32.INSTANCE.SetTextColor(hdc, DesktopWin32Theme.TEXT_BRIGHT);
            return new LRESULT(Pointer.nativeValue(palette.sunken.getPointer()));
        }
        DesktopGdi32.INSTANCE.SetBkColor(hdc, DesktopWin32Theme.BG_MAIN);
        DesktopGdi32.INSTANCE.SetTextColor(hdc, activeRequest != null ? DesktopWin32Theme.CAUTION : DesktopWin32Theme.VALUE);
        return new LRESULT(Pointer.nativeValue(palette.bgMain.getPointer()));
    }

    private void paintWindow(HWND hwnd) {
        DesktopWin32Theme.PAINTSTRUCT ps = new DesktopWin32Theme.PAINTSTRUCT();
        HDC screen = DesktopUser32.INSTANCE.BeginPaint(hwnd, ps);
        if (screen == null) return;
        try {
            RECT client = new RECT();
            if (!User32.INSTANCE.GetClientRect(hwnd, client) || palette == null || fonts == null) return;
            int w = Math.max(1, client.right - client.left);
            int h = Math.max(1, client.bottom - client.top);

            HDC memDc = GDI32.INSTANCE.CreateCompatibleDC(screen);
            HBITMAP buffer = GDI32.INSTANCE.CreateCompatibleBitmap(screen, w, h);
            HANDLE prevBitmap = buffer != null ? GDI32.INSTANCE.SelectObject(memDc, buffer) : null;
            try {
                drawScene(memDc, w, h);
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

    private void drawScene(HDC hdc, int w, int h) {
        DesktopWin32Theme.fillRect(hdc, 0, 0, w, h, palette.bgMain);

        boolean thinking = activeRequest != null;
        boolean reading = readingAwareness();
        DesktopWin32Theme.drawConstructivistHeader(
                hdc, w, headerHeight,
                palette.bgSide, palette.border, palette.brightBorder, palette.accent,
                thinking ? palette.caution : palette.good,
                fonts.badge, fonts.header, "HEROBRINE //", reading ? awarenessPanel.title() : labels.chat(),
                fonts.badge, awarenessPanel == null ? "" : awarenessPanel.phase(),
                thinking ? DesktopWin32Theme.CAUTION : DesktopWin32Theme.GOOD);
        if (reading) return;

        // Sunken Neo-Constructivist frame around transcript well
        DesktopWin32Theme.fillRect(hdc, historyFrame.left, historyFrame.top, historyFrame.right, historyFrame.bottom, palette.sunken);
        DesktopWin32Theme.outlineRect(hdc, historyFrame.left, historyFrame.top, historyFrame.right, historyFrame.bottom, palette.border);
        DesktopWin32Theme.fillRect(hdc, historyFrame.left + 1, historyFrame.top + 1,
                Math.min(historyFrame.right - 1, historyFrame.left + 36), historyFrame.top + 2, palette.brightBorder);
        DesktopWin32Theme.fillRect(hdc, historyFrame.left + 1, historyFrame.top + 1,
                historyFrame.left + 4, historyFrame.bottom - 1, palette.accent);

        // Status strip indicator dot
        if (statusRow.bottom > statusRow.top) {
            int dotSize = Math.max(5, DesktopWin32Theme.scale(5, DesktopDpiContext.dpi(window)));
            int dotY = statusRow.top + Math.max(0, (statusRow.bottom - statusRow.top - dotSize) / 2);
            DesktopWin32Theme.fillRect(hdc, statusRow.left, dotY, statusRow.left + dotSize, dotY + dotSize,
                    thinking ? palette.caution : palette.good);
        }

        // Sunken Neo-Constructivist frame around input composer (highlights when focused)
        DesktopWin32Theme.fillRect(hdc, inputFrame.left, inputFrame.top, inputFrame.right, inputFrame.bottom, palette.sunken);
        DesktopWin32Theme.outlineRect(hdc, inputFrame.left, inputFrame.top, inputFrame.right, inputFrame.bottom,
                inputFocused ? palette.label : palette.border);
        DesktopWin32Theme.fillRect(hdc, inputFrame.left + 1, inputFrame.top + 1,
                inputFrame.left + 4, inputFrame.bottom - 1,
                inputFocused ? palette.label : palette.border);

        // Bottom structural rule
        DesktopWin32Theme.fillRect(hdc, 0, h - 2, w, h, palette.border);
        DesktopWin32Theme.fillRect(hdc, 0, h - 2, Math.min(w, 72), h, palette.accent);
    }

    private void drawButtonItem(DesktopWin32Theme.DRAWITEMSTRUCT item) {
        if (palette == null || fonts == null || item.CtlType != DesktopWin32Theme.ODT_BUTTON) return;
        int id = item.CtlID;
        boolean disabled = (item.itemState & DesktopWin32Theme.ODS_DISABLED) != 0;
        boolean pressed = (item.itemState & DesktopWin32Theme.ODS_SELECTED) != 0;
        boolean focused = (item.itemState & DesktopWin32Theme.ODS_FOCUS) != 0;
        boolean hovered = hoveredButton == id;
        String text = id == SEND ? labels.send() : id == CANCEL ? labels.cancel()
                : awarenessPanel == null ? "" : awarenessPanel.buttonText(id);
        DesktopWin32Theme.drawButton(item.hDC, item.rcItem, text, fonts.body,
                hovered, pressed, focused, disabled, id == CANCEL, id == SEND, palette);
    }

    private void handleCursor(HWND child) {
        int next = sameWindow(child, send) ? SEND : (sameWindow(child, cancelButton) ? CANCEL : 0);
        if (next != hoveredButton) {
            setHoveredButton(next);
            if (next != 0) {
                DesktopWin32Theme.TRACKMOUSEEVENT event = new DesktopWin32Theme.TRACKMOUSEEVENT();
                event.dwFlags = DesktopWin32Theme.TME_LEAVE;
                event.hwndTrack = window;
                event.dwHoverTime = DesktopWin32Theme.HOVER_DEFAULT;
                DesktopUser32.INSTANCE.TrackMouseEvent(event);
            }
        }
    }

    private void setHoveredButton(int next) {
        int prev = hoveredButton;
        hoveredButton = next;
        invalidateControl(prev);
        invalidateControl(next);
    }

    private void invalidateControl(int id) {
        HWND target = id == SEND ? send : (id == CANCEL ? cancelButton : null);
        if (target != null) DesktopUser32.INSTANCE.InvalidateRect(target, null, false);
    }

    private static boolean sameWindow(HWND a, HWND b) {
        return a != null && b != null && Pointer.nativeValue(a.getPointer()) == Pointer.nativeValue(b.getPointer());
    }

    private void submit() {
        if (activeRequest != null) return;
        int length = Math.min(8192, User32.INSTANCE.GetWindowTextLength(input));
        char[] buffer = new char[length + 1];
        User32.INSTANCE.GetWindowText(input, buffer, buffer.length);
        String text = new String(buffer, 0, length).trim();
        if (text.isEmpty()) return;
        if (text.codePointCount(0, text.length()) > 4096) text = text.substring(0, text.offsetByCodePoints(0, 4096));
        activeRequest = UUID.randomUUID();
        submittedTopicText = text;
        userLine = "▸ " + labels.you() + ": " + text + "\r\n";
        DesktopUser32.INSTANCE.SetWindowText(input, "");
        DesktopUser32.INSTANCE.EnableWindow(send, false);
        DesktopUser32.INSTANCE.SetWindowText(status, labels.thinking());
        setHistoryText(transcript + userLine);
        invalidateStatusArea();
        actions.chat(activeRequest, text);
    }

    String consumeSubmittedText() {
        String text = submittedTopicText;
        submittedTopicText = null;
        return text;
    }

    void updateAwareness(DesktopAwarenessView view) {
        boolean policyChanged = awarenessView != null && awarenessView.policyVersion() != view.policyVersion();
        awarenessView = view;
        if (policyChanged) cancel();
        if (awarenessPanel != null) {
            if (awarenessPanel.update(view)) layout();
            else DesktopUser32.INSTANCE.InvalidateRect(window, null, false);
        }
    }

    private boolean readingAwareness() { return awarenessPanel != null && awarenessPanel.reading(); }

    private void showAwareness(boolean reading) {
        if (awarenessPanel == null || !awarenessPanel.setReading(reading)) return;
        for (HWND control : new HWND[]{history, input, status, send, cancelButton})
            User32.INSTANCE.ShowWindow(control, reading ? WinUser.SW_HIDE : WinUser.SW_SHOW);
        layout();
        if (reading) awarenessPanel.focusReading();
        else User32.INSTANCE.SetFocus(input);
    }

    void notice(String text) {
        transcript = limit(transcript + "◆ Herobrine: " + text.replace("\n", "\r\n") + "\r\n\r\n");
        if (window != null && activeRequest == null) setHistoryText(transcript);
    }

    void update(DesktopChatUpdate update) {
        if (window == null || activeRequest == null || !activeRequest.equals(update.requestId())) return;
        String line = "◆ Herobrine: " + update.text().replace("\n", "\r\n") + "\r\n\r\n";
        setHistoryText(transcript + userLine + line);
        if (update.finished()) {
            transcript = limit(transcript + userLine + line);
            activeRequest = null;
            userLine = "";
            DesktopUser32.INSTANCE.EnableWindow(send, true);
            DesktopUser32.INSTANCE.SetWindowText(status, labels.hint());
            invalidateStatusArea();
        }
    }

    private void cancel() {
        if (activeRequest == null) return;
        actions.cancelChat();
        transcript = limit(transcript + userLine + "▪ " + labels.cancelled() + "\r\n\r\n");
        activeRequest = null;
        userLine = "";
        if (window != null) {
            setHistoryText(transcript);
            DesktopUser32.INSTANCE.SetWindowText(status, labels.hint());
            DesktopUser32.INSTANCE.EnableWindow(send, true);
            invalidateStatusArea();
        }
    }

    private void setHistoryText(String value) {
        if (history == null) return;
        DesktopUser32.INSTANCE.SetWindowText(history, value);
        int end = User32.INSTANCE.GetWindowTextLength(history);
        User32.INSTANCE.SendMessage(history, EM_SETSEL, new WPARAM(end), new LPARAM(end));
        User32.INSTANCE.SendMessage(history, EM_SCROLLCARET, new WPARAM(0), new LPARAM(0));
    }

    private void invalidateStatusArea() {
        if (window != null) DesktopUser32.INSTANCE.InvalidateRect(window, null, false);
    }

    private void layout() {
        RECT rect = new RECT();
        if (!User32.INSTANCE.GetClientRect(window, rect) || rect.right <= 0 || rect.bottom <= 0) return;
        int dpi = DesktopDpiContext.dpi(window);
        int pad = DesktopWin32Theme.scale(12, dpi);
        int inset = DesktopWin32Theme.scale(4, dpi);
        headerHeight = DesktopWin32Theme.scale(34, dpi);
        int width = rect.right, height = rect.bottom;
        int historyFrameTop = headerHeight + pad;
        if (awarenessPanel != null) {
            historyFrameTop += awarenessPanel.layout(pad, historyFrameTop, width - pad * 2, height - historyFrameTop - pad, dpi);
            if (readingAwareness()) {
                DesktopUser32.INSTANCE.InvalidateRect(window, null, false);
                return;
            }
        }

        int buttonHeight = DesktopWin32Theme.scale(30, dpi);
        int buttonWidth = DesktopWin32Theme.scale(96, dpi);
        int buttonGap = DesktopWin32Theme.scale(8, dpi);
        int statusHeight = DesktopWin32Theme.scale(width < DesktopWin32Theme.scale(550, dpi) ? 36 : 20, dpi);
        int inputHeight = DesktopWin32Theme.scale(72, dpi);

        int buttonY = height - pad - buttonHeight;
        int inputFrameBottom = buttonY - pad;
        int inputFrameTop = Math.max(headerHeight + pad + DesktopWin32Theme.scale(60, dpi), inputFrameBottom - inputHeight);
        int statusBottom = inputFrameTop - DesktopWin32Theme.scale(6, dpi);
        int statusTop = statusBottom - statusHeight;
        int historyFrameBottom = Math.max(historyFrameTop + DesktopWin32Theme.scale(48, dpi), statusTop - DesktopWin32Theme.scale(8, dpi));

        historyFrame = makeRect(pad, historyFrameTop, width - pad, historyFrameBottom);
        inputFrame = makeRect(pad, inputFrameTop, width - pad, inputFrameBottom);
        statusRow = makeRect(pad, statusTop, width - pad, statusBottom);

        int dotOffset = DesktopWin32Theme.scale(12, dpi);
        User32.INSTANCE.MoveWindow(history, historyFrame.left + inset + 2, historyFrame.top + inset,
                Math.max(20, (historyFrame.right - historyFrame.left) - inset * 2 - 2),
                Math.max(20, (historyFrame.bottom - historyFrame.top) - inset * 2), true);
        User32.INSTANCE.MoveWindow(status, statusRow.left + dotOffset, statusRow.top,
                Math.max(20, (statusRow.right - statusRow.left) - dotOffset), statusHeight, true);
        User32.INSTANCE.MoveWindow(input, inputFrame.left + inset + 2, inputFrame.top + inset,
                Math.max(20, (inputFrame.right - inputFrame.left) - inset * 2 - 2),
                Math.max(20, (inputFrame.bottom - inputFrame.top) - inset * 2), true);

        int cancelX = width - pad - buttonWidth;
        int sendX = cancelX - buttonGap - buttonWidth;
        User32.INSTANCE.MoveWindow(send, sendX, buttonY, buttonWidth, buttonHeight, true);
        User32.INSTANCE.MoveWindow(cancelButton, cancelX, buttonY, buttonWidth, buttonHeight, true);
        DesktopUser32.INSTANCE.InvalidateRect(window, null, false);
    }

    private static RECT makeRect(int left, int top, int right, int bottom) {
        RECT r = new RECT();
        r.left = left;
        r.top = top;
        r.right = right;
        r.bottom = bottom;
        return r;
    }

    boolean handles(WinUser.MSG message) {
        if (!visible()) return false;
        if (message.message == WM_KEYDOWN && message.wParam != null) {
            int vk = message.wParam.intValue();
            if (vk == 0x1B && readingAwareness() && message.hWnd != null
                    && sameWindow(User32.INSTANCE.GetAncestor(message.hWnd, 2), window)) {
                showAwareness(false);
                return true;
            }
            if (vk == 0x0D && !readingAwareness() && sameWindow(DesktopUser32.INSTANCE.GetFocus(), input)) {
                boolean shiftDown = (DesktopUser32.INSTANCE.GetKeyState(0x10) & 0x8000) != 0;
                boolean ctrlDown = (DesktopUser32.INSTANCE.GetKeyState(0x11) & 0x8000) != 0;
                if (!shiftDown && !ctrlDown) {
                    submit();
                    return true;
                }
            }
        }
        return DesktopUser32.INSTANCE.IsDialogMessage(window, message);
    }

    boolean visible() { return window != null && User32.INSTANCE.IsWindowVisible(window); }
    boolean thinking() { return activeRequest != null; }
    long handle() { return DesktopSceneSource.handle(window); }

    private static String limit(String text) {
        if (text.length() <= 24_000) return text;
        int start = text.indexOf("\r\n\r\n", text.length() - 20_000);
        return start < 0 ? text.substring(text.length() - 20_000) : text.substring(start + 4);
    }

    private void closeResources() {
        if (fonts != null) {
            fonts.close();
            fonts = null;
        }
        if (palette != null) {
            palette.close();
            palette = null;
        }
    }

    @Override
    public void close() {
        cancel();
        if (window != null) User32.INSTANCE.DestroyWindow(window);
        window = history = input = status = send = cancelButton = null;
        awarenessPanel = null;
        awarenessView = null;
        closeResources();
        windowClass.close();
    }
}
