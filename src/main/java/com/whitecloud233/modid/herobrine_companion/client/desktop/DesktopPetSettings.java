package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;

public final class DesktopPetSettings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static DesktopPetOptions options = DesktopPetOptions.DEFAULT;
    private static boolean loaded;
    private static boolean writable = true;

    private DesktopPetSettings() { }

    public static DesktopPetOptions get() {
        if (!loaded) load();
        return options;
    }

    public static void save(DesktopPetOptions next) {
        get();
        options = next;
        if (!writable) return;
        try { ConversationFileWriter.write(path(), serialize(next)); }
        catch (Exception error) { LogUtils.getLogger().warn("Cannot save desktop pet settings", error); }
    }

    public static String serialize(DesktopPetOptions next) {
        JsonObject json = new JsonObject();
        json.addProperty("size", next.size());
        json.addProperty("framesPerSecond", next.framesPerSecond());
        json.addProperty("alwaysOnTop", next.alwaysOnTop());
        json.addProperty("walking", next.walking());
        json.addProperty("soundEnabled", next.soundEnabled());
        json.addProperty("clickThrough", next.clickThrough());
        json.addProperty("allowCursorNudge", next.allowCursorNudge());
        return GSON.toJson(json);
    }

    public static DesktopPetOptions deserialize(String raw) {
        JsonObject json = JsonParser.parseString(raw).getAsJsonObject();
        return new DesktopPetOptions(
                number(json, "size", 384),
                number(json, "framesPerSecond", 15),
                flag(json, "alwaysOnTop", false),
                flag(json, "walking", true),
                flag(json, "soundEnabled", true), flag(json, "clickThrough", false), flag(json, "allowCursorNudge", false)
        );
    }

    private static void load() {
        loaded = true;
        Path file = path();
        if (!Files.exists(file)) return;
        try {
            if (Files.size(file) > 16_384) throw new IllegalArgumentException("Desktop settings file is too large");
            options = deserialize(Files.readString(file));
        } catch (Exception error) {
            writable = false;
            LogUtils.getLogger().warn("Cannot read desktop pet settings; preserving the original file", error);
        }
    }

    private static int number(JsonObject json, String key, int fallback) {
        return json.has(key) ? json.get(key).getAsInt() : fallback;
    }

    private static boolean flag(JsonObject json, String key, boolean fallback) {
        return json.has(key) ? json.get(key).getAsBoolean() : fallback;
    }

    private static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/desktop-pet.json");
    }
}
