package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionIo;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;
import net.minecraftforge.fml.loading.FMLPaths;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.UUID;

/** Persists only learned crossing milestones, never app observations or dialogue text. Client-thread owned. */
final class DesktopDialogueMilestones {
    private static final LinkedHashSet<String> seen = new LinkedHashSet<>();
    private static boolean loaded, writable = true;
    private DesktopDialogueMilestones() { }
    static String scope(String world, UUID player, UUID hero) {
        return UUID.nameUUIDFromBytes((world + ":" + player + ":" + hero).getBytes(StandardCharsets.UTF_8)).toString();
    }
    static boolean seen(String scope, String event) { load(); return seen.contains(scope + ":" + event); }
    static void mark(String scope, String event) {
        load();
        if (!seen.add(scope + ":" + event)) return;
        while (seen.size() > 512) seen.remove(seen.iterator().next());
        if (!writable) return;
        String json = new Gson().toJson(seen);
        CompanionIo.submit(() -> { ConversationFileWriter.write(path(), json); return null; })
                .exceptionally(error -> { LogUtils.getLogger().warn("Cannot save desktop dialogue milestones", error); return null; });
    }
    private static void load() {
        if (loaded) return;
        loaded = true;
        if (!Files.exists(path())) return;
        try {
            if (Files.size(path()) > 65_536) throw new IllegalArgumentException("Milestone file too large");
            String[] values = new Gson().fromJson(Files.readString(path()), String[].class);
            if (values == null || values.length > 512) throw new IllegalArgumentException("Invalid milestones");
            for (String value : values) if (value != null && value.length() <= 80) seen.add(value);
        } catch (Exception error) { writable = false; LogUtils.getLogger().warn("Preserving unreadable dialogue milestones", error); }
    }
    private static java.nio.file.Path path() { return FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/desktop-dialogue-milestones.json"); }
}
