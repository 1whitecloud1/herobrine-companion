package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;

import java.util.Map;

/** A departure-time trust snapshot and localized lines, safe to pass to the native window thread. */
public record DesktopInteractionProfile(int trust, Map<DesktopAction, String> replies) {
    public static final DesktopInteractionProfile DEFAULT = new DesktopInteractionProfile(0, Map.of(
            DesktopAction.PAT_GUARDED, "...Hands off.",
            DesktopAction.PAT_SHY, "...Just for a second.",
            DesktopAction.HEAD_PAT, "...Fine, go ahead.",
            DesktopAction.CONJURE_CHAIR, "Stood long enough. Brought my own chair.",
            DesktopAction.RIFT, "Just opening a crack. It'll close in a second.",
            DesktopAction.KNOCK, "Can you hear me on your side?",
            DesktopAction.VOID_CATCH, "...The window under my feet just disappeared."));

    public DesktopInteractionProfile { replies = Map.copyOf(replies); }
    public String reply(DesktopAction action) { return replies.getOrDefault(action, ""); }
}
