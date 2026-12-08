package com.whitecloud233.modid.herobrine_companion.client.companion.time;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.whitecloud233.modid.herobrine_companion.client.memory.ConversationFileWriter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

public final class PlayHistoryStore {
    private final Path directory;
    private final Gson gson = new Gson();

    public PlayHistoryStore(Path directory) { this.directory = directory; }

    public PlaySessionClock.Saved load(UUID player) throws IOException {
        Path file = file(player);
        if (!Files.exists(file)) return PlaySessionClock.Saved.EMPTY;
        if (Files.size(file) > 8192) throw new IOException("Playtime record is too large");
        try {
            JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (json.get("version").getAsInt() != 1) throw new IOException("Unsupported playtime version");
            return new PlaySessionClock.Saved(json.get("totalMillis").getAsLong(), json.get("lastSeenMillis").getAsLong(),
                    json.get("lastLogoutMillis").getAsLong(), json.get("active").getAsBoolean());
        } catch (RuntimeException error) { throw new IOException("Invalid playtime record; original kept", error); }
    }

    public void save(UUID player, PlaySessionClock.Saved saved) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("version", 1);
        json.addProperty("totalMillis", saved.totalMillis());
        json.addProperty("lastSeenMillis", saved.lastSeenMillis());
        json.addProperty("lastLogoutMillis", saved.lastLogoutMillis());
        json.addProperty("active", saved.active());
        ConversationFileWriter.write(file(player), gson.toJson(json));
    }

    private Path file(UUID player) { return directory.resolve(player + ".json"); }
}
