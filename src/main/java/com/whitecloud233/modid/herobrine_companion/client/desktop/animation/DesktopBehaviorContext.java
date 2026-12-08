package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;

/** Observations of the desktop, rather than commands for a particular animation. */
public record DesktopBehaviorContext(boolean enabled, DesktopScene.WindowId support,
                                     boolean chatting, boolean thinking, boolean cursorNear,
                                     boolean cursorActive, boolean sceneChanged, DesktopScene.Occupancy occupancy,
                                     boolean onGameWindow, boolean nearTaskbarClock) {
    public DesktopBehaviorContext(boolean enabled, DesktopScene.WindowId support, boolean chatting, boolean thinking,
                                  boolean cursorNear, boolean cursorActive, boolean sceneChanged, DesktopScene.Occupancy occupancy) {
        this(enabled, support, chatting, thinking, cursorNear, cursorActive, sceneChanged, occupancy, false, false);
    }

    public DesktopBehaviorContext(boolean enabled, DesktopScene.WindowId support, boolean chatting, boolean thinking,
                                  boolean cursorNear, boolean cursorActive, boolean sceneChanged) {
        this(enabled, support, chatting, thinking, cursorNear, cursorActive, sceneChanged, DesktopScene.Occupancy.WINDOWED);
    }

    public boolean fullscreen() { return occupancy == DesktopScene.Occupancy.FULLSCREEN; }
    public boolean allowsAnomalies() { return occupancy == DesktopScene.Occupancy.WINDOWED || occupancy == DesktopScene.Occupancy.OPEN; }
}
