package com.whitecloud233.herobrine_companion.client.desktop;

import com.whitecloud233.herobrine_companion.client.desktop.animation.DesktopAction;

import java.util.Map;

/** A departure-time trust snapshot and localized lines, safe to pass to the native window thread. */
public record DesktopInteractionProfile(int trust, Map<DesktopAction, String> replies) {
    public static final DesktopInteractionProfile DEFAULT = new DesktopInteractionProfile(0, Map.of(
            DesktopAction.PAT_GUARDED, "...Mind the boundary.",
            DesktopAction.PAT_SHY, "...Only a moment.",
            DesktopAction.HEAD_PAT, "...This once.",
            DesktopAction.CONJURE_CHAIR, "The rules here do not bind me.",
            DesktopAction.RIFT, "The boundary is thinner than it looks.",
            DesktopAction.KNOCK, "Can you hear me on your side?",
            DesktopAction.VOID_CATCH, "...The thing beneath my feet was taken away."));

    public DesktopInteractionProfile { replies = Map.copyOf(replies); }
    public String reply(DesktopAction action) { return replies.getOrDefault(action, ""); }
}
