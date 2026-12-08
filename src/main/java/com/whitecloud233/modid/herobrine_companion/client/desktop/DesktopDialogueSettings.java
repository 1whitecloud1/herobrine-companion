package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionIo;
import com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialoguePreferences;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;

public final class DesktopDialogueSettings {
    private static final Gson GSON = new Gson();
    private static volatile DesktopDialoguePreferences options = DesktopDialoguePreferences.DEFAULT;
    private static boolean loaded, writable = true;
    private DesktopDialogueSettings() { }

    public static synchronized DesktopDialoguePreferences get() {
        if (!loaded) {
            loaded = true;
            if (Files.exists(path())) try {
                if (Files.size(path()) > 8192) throw new IllegalArgumentException("Dialogue preferences too large");
                var parsed = GSON.fromJson(Files.readString(path()), DesktopDialoguePreferences.class);
                if (parsed == null) throw new IllegalArgumentException("Missing dialogue preferences");
                options = parsed;
            } catch (Exception error) {
                writable = false;
                LogUtils.getLogger().warn("Preserving unreadable desktop dialogue preferences", error);
            }
        }
        return options;
    }

    public static void save(DesktopDialoguePreferences next) {
        get();
        options = next;
        if (!writable) return;
        String json = GSON.toJson(next);
        CompanionIo.submit(() -> { ConversationFileWriter.write(path(), json); return null; })
                .exceptionally(error -> { LogUtils.getLogger().warn("Cannot save desktop dialogue preferences", error); return null; });
    }

    private static Path path() { return FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/desktop-dialogue.json"); }
}
