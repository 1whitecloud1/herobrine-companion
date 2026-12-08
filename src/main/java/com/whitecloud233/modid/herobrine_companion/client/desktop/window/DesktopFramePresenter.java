package com.whitecloud233.modid.herobrine_companion.client.desktop.window;

import com.sun.jna.platform.win32.WinDef.HWND;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopMotion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.render.LatestFrameMailbox;

final class DesktopFramePresenter implements AutoCloseable {
    private final LatestFrameMailbox frames;
    private LayeredFramePresenter presenter;
    private int size;

    DesktopFramePresenter(LatestFrameMailbox frames) { this.frames = frames; }

    boolean update(DesktopMotion motion, boolean allowResize) {
        if (!allowResize && frames.size() != motion.size()) return false;
        LatestFrameMailbox.Frame frame = frames.takeLatest();
        if (frame == null) return false;
        try {
            if (!allowResize && frame.size() != motion.size()) return false;
            if (presenter == null || size != frame.size()) {
                LayeredFramePresenter next = new LayeredFramePresenter(frame.size());
                if (presenter != null) presenter.close();
                presenter = next;
                size = frame.size();
                motion.resize(size);
            }
            presenter.copy(frame.pixels());
            return true;
        } finally { frames.release(frame); }
    }

    void present(HWND window, int x, int y) {
        if (presenter != null) presenter.present(window, x, y);
    }

    @Override public void close() {
        if (presenter != null) presenter.close();
        presenter = null;
    }
}
