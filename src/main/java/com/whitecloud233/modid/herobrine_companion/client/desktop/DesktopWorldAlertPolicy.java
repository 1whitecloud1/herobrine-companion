package com.whitecloud233.modid.herobrine_companion.client.desktop;

public final class DesktopWorldAlertPolicy {
    private DesktopWorldAlertPolicy() { }

    public static boolean shouldNotify(boolean visible, boolean crossing, long gameWindow, boolean gameFullscreen, long foregroundWindow) {
        return visible && !crossing && !(gameFullscreen && gameWindow != 0 && gameWindow == foregroundWindow);
    }
}
