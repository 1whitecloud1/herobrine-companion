package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.dialogue.SpeechBubbleAccessor;

import java.util.function.Consumer;

final class DesktopHeroFeedback {
    private String last = "";

    void update(HeroEntity hero, Consumer<String> display) {
        if (!(hero instanceof SpeechBubbleAccessor accessor) || !accessor.herobrineCompanion$hasSpeechBubble()) {
            last = "";
            return;
        }
        var component = accessor.herobrineCompanion$getSpeechBubble();
        String text = component == null ? "" : component.getString();
        if (!text.isBlank() && !text.equals(last)) display.accept(text);
        last = text;
    }

    void clear() { last = ""; }
}
