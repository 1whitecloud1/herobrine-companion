package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionIo;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;

public final class DesktopAwarenessSettings {
    private static final DesktopAwarenessPolicy POLICY = new DesktopAwarenessPolicy();
    private static final Gson GSON = new Gson();
    private static boolean loaded;
    private static boolean writable = true;

    private DesktopAwarenessSettings() { }

    public static synchronized DesktopAwarenessPolicy policy() {
        if (!loaded) {
            loaded = true;
            Path path = path();
            if (Files.exists(path)) try {
                if (Files.size(path) > 16_384) throw new IllegalArgumentException("Desktop awareness preferences too large");
                var options = GSON.fromJson(Files.readString(path), DesktopAwarenessPolicy.Options.class);
                if (options == null) throw new IllegalArgumentException("Missing desktop awareness preferences");
                POLICY.update(options);
            } catch (Exception error) {
                writable = false;
                LogUtils.getLogger().warn("Desktop awareness preferences unreadable; preserving file", error);
            }
        }
        return POLICY;
    }

    public static void save(DesktopAwarenessPolicy.Options options) {
        policy().update(options);
        if (!writable) return;
        String json = GSON.toJson(options);
        CompanionIo.submit(() -> { ConversationFileWriter.write(path(), json); return null; })
                .exceptionally(error -> { LogUtils.getLogger().warn("Cannot save desktop awareness preferences", error); return null; });
    }

    private static Path path() { return FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/desktop-awareness.json"); }
}
