package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;

public final class CompanionPreferences {
    public record Options(boolean trackTime, boolean greeting, int noticeMinutes, boolean aiNotices,
                          boolean realClock, boolean installedMods) {
        public Options { noticeMinutes = noticeMinutes == 0 ? 0 : Math.max(5, Math.min(240, noticeMinutes)); }
        public static final Options DEFAULT = new Options(true, true, 0, false, true, true);
    }

    private static Options options = Options.DEFAULT;
    private static boolean loaded;
    private static boolean writable = true;

    private CompanionPreferences() { }

    public static Options get() {
        if (!loaded) load();
        return options;
    }

    public static void save(Options next) {
        get();
        options = next;
        if (!writable) return;
        JsonObject json = new JsonObject();
        json.addProperty("trackTime", next.trackTime());
        json.addProperty("greeting", next.greeting());
        json.addProperty("noticeMinutes", next.noticeMinutes());
        json.addProperty("aiNotices", next.aiNotices());
        json.addProperty("realClock", next.realClock());
        json.addProperty("installedMods", next.installedMods());
        CompanionIo.submit(() -> { ConversationFileWriter.write(path(), json.toString()); return null; })
                .exceptionally(error -> { LogUtils.getLogger().warn("Cannot save companion preferences", error); return null; });
    }

    private static void load() {
        loaded = true;
        Path path = path();
        if (!Files.exists(path)) return;
        try {
            if (Files.size(path) > 8192) throw new IllegalArgumentException("Preferences too large");
            JsonObject json = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            options = new Options(flag(json, "trackTime", true), flag(json, "greeting", true),
                    json.has("noticeMinutes") ? json.get("noticeMinutes").getAsInt() : 0,
                    flag(json, "aiNotices", false), flag(json, "realClock", true), flag(json, "installedMods", true));
        } catch (Exception error) {
            writable = false;
            LogUtils.getLogger().warn("Companion preferences unreadable; preserving file", error);
        }
    }

    private static boolean flag(JsonObject json, String key, boolean fallback) { return json.has(key) ? json.get(key).getAsBoolean() : fallback; }
    private static Path path() { return FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/companion-preferences.json"); }
}
