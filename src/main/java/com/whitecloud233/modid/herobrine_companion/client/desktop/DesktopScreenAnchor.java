package com.whitecloud233.modid.herobrine_companion.client.desktop;

public record DesktopScreenAnchor(float centerX, float feetY, float bodyHeight) {
    public DesktopScreenAnchor {
        if (!Float.isFinite(centerX) || !Float.isFinite(feetY) || !Float.isFinite(bodyHeight)
                || centerX < 0 || centerX > 1 || feetY < 0 || feetY > 1 || bodyHeight <= 0)
            throw new IllegalArgumentException("Invalid world-to-screen anchor");
    }
}
