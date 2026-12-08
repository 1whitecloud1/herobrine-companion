package com.whitecloud233.modid.herobrine_companion.client.echo;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.whitecloud233.modid.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoArcherClips;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

/** Numeric Bedrock keyframes; no Bedrock engine or optional animation library is required. */
public final class EchoAnimationAssets {
    public record Channels(Vector3f rotation, Vector3f position, Vector3f scale) {
        public static final Channels IDENTITY = new Channels(new Vector3f(), new Vector3f(), new Vector3f(1));
        public Channels blend(Channels other, float weight) {
            return new Channels(new Vector3f(rotation).lerp(other.rotation, weight),
                    new Vector3f(position).lerp(other.position, weight), new Vector3f(scale).lerp(other.scale, weight));
        }
    }
    private record Key(float time, Vector3f value) { }
    private record Track(Key[] keys) {
        Vector3f at(double time) {
            if (time <= keys[0].time) return new Vector3f(keys[0].value);
            for (int i = 1; i < keys.length; i++) if (time <= keys[i].time) {
                float a = (float) ((time - keys[i - 1].time) / (keys[i].time - keys[i - 1].time));
                return new Vector3f(keys[i - 1].value).lerp(keys[i].value, a);
            }
            return new Vector3f(keys[keys.length - 1].value);
        }
    }
    private record BoneTrack(Track rotation, Track position, Track scale) {
        Channels at(double time) { return new Channels(rotation.at(time), position.at(time), scale.at(time)); }
    }
    private static final Map<Integer, Map<String, BoneTrack>> ANIMATIONS = new HashMap<>();
    private static final Map<String, EchoModel[]> MODELS = new HashMap<>();
    private EchoAnimationAssets() { }
    public static void clear() { ANIMATIONS.clear(); MODELS.clear(); }
    public static EchoModel model(String name, int variant) {
        return MODELS.computeIfAbsent(name, n -> EchoModel.parse(read("geometry/" + n + ".geo.json")))[variant];
    }
    public static Map<String, Channels> sample(int clip, double time) {
        Map<String, Channels> result = new HashMap<>();
        ANIMATIONS.computeIfAbsent(clip, EchoAnimationAssets::animation).forEach((name, track) -> result.put(name, track.at(time)));
        return result;
    }
    private static Map<String, BoneTrack> animation(int clip) {
        var info = EchoArcherClips.get(clip);
        String file = info.name().substring(info.name().lastIndexOf('.') + 1);
        JsonObject animation = read("animations/" + file + ".animation.json").getAsJsonObject("animations").getAsJsonObject(info.name());
        return parse(animation);
    }
    static Map<String, Channels> sampleDocument(JsonObject animation, double time) {
        Map<String, Channels> result = new HashMap<>();
        parse(animation).forEach((name, track) -> result.put(name, track.at(time)));
        return result;
    }
    private static Map<String, BoneTrack> parse(JsonObject animation) {
        Map<String, BoneTrack> tracks = new HashMap<>();
        animation.getAsJsonObject("bones").entrySet().forEach(entry -> {
            JsonObject bone = entry.getValue().getAsJsonObject();
            tracks.put(entry.getKey(), new BoneTrack(track(bone.get("rotation"), 0), track(bone.get("position"), 0), track(bone.get("scale"), 1)));
        });
        return tracks;
    }
    private static Track track(JsonElement raw, float fallback) {
        if (raw == null) return new Track(new Key[]{new Key(0, new Vector3f(fallback))});
        if (!raw.isJsonObject()) return new Track(new Key[]{new Key(0, vector(raw))});
        Key[] keys = raw.getAsJsonObject().entrySet().stream().map(entry -> new Key(Float.parseFloat(entry.getKey()), vector(entry.getValue())))
                .sorted(java.util.Comparator.comparingDouble(Key::time)).toArray(Key[]::new);
        return new Track(keys);
    }
    static Vector3f vector(JsonElement raw) {
        if (raw.isJsonPrimitive()) return new Vector3f(raw.getAsFloat());
        var a = raw.getAsJsonArray(); return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }
    static Vector3f vector(JsonObject raw, String name, float fallback) {
        return raw.has(name) ? vector(raw.get(name)) : new Vector3f(fallback);
    }
    private static JsonObject read(String path) {
        var id = new ResourceLocation(HerobrineCompanion.MODID, "echo_bow/" + path);
        try (var reader = Minecraft.getInstance().getResourceManager().openAsReader(id)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException error) { throw new IllegalStateException("Cannot load " + id, error); }
    }
}
