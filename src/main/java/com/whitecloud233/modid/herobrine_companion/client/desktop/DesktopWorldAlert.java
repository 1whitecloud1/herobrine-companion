package com.whitecloud233.modid.herobrine_companion.client.desktop;

/**
 * Brief background world alert forwarded to desktop Herobrine when dramatic events happen in-game.
 */
public record DesktopWorldAlert(Kind kind, String message, long createdAtNanos) {
    public enum Kind {
        PLAYER_HURT,
        LOW_HEALTH,
        THUNDER,
        NIGHTFALL;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public DesktopWorldAlert {
        message = message == null ? "" : message;
    }
}
