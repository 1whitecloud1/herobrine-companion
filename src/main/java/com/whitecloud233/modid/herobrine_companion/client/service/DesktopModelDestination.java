package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.event.ClientHooks;
import com.whitecloud233.modid.herobrine_companion.client.llm.LlmSettings;
import com.whitecloud233.modid.herobrine_companion.client.llm.LlmTask;

import java.net.URI;

public final class DesktopModelDestination {
    private DesktopModelDestination() { }

    public static String describe() {
        if (!ClientHooks.isApiEnabled()) return describe(LLMConfig.getLocalLlmSettings());
        var route = LLMConfig.resolveTaskSettings(LlmTask.MAIN_CHAT);
        return describe(route.primary()) + (route.hasFallback() ? " / " + describe(route.fallback()) : "");
    }

    private static String describe(LlmSettings settings) {
        if (settings == null) return "—";
        String host;
        try {
            host = URI.create(settings.endpoint()).getHost();
            if (host == null) host = "—";
        } catch (IllegalArgumentException invalid) { host = "—"; }
        return com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessText.clean(settings.model(), 80) + " @ " + host;
    }
}
