package com.whitecloud233.modid.herobrine_companion.client.service;

import com.whitecloud233.modid.herobrine_companion.client.llm.LlmImage;

import java.util.List;
import java.util.function.BooleanSupplier;

public record ExternalChatInput(String text, List<LlmImage> images, BooleanSupplier permissionValid) {
    public ExternalChatInput {
        text = text == null ? "" : text;
        images = images == null ? List.of() : List.copyOf(images);
        if (text.length() > 26_000 || images.size() > 1 || permissionValid == null)
            throw new IllegalArgumentException("Invalid external observation");
    }

    public void checkAllowed() {
        if (!permissionValid.getAsBoolean()) throw new java.util.concurrent.CancellationException("EXTERNAL_PERMISSION_REVOKED");
    }

    @Override public String toString() { return "ExternalChatInput[private preview]"; }
}
