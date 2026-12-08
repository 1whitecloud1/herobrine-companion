package com.whitecloud233.modid.herobrine_companion.client.companion.access;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.whitecloud233.modid.herobrine_companion.client.companion.CompanionIo;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;

public final class ExternalAccessSettings {
    private static final ExternalAccessPolicy POLICY = new ExternalAccessPolicy();
    private static boolean loaded;
    private static boolean writable = true;

    private ExternalAccessSettings() { }

    public static synchronized ExternalAccessPolicy policy() {
        if (!loaded) load();
        return POLICY;
    }

    public static synchronized void save() {
        ExternalAccessPolicy.Snapshot snapshot = policy().snapshot();
        if (!writable) return;
        JsonObject json = new JsonObject();
        JsonArray roots = new JsonArray();
        snapshot.readRoots().forEach(path -> roots.add(path.toString()));
        json.add("readRoots", roots);
        if (snapshot.outputDirectory() != null) json.addProperty("outputDirectory", snapshot.outputDirectory().toString());
        json.addProperty("diary", snapshot.diary());
        // Screen capture permission is session-only and always requires a new preview before sharing.
        CompanionIo.submit(() -> { ConversationFileWriter.write(path(), json.toString()); return null; })
                .exceptionally(error -> { LogUtils.getLogger().warn("Cannot save companion file permissions", error); return null; });
    }

    private static void load() {
        loaded = true;
        if (!Files.exists(path())) return;
        try {
            if (Files.size(path()) > 16_384) throw new IllegalArgumentException("Permissions file too large");
            JsonObject json = JsonParser.parseString(Files.readString(path())).getAsJsonObject();
            if (json.has("readRoots")) for (var value : json.getAsJsonArray("readRoots")) POLICY.allowRead(Path.of(value.getAsString()));
            if (json.has("outputDirectory")) POLICY.allowOutput(Path.of(json.get("outputDirectory").getAsString()));
            POLICY.diary(json.has("diary") && json.get("diary").getAsBoolean());
        } catch (Exception error) {
            writable = false;
            POLICY.revokeAll();
            LogUtils.getLogger().warn("Companion permissions rejected; access remains disabled", error);
        }
    }

    private static Path path() { return FMLPaths.CONFIGDIR.get().resolve("herobrine_companion/companion-access.json"); }
}
