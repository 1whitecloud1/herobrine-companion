package com.whitecloud233.herobrine_companion.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

import java.util.Set;

/** A normal model cube with explicit face UVs and an optional baked-in plate rotation. */
final class HeroSkinCube extends ModelPart.Cube {
    private static final int[][] FACES = {{5, 4, 0, 1}, {2, 3, 7, 6}, {0, 4, 7, 3},
            {1, 0, 3, 2}, {5, 1, 2, 6}, {4, 5, 6, 7}};
    private static final float[][] NORMALS = {{0, -1, 0}, {0, 1, 0}, {-1, 0, 0},
            {0, 0, -1}, {1, 0, 0}, {0, 0, 1}};
    private final float[][] points = new float[8][3];
    private final float[][] normals = new float[6][3];
    private final float[][] uv;

    HeroSkinCube(float x, float y, float z, float width, float height, float depth,
                 float pad, float angle, float[][] uv) {
        super(0, 0, x, y, z, width, height, depth, pad, pad, pad, false, 64, 64, Set.of());
        this.uv = uv;
        float[] xs = {x - pad, x + width + pad};
        float[] ys = {y - pad, y + height + pad};
        float[] zs = {z - pad, z + depth + pad};
        int[][] corners = {{0, 0, 0}, {1, 0, 0}, {1, 1, 0}, {0, 1, 0},
                {0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}};
        float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
        for (int i = 0; i < corners.length; i++) {
            float py = ys[corners[i][1]], pz = zs[corners[i][2]];
            points[i][0] = xs[corners[i][0]];
            points[i][1] = cos * py - sin * pz;
            points[i][2] = sin * py + cos * pz;
        }
        for (int i = 0; i < normals.length; i++) {
            normals[i][0] = NORMALS[i][0];
            normals[i][1] = cos * NORMALS[i][1] - sin * NORMALS[i][2];
            normals[i][2] = sin * NORMALS[i][1] + cos * NORMALS[i][2];
        }
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        Vector3f transformed = new Vector3f();
        for (int face = 0; face < FACES.length; face++) {
            float[] rect = uv[face], normal = normals[face];
            pose.transformNormal(normal[0], normal[1], normal[2], transformed);
            float nx = transformed.x(), ny = transformed.y(), nz = transformed.z();
            for (int vertex = 0; vertex < 4; vertex++) {
                float[] point = points[FACES[face][vertex]];
                float u = vertex == 0 || vertex == 3 ? rect[2] : rect[0];
                float v = vertex < 2 ? rect[1] : rect[3];
                pose.pose().transformPosition(point[0] / 16, point[1] / 16, point[2] / 16, transformed);
                buffer.addVertex(transformed.x(), transformed.y(), transformed.z(), color, u / 64, v / 64,
                        overlay, light, nx, ny, nz);
            }
        }
    }
}
