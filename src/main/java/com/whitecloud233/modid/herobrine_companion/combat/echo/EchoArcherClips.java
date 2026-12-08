package com.whitecloud233.modid.herobrine_companion.combat.echo;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Authored clip timing shared by server actions and client playback. */
public final class EchoArcherClips {
    public record Clip(int id, String name, double length, double start, double fire,
                       double end, double chain, boolean loop, double[][] draw) { }
    private static final Clip[] CLIPS = read();
    private EchoArcherClips() { }
    public static Clip get(int id) {
        if (id < 1 || id > CLIPS.length) throw new IllegalArgumentException("clip");
        return CLIPS[id - 1];
    }
    private static Clip[] read() {
        try (var reader = new InputStreamReader(Objects.requireNonNull(EchoArcherClips.class.getResourceAsStream(
                "/assets/herobrine_companion/echo_bow/clips.json")), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Clip[].class);
        } catch (Exception error) { throw new IllegalStateException("Cannot load echo archer timings", error); }
    }
}
