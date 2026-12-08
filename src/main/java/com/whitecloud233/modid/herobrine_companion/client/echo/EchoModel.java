package com.whitecloud233.modid.herobrine_companion.client.echo;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.whitecloud233.modid.herobrine_companion.client.echo.EchoAnimationAssets.Channels;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Cached Bedrock cube mesh, with the source's pivots, split limbs, UVs and bow strings intact. */
public final class EchoModel {
    private record Quad(float[] vertices, float[] uv, Vector3f normal, boolean outer) { }
    private record Bone(String name, int parent, Vector3f pivot, Vector3f rotation, List<Quad> quads) { }
    private static final int[][] FACES = {{0, 3, 2, 1}, {5, 6, 7, 4}, {4, 7, 3, 0}, {1, 2, 6, 5}, {3, 7, 6, 2}, {4, 0, 1, 5}};
    private static final String[] SIDES = {"north", "south", "east", "west", "up", "down"};
    private static final int[][] CORNERS = {{0, 0, 0}, {1, 0, 0}, {1, 1, 0}, {0, 1, 0}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}};
    public static final Matrix4f TO_MODEL = new Matrix4f().translation(0, 1.5f, 0).scale(1 / 16f, -1 / 16f, 1 / 16f);
    private final Bone[] bones;
    private EchoModel(Bone[] bones) { this.bones = bones; }

    static EchoModel[] parse(JsonObject document) {
        var geometries = document.getAsJsonArray("minecraft:geometry");
        EchoModel[] result = new EchoModel[geometries.size()];
        for (int k = 0; k < result.length; k++) {
            var geometry = geometries.get(k).getAsJsonObject();
            var description = geometry.getAsJsonObject("description");
            float width = description.get("texture_width").getAsFloat(), height = description.get("texture_height").getAsFloat();
            var raw = geometry.getAsJsonArray("bones");
            Bone[] bones = new Bone[raw.size()];
            Map<String, Integer> indices = new HashMap<>();
            for (int i = 0; i < raw.size(); i++) indices.put(raw.get(i).getAsJsonObject().get("name").getAsString(), i);
            for (int i = 0; i < raw.size(); i++) {
                var bone = raw.get(i).getAsJsonObject();
                List<Quad> quads = new ArrayList<>();
                if (bone.has("cubes")) for (var cube : bone.getAsJsonArray("cubes")) quads.addAll(cube(cube.getAsJsonObject(), width, height));
                bones[i] = new Bone(bone.get("name").getAsString(), bone.has("parent") ? indices.get(bone.get("parent").getAsString()) : -1,
                        EchoAnimationAssets.vector(bone, "pivot", 0), EchoAnimationAssets.vector(bone, "rotation", 0), List.copyOf(quads));
            }
            result[k] = new EchoModel(bones);
        }
        return result;
    }

    private static List<Quad> cube(JsonObject cube, float width, float height) {
        Vector3f origin = EchoAnimationAssets.vector(cube, "origin", 0), size = EchoAnimationAssets.vector(cube, "size", 0);
        float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0;
        origin.sub(inflate, inflate, inflate); size.add(2 * inflate, 2 * inflate, 2 * inflate);
        Matrix4f transform = transform(EchoAnimationAssets.vector(cube, "pivot", 0), EchoAnimationAssets.vector(cube, "rotation", 0), new Vector3f(), new Vector3f(1));
        Vector3f[] points = new Vector3f[8];
        for (int i = 0; i < points.length; i++) points[i] = transform.transformPosition(new Vector3f(origin).add(size.x * CORNERS[i][0], size.y * CORNERS[i][1], size.z * CORNERS[i][2]));
        List<Quad> result = new ArrayList<>();
        JsonObject uv = cube.getAsJsonObject("uv");
        boolean mirror = cube.has("mirror") && cube.get("mirror").getAsBoolean();
        for (int i = 0; i < FACES.length; i++) {
            if (!uv.has(SIDES[i])) continue;
            var face = uv.getAsJsonObject(SIDES[i]); var at = face.getAsJsonArray("uv"); var extent = face.getAsJsonArray("uv_size");
            float u = at.get(0).getAsFloat() / width, v = at.get(1).getAsFloat() / height;
            float w = extent.get(0).getAsFloat() / width, h = extent.get(1).getAsFloat() / height;
            float[] coords = {u, v + h, u, v, u + w, v, u + w, v + h};
            float[] vertices = new float[12];
            for (int j = 0; j < 4; j++) {
                var p = points[FACES[i][mirror ? 3 - j : j]];
                vertices[j * 3] = p.x; vertices[j * 3 + 1] = p.y; vertices[j * 3 + 2] = p.z;
            }
            Vector3f normal = new Vector3f(points[FACES[i][1]]).sub(points[FACES[i][0]])
                    .cross(new Vector3f(points[FACES[i][2]]).sub(points[FACES[i][0]])).normalize();
            if (Float.isFinite(normal.x)) result.add(new Quad(vertices, coords, normal, inflate > 0));
        }
        return result;
    }

    private static Matrix4f transform(Vector3f pivot, Vector3f rotation, Vector3f position, Vector3f scale) {
        float rad = (float) Math.PI / 180;
        return new Matrix4f().translation(pivot.x + position.x, pivot.y + position.y, pivot.z + position.z)
                .rotateZYX(-rotation.z * rad, rotation.y * rad, -rotation.x * rad).scale(scale).translate(-pivot.x, -pivot.y, -pivot.z);
    }

    static boolean isBowStringBone(String name) {
        return name.endsWith("string_upper") || name.endsWith("string_lower");
    }

    public Map<String, Matrix4f> matrices(Map<String, Channels> pose, float draw, float facing, boolean firstPerson) {
        Map<String, Matrix4f> result = new HashMap<>();
        Matrix4f[] matrices = new Matrix4f[bones.length];
        for (int i = 0; i < bones.length; i++) {
            Bone bone = bones[i];
            Channels channels = pose.get(bone.name);
            Vector3f rotation = channels == null ? new Vector3f(bone.rotation) : new Vector3f(channels.rotation());
            Vector3f position = channels == null ? new Vector3f() : new Vector3f(channels.position());
            Vector3f scale = channels == null ? new Vector3f(1) : new Vector3f(channels.scale());
            if (bone.name.equals("echo_archer_combat_facing")) rotation.y += facing;
            if (bone.name.equals("echo_archer_fp_root_view")) { position.set(0, 3, -6); rotation.set(0, 180, 0); }
            if (isBowStringBone(bone.name)) {
                boolean upper = bone.name.endsWith("upper");
                double dy = upper ? -10.193482473140135 : 5.806517526859866;
                double dz = Math.max(0, Math.min(34, draw)) - (upper ? 2.884266098758678 : 3.0313237305238796);
                rotation.set((float) -Math.toDegrees(Math.atan2(dz, dy)), 0, 0);
                scale.set((float) (Math.hypot(dy, dz) / 16));
            }
            Matrix4f local = transform(bone.pivot, rotation, position, scale);
            matrices[i] = bone.parent < 0 ? local : new Matrix4f(matrices[bone.parent]).mul(local);
            result.put(bone.name, matrices[i]);
        }
        return result;
    }

    public void render(PoseStack stack, VertexConsumer buffer, Map<String, Matrix4f> matrices, int light, int overlay,
                       float red, float green, float blue, float alpha, BiPredicate<String, Boolean> visible) {
        Matrix4f prefix = new Matrix4f(stack.last().pose()).mul(TO_MODEL);
        Vector3f point = new Vector3f(), normal = new Vector3f();
        for (Bone bone : bones) {
            if (bone.quads.isEmpty()) continue;
            Matrix4f matrix = new Matrix4f(prefix).mul(matrices.get(bone.name));
            Matrix3f normals = matrix.normal(new Matrix3f());
            for (Quad quad : bone.quads) {
                if (!visible.test(bone.name, quad.outer)) continue;
                normals.transform(quad.normal, normal).normalize();
                for (int j = 3; j >= 0; j--) { // Y-up -> vanilla Y-down reverses the source face winding.
                    matrix.transformPosition(quad.vertices[j * 3], quad.vertices[j * 3 + 1], quad.vertices[j * 3 + 2], point);
                    buffer.vertex(point.x, point.y, point.z).color(red, green, blue, alpha).uv(quad.uv[j * 2], quad.uv[j * 2 + 1])
                            .overlayCoords(overlay).uv2(light).normal(normal.x, normal.y, normal.z).endVertex();
                }
            }
        }
    }
}
