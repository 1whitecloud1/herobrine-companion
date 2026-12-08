package com.whitecloud233.modid.herobrine_companion.client.gui.fakecrash;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java geometric and rigid-body kinematics verification for {@link FakeCrashShatterMesh}.
 */
public final class FakeCrashShatterChecks {

    private FakeCrashShatterChecks() {
    }

    public static void main(String[] args) {
        verifyDeterminismAndTopology();
        verifyPreShatterGeometry();
        verifyPostShatterKinematicsAndSorting();
        System.out.println("FakeCrashShatterChecks passed.");
    }

    private static void verifyDeterminismAndTopology() {
        long seed = 0x4845524F4252494EL;
        FakeCrashShatterMesh mesh = FakeCrashShatterMesh.create(seed);
        FakeCrashShatterMesh meshCopy = FakeCrashShatterMesh.create(seed);

        check(mesh.shardCount() > 60, "Expected > 60 shards, got " + mesh.shardCount());
        check(mesh.shards().size() == mesh.shardCount(), "shards().size() mismatch");
        check(meshCopy.shardCount() == mesh.shardCount(), "Seeded mesh generation must be deterministic");

        double totalArea = 0.0;
        float minReveal = Float.POSITIVE_INFINITY;
        float maxReveal = Float.NEGATIVE_INFINITY;

        for (int i = 0; i < mesh.shardCount(); i++) {
            FakeCrashShatterMesh.Shard shard = mesh.shards().get(i);
            FakeCrashShatterMesh.Shard copy = meshCopy.shards().get(i);

            check(shard.vx.length >= 3 && shard.vx.length == shard.vy.length,
                    "Invalid polygon vertex count on shard " + i);
            check(shard.vx.length == copy.vx.length, "Non-deterministic vertex count on shard " + i);

            check(Float.isFinite(shard.area) && shard.area > 0.0F, "Invalid shard area on shard " + i);
            check(Math.abs(shard.area - copy.area) < 1e-6F, "Non-deterministic area on shard " + i);
            totalArea += shard.area;

            check(shard.revealTick >= FakeCrashShatterMesh.IMPACT_1_TICK - 1e-4F
                            && shard.revealTick <= 487.5F,
                    "revealTick out of expected [430, 487.5] range: " + shard.revealTick);
            minReveal = Math.min(minReveal, shard.revealTick);
            maxReveal = Math.max(maxReveal, shard.revealTick);

            check(Float.isFinite(shard.cx) && shard.cx >= -1e-4F && shard.cx <= 1.0001F,
                    "Centroid x out of bounds: " + shard.cx);
            check(Float.isFinite(shard.cy) && shard.cy >= -1e-4F && shard.cy <= 1.0001F,
                    "Centroid y out of bounds: " + shard.cy);
            check(Float.isFinite(shard.staticNx) && Float.isFinite(shard.staticNy),
                    "Non-finite static normal on shard " + i);

            double axisLen = Math.sqrt(
                    shard.axisX * shard.axisX + shard.axisY * shard.axisY + shard.axisZ * shard.axisZ);
            check(Math.abs(axisLen - 1.0) < 1e-3, "Rotation axis not unit length: " + axisLen);

            verifyConvexPolygonAndArea(shard, i);
        }

        check(Math.abs(totalArea - 1.0) < 1e-4,
                "Expected watertight unit square coverage (area 1.0), got " + totalArea);
        check(maxReveal - minReveal > 5.0F,
                "Expected progressive revealTick spread across impacts, range was ["
                        + minReveal + ", " + maxReveal + "]");
    }

    private static void verifyConvexPolygonAndArea(FakeCrashShatterMesh.Shard shard, int index) {
        int n = shard.vx.length;
        double shoelace2 = 0.0;
        int sign = 0;

        for (int i = 0; i < n; i++) {
            float x0 = shard.vx[i];
            float y0 = shard.vy[i];
            float x1 = shard.vx[(i + 1) % n];
            float y1 = shard.vy[(i + 1) % n];
            float x2 = shard.vx[(i + 2) % n];
            float y2 = shard.vy[(i + 2) % n];

            check(Float.isFinite(x0) && Float.isFinite(y0), "Non-finite vertex on shard " + index);
            check(x0 >= -1e-4F && x0 <= 1.0001F && y0 >= -1e-4F && y0 <= 1.0001F,
                    "Vertex out of [0,1] bounds on shard " + index + ": (" + x0 + ", " + y0 + ")");

            shoelace2 += (double) x0 * y1 - (double) x1 * y0;

            double cross = (double) (x1 - x0) * (y2 - y1) - (double) (y1 - y0) * (x2 - x1);
            if (Math.abs(cross) > 1e-7) {
                int s = cross > 0 ? 1 : -1;
                if (sign == 0) {
                    sign = s;
                } else {
                    check(sign == s, "Shard " + index + " is not convex");
                }
            }
        }

        double computedArea = Math.abs(shoelace2) * 0.5;
        check(Math.abs(computedArea - shard.area) < 1e-4,
                "Shard " + index + " area mismatch: stored=" + shard.area + ", computed=" + computedArea);
    }

    private static void verifyPreShatterGeometry() {
        FakeCrashShatterMesh mesh = FakeCrashShatterMesh.create(1337L);
        float aspect = 16.0F / 9.0F;

        int expectedTriangles = 0;
        for (FakeCrashShatterMesh.Shard shard : mesh.shards()) {
            // Centroid triangle fan emits n triangles per n-sided polygon
            expectedTriangles += shard.vx.length;
        }

        for (float t : new float[]{100.0F, 450.0F, 489.0F}) {
            List<Vertex> vertices = collect(mesh, t, aspect);
            check(vertices.size() == expectedTriangles * 3,
                    "Expected " + (expectedTriangles * 3) + " vertices at t=" + t + ", got " + vertices.size());

            float minX = Float.POSITIVE_INFINITY;
            float maxX = Float.NEGATIVE_INFINITY;
            float minY = Float.POSITIVE_INFINITY;
            float maxY = Float.NEGATIVE_INFINITY;

            for (Vertex v : vertices) {
                v.checkFinite();
                check(Math.abs(v.z - FakeCrashShatterMesh.REST_Z) < 1e-5F,
                        "Pre-shatter vertex z should equal REST_Z at t=" + t + ", got " + v.z);
                check(v.u >= -1e-4F && v.u <= 1.0001F && v.v >= -1e-4F && v.v <= 1.0001F,
                        "UV out of bounds: (" + v.u + ", " + v.v + ")");
                minX = Math.min(minX, v.x);
                maxX = Math.max(maxX, v.x);
                minY = Math.min(minY, v.y);
                maxY = Math.max(maxY, v.y);
            }

            check(Math.abs(minX + aspect) < 1e-3F && Math.abs(maxX - aspect) < 1e-3F,
                    "Expected screen X coverage [-aspect, aspect] at t=" + t + ", got [" + minX + ", " + maxX + "]");
            check(Math.abs(minY + 1.0F) < 1e-3F && Math.abs(maxY - 1.0F) < 1e-3F,
                    "Expected screen Y coverage [-1, 1] at t=" + t + ", got [" + minY + ", " + maxY + "]");
        }
    }

    private static void verifyPostShatterKinematicsAndSorting() {
        FakeCrashShatterMesh mesh = FakeCrashShatterMesh.create(4242L);
        float aspect = 16.0F / 9.0F;

        int prevVisibleShards = mesh.shardCount() + 1;
        for (float t : new float[]{500.0F, 520.0F}) {
            List<Vertex> vertices = collect(mesh, t, aspect);
            check(vertices.size() % 3 == 0 && !vertices.isEmpty(),
                    "Expected non-empty triangle list at t=" + t);

            int rotatedTriangles = 0;
            int totalTriangles = 0;
            float minZ = Float.POSITIVE_INFINITY;
            float maxZ = Float.NEGATIVE_INFINITY;
            List<Float> shardCentroidZ = new ArrayList<>();

            // Shards are centroid-fan triangulated consecutively; a.z is each shard's exact worldCz.
            float currentV0x = Float.NaN;
            float currentV0y = Float.NaN;
            float currentV0z = Float.NaN;

            for (int tri = 0; tri < vertices.size(); tri += 3) {
                Vertex a = vertices.get(tri);
                Vertex b = vertices.get(tri + 1);
                Vertex c = vertices.get(tri + 2);
                a.checkFinite();
                b.checkFinite();
                c.checkFinite();

                totalTriangles++;
                minZ = Math.min(minZ, Math.min(a.z, Math.min(b.z, c.z)));
                maxZ = Math.max(maxZ, Math.max(a.z, Math.max(b.z, c.z)));

                boolean sameShard = Float.isFinite(currentV0x)
                        && Math.abs(a.x - currentV0x) < 1e-5F
                        && Math.abs(a.y - currentV0y) < 1e-5F
                        && Math.abs(a.z - currentV0z) < 1e-5F;
                if (!sameShard) {
                    currentV0x = a.x;
                    currentV0y = a.y;
                    currentV0z = a.z;
                    shardCentroidZ.add(a.z);
                }

                float ux = b.x - a.x;
                float uy = b.y - a.y;
                float uz = b.z - a.z;
                float vx = c.x - a.x;
                float vy = c.y - a.y;
                float vz = c.z - a.z;
                float nx = uy * vz - uz * vy;
                float ny = uz * vx - ux * vz;
                float nz = ux * vy - uy * vx;
                double nLen = Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (nLen > 1e-6) {
                    double absNz = Math.abs(nz / nLen);
                    if (absNz < 0.995) {
                        rotatedTriangles++;
                    }
                }
            }

            int minExpected = (t <= 505.0F) ? (mesh.shardCount() / 2) : 10;
            check(shardCentroidZ.size() <= prevVisibleShards && shardCentroidZ.size() >= minExpected,
                    "Unexpected visible shard count at t=" + t + ": " + shardCentroidZ.size());
            prevVisibleShards = shardCentroidZ.size();
            check(rotatedTriangles > totalTriangles / 2,
                    "Expected shards to rotate in 3D at t=" + t
                            + ", rotatedTriangles=" + rotatedTriangles + "/" + totalTriangles);
            check(maxZ - minZ > 0.05F,
                    "Expected 3D Z dispersion at t=" + t + ", got z range [" + minZ + ", " + maxZ + "]");

            for (int i = 1; i < shardCentroidZ.size(); i++) {
                check(shardCentroidZ.get(i - 1) <= shardCentroidZ.get(i) + 1e-5F,
                        "Shards not sorted far-to-near (ascending worldCz) at t=" + t
                                + " at index " + i + ": " + shardCentroidZ.get(i - 1) + " vs " + shardCentroidZ.get(i));
            }
            check(shardCentroidZ.get(0) < shardCentroidZ.get(shardCentroidZ.size() - 1) - 0.05F,
                    "Expected clear near/far spread across sorted shards at t=" + t);
        }
    }

    private static List<Vertex> collect(FakeCrashShatterMesh mesh, float timeTicks, float aspect) {
        List<Vertex> list = new ArrayList<>();
        mesh.emitTriangles(timeTicks, aspect,
                (x, y, z, r, g, b, a, u, v) -> list.add(new Vertex(x, y, z, r, g, b, a, u, v)));
        return list;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private record Vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v) {
        void checkFinite() {
            check(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z), "Non-finite position");
            check(Float.isFinite(r) && Float.isFinite(g) && Float.isFinite(b) && Float.isFinite(a), "Non-finite color");
            check(Float.isFinite(u) && Float.isFinite(v), "Non-finite UV");
        }
    }
}
