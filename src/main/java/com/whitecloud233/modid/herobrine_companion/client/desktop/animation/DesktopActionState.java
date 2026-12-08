package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

public record DesktopActionState(DesktopAction action, float progress) {
    public static final DesktopActionState NONE = new DesktopActionState(DesktopAction.NONE, 0);

    public DesktopActionState {
        action = action == null ? DesktopAction.NONE : action;
        progress = Float.isFinite(progress) ? Math.max(0, Math.min(1, progress)) : 0;
    }

    public boolean active() { return action != DesktopAction.NONE && progress < 1; }
    public float seconds() { return progress * action.duration(); }
    public float weight() {
        if (!active()) return 0;
        float seconds = seconds();
        float blend = Math.min(.35F, action.duration() * .22F);
        return smooth(seconds / blend) * smooth((action.duration() - seconds) / blend);
    }

    private static float smooth(float value) {
        float t = Math.max(0, Math.min(1, value));
        return t * t * (3 - 2 * t);
    }
}
