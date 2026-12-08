package com.whitecloud233.modid.herobrine_companion.client.service;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Locale;

final class MinecraftConversationEnvironment implements ConversationEnvironment {
    private static final Logger LOGGER = LoggerFactory.getLogger(MinecraftConversationEnvironment.class);

    @Override
    public String sessionKey() {
        Minecraft minecraft = Minecraft.getInstance();
        String world = null;
        if (minecraft.getSingleplayerServer() != null) {
            world = "local_" + minecraft.getSingleplayerServer().getWorldData().getLevelName();
        } else if (minecraft.getCurrentServer() != null && minecraft.getCurrentServer().ip != null
                && !minecraft.getCurrentServer().ip.isBlank()) {
            world = "server_" + minecraft.getCurrentServer().ip;
        }
        return world == null ? null : world.replaceAll("[^a-zA-Z0-9\\-_]", "_").toLowerCase(Locale.ROOT);
    }

    @Override public Path sessionFile(String key) {
        return FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/conversations").resolve(key + ".json");
    }

    @Override public Path exportDirectory() {
        return FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/conversation_exports");
    }

    @Override public String defaultTitle() {
        return Component.translatable("gui.herobrine_companion.conversation_manager.default_name").getString();
    }

    @Override public void reportStorageEvent(ConversationStorageEvent event) {
        String key = switch (event.kind()) {
            case REPAIRED -> "repaired";
            case RESTORED_BACKUP -> "restored_backup";
            case RESET_CORRUPT -> "reset_corrupt";
            case LOAD_FAILED -> "load_failed";
            case SAVE_FAILED -> "save_failed";
        };
        LOGGER.warn("Conversation storage {}: file={}, preserved={}", event.kind(), event.file(), event.preservedFile(), event.failure());
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            if (minecraft.player != null) minecraft.player.displayClientMessage(Component.translatable(
                    "message.herobrine_companion.conversation_storage." + key,
                    event.preservedFile() == null ? event.file().toString() : event.preservedFile().toString()), false);
        });
    }
}
