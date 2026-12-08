package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPetController;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.dialogue.SpeechBubbleAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Comparator;

public final class CompanionPresentation {
    private CompanionPresentation() { }

    public static HeroEntity hero() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        return mc.level.getEntitiesOfClass(HeroEntity.class, mc.player.getBoundingBox().inflate(96)).stream()
                .filter(hero -> hero.isAlive() && mc.player.getUUID().equals(hero.getOwnerUUID()))
                .min(Comparator.comparingDouble(hero -> hero.distanceToSqr(mc.player))).orElse(null);
    }

    public static void say(String text) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.gui.getChat().addMessage(Component.translatable("message.herobrine_companion.chat_hero", Component.literal(text)));
        HeroEntity hero = hero();
        if (hero instanceof SpeechBubbleAccessor accessor) accessor.herobrineCompanion$showSpeechBubble(Component.literal(text), 160);
        DesktopPetController.get().notice(text);
    }
}
