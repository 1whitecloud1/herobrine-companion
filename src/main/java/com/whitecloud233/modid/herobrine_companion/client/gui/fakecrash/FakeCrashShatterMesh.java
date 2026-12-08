package com.whitecloud233.modid.herobrine_companion.client.gui.fakecrash;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/**
 * Pure-math Voronoi glass fracture generator and deterministic 3D rigid-body shatter kinematics.
 * Keeps no OpenGL or Minecraft dependencies so unit checks can verify geometry and physics directly.
 */
public final class FakeCrashShatterMesh {
    public static final float IMPACT_1_TICK = 430.0F;
    public static final float IMPACT_2_TICK = 460.0F;
    public static final float IMPACT_3_TICK = 465.0F;
    public static final float SHATTER_TICK = 490.0F;

    /** Exact distance from camera where tan(fovY / 2) == 0.5 maps [-aspect, +aspect] x [-1, +1] to NDC [-1, +1]. */
    public static final float REST_Z = -2.0F;
    public static final float FOV_Y_RADIANS = (float) (2.0 * Math.atan(0.5));
    private static final float NEAR_FADE_END = -0.22F;
    private static final float NEAR_FADE_START = -0.58F;
    private static final float DRAG = 0.55F;
    private static final float GRAVITY = 2.75F;

    private final List<Shard> shards;
    private final List<ShardFrame> scratchOrder;

    private FakeCrashShatterMesh(List<Shard> shards) {
        this.shards = List.copyOf(shards);
        this.scratchOrder = new ArrayList<>(shards.size());
        for (Shard shard : shards) {
            this.scratchOrder.add(new ShardFrame(shard));
        }
    }

    public static FakeCrashShatterMesh create(long seed) {
        Random rand = new Random(seed);
        List<Pt> sites = generateSites(rand);
        List<Shard> shards = new ArrayList<>(sites.size());

        for (int i = 0; i < sites.size(); i++) {
            Pt site = sites.get(i);
            List<Pt> poly = initialUnitSquare();
            for (int j = 0; j < sites.size(); j++) {
                if (i == j) {
                    continue;
                }
                Pt other = sites.get(j);
                float mx = 0.5F * (site.x + other.x);
                float my = 0.5F * (site.y + other.y);
                float dx = other.x - site.x;
                float dy = other.y - site.y;
                poly = clipHalfPlane(poly, mx, my, dx, dy);
                if (poly.size() < 3) {
                    break;
                }
            }
            poly = cleanPolygon(poly);
            if (poly.size() < 3) {
                continue;
            }
            float area = polygonArea(poly);
            if (area < 1.0e-6F) {
                continue;
            }
            Pt centroid = polygonCentroid(poly, area);
            shards.add(buildShard(poly, centroid, area, rand));
        }
        return new FakeCrashShatterMesh(shards);
    }

    public int shardCount() {
        return shards.size();
    }

    public List<Shard> shards() {
        return shards;
    }

    /**
     * Emits all shards in back-to-front painter's order (far Z to near Z) as triangle fans
     * from each shard's centroid to its boundary edges.
     */
    public void emitTriangles(float timeTicks, float aspect, VertexSink sink) {
        float safeAspect = Math.max(0.1F, aspect);
        float shatterSec = Math.max(0.0F, (timeTicks - SHATTER_TICK) / 20.0F);
        boolean shattering = shatterSec > 0.0F;

        for (ShardFrame frame : scratchOrder) {
            frame.update(timeTicks, shatterSec, safeAspect);
        }
        if (shattering) {
            scratchOrder.sort(Comparator.comparingDouble(frame -> frame.worldCz));
        }

        for (ShardFrame frame : scratchOrder) {
            // Before shatter, frame.alpha encodes crack reveal weight (0 = intact glass, must still render).
            if (shattering && frame.alpha <= 0.002F) {
                continue;
            }
            Shard shard = frame.shard;
            float r = clamp01(frame.nx * 0.5F + 0.5F);
            float g = clamp01(frame.ny * 0.5F + 0.5F);
            float a = clamp01(frame.alpha);

            int n = shard.vx.length;
            float cu = shard.cx;
            float cv = 1.0F - shard.cy;

            for (int k = 0; k < n; k++) {
                int next = (k + 1) % n;
                sink.vertex(frame.worldCx, frame.worldCy, frame.worldCz, r, g, 0.0F, a, cu, cv);
                sink.vertex(frame.px[k], frame.py[k], frame.pz[k], r, g, 1.0F, a, shard.vx[k], 1.0F - shard.vy[k]);
                sink.vertex(frame.px[next], frame.py[next], frame.pz[next], r, g, 1.0F, a, shard.vx[next], 1.0F - shard.vy[next]);
            }
        }
    }

    private static List<Pt> generateSites(Random rand) {
        List<Pt> sites = new ArrayList<>(140);
        // Cluster jagged radial rings around the three impact centers
        addClusterSites(sites, rand, 0.50F, 0.50F, 36, 0.025F, 0.22F, 0.026F);
        addClusterSites(sites, rand, 0.56F, 0.44F, 24, 0.030F, 0.24F, 0.028F);
        addClusterSites(sites, rand, 0.42F, 0.55F, 24, 0.030F, 0.24F, 0.028F);

        // Coarse jittered grid across outer screen regions
        int cols = 7;
        int rows = 5;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                float sx = (col + 0.18F + rand.nextFloat() * 0.64F) / cols;
                float sy = (row + 0.18F + rand.nextFloat() * 0.64F) / rows;
                addIfSeparated(sites, sx, sy, 0.042F);
            }
        }
        return sites;
    }

    private static void addClusterSites(List<Pt> sites, Random rand, float cx, float cy,
                                        int count, float minR, float maxR, float minSep) {
        for (int i = 0; i < count; i++) {
            float angle = (float) ((i + rand.nextFloat() * 0.85F) * (Math.PI * 2.0 / Math.max(1, count / 3)));
            float radiusFrac = rand.nextFloat();
            float r = minR + (maxR - minR) * (radiusFrac * radiusFrac * 0.55F + radiusFrac * 0.45F);
            float sx = clamp(cx + (float) Math.cos(angle) * r, 0.015F, 0.985F);
            float sy = clamp(cy + (float) Math.sin(angle) * r, 0.015F, 0.985F);
            addIfSeparated(sites, sx, sy, minSep);
        }
    }

    private static void addIfSeparated(List<Pt> sites, float x, float y, float minSep) {
        float minSq = minSep * minSep;
        for (Pt existing : sites) {
            float dx = existing.x - x;
            float dy = existing.y - y;
            if (dx * dx + dy * dy < minSq) {
                return;
            }
        }
        sites.add(new Pt(x, y));
    }

    private static Shard buildShard(List<Pt> poly, Pt centroid, float area, Random rand) {
        int n = poly.size();
        float[] vx = new float[n];
        float[] vy = new float[n];
        for (int i = 0; i < n; i++) {
            vx[i] = poly.get(i).x;
            vy[i] = poly.get(i).y;
        }

        float d1 = dist(centroid.x, centroid.y, 0.50F, 0.50F);
        float d2 = dist(centroid.x, centroid.y, 0.56F, 0.44F);
        float d3 = dist(centroid.x, centroid.y, 0.42F, 0.55F);
        float t1 = IMPACT_1_TICK + d1 * 44.0F;
        float t2 = IMPACT_2_TICK + d2 * 40.0F;
        float t3 = IMPACT_3_TICK + d3 * 40.0F;
        float revealTick = Math.min(487.0F, Math.min(t1, Math.min(t2, t3)));

        float staticNx = (rand.nextFloat() * 2.0F - 1.0F) * 0.28F;
        float staticNy = (rand.nextFloat() * 2.0F - 1.0F) * 0.28F;

        float dirX = centroid.x - 0.50F;
        float dirY = centroid.y - 0.50F;
        float radialDist = (float) Math.hypot(dirX, dirY);
        if (radialDist < 1.0e-4F) {
            double ang = rand.nextDouble() * Math.PI * 2.0;
            dirX = (float) Math.cos(ang);
            dirY = (float) Math.sin(ang);
        } else {
            dirX /= radialDist;
            dirY /= radialDist;
        }

        float centerBias = Math.max(0.0F, 1.0F - radialDist / 0.65F);
        float burst = 0.65F + rand.nextFloat() * 0.85F + centerBias * 0.65F;
        float velX = dirX * burst + (rand.nextFloat() - 0.5F) * 0.45F;
        // Screen Y points down, 3D view Y points up
        float velY = -dirY * burst + 0.35F + rand.nextFloat() * 0.75F;
        float velZ = 0.28F + centerBias * 2.05F + rand.nextFloat() * 0.72F;

        float ax = rand.nextFloat() * 2.0F - 1.0F;
        float ay = rand.nextFloat() * 2.0F - 1.0F;
        float az = (rand.nextFloat() * 2.0F - 1.0F) * 0.7F;
        float axisLen = (float) Math.hypot(ax, Math.hypot(ay, az));
        if (axisLen < 1.0e-4F) {
            ax = 1.0F;
            ay = 0.0F;
            az = 0.0F;
        } else {
            ax /= axisLen;
            ay /= axisLen;
            az /= axisLen;
        }
        float angVel = (3.2F + centerBias * 5.6F + rand.nextFloat() * 2.4F) * (rand.nextBoolean() ? 1.0F : -1.0F);

        return new Shard(vx, vy, centroid.x, centroid.y, area, revealTick,
                staticNx, staticNy, velX, velY, velZ, ax, ay, az, angVel);
    }

    private static List<Pt> initialUnitSquare() {
        List<Pt> square = new ArrayList<>(4);
        square.add(new Pt(0.0F, 0.0F));
        square.add(new Pt(1.0F, 0.0F));
        square.add(new Pt(1.0F, 1.0F));
        square.add(new Pt(0.0F, 1.0F));
        return square;
    }

    private static List<Pt> clipHalfPlane(List<Pt> poly, float mx, float my, float dx, float dy) {
        if (poly.isEmpty()) {
            return poly;
        }
        List<Pt> out = new ArrayList<>(poly.size() + 1);
        Pt prev = poly.get(poly.size() - 1);
        float prevVal = (prev.x - mx) * dx + (prev.y - my) * dy;
        boolean prevIn = prevVal <= 0.0F;

        for (Pt curr : poly) {
            float currVal = (curr.x - mx) * dx + (curr.y - my) * dy;
            boolean currIn = currVal <= 0.0F;
            if (currIn != prevIn) {
                float denom = prevVal - currVal;
                float t = Math.abs(denom) < 1.0e-12F ? 0.5F : prevVal / denom;
                t = clamp01(t);
                out.add(new Pt(prev.x + (curr.x - prev.x) * t, prev.y + (curr.y - prev.y) * t));
            }
            if (currIn) {
                out.add(curr);
            }
            prev = curr;
            prevVal = currVal;
            prevIn = currIn;
        }
        return out;
    }

    private static List<Pt> cleanPolygon(List<Pt> poly) {
        if (poly.size() < 3) {
            return List.of();
        }
        List<Pt> cleaned = new ArrayList<>(poly.size());
        for (Pt pt : poly) {
            if (cleaned.isEmpty()) {
                cleaned.add(pt);
            } else {
                Pt last = cleaned.get(cleaned.size() - 1);
                if (distSq(last.x, last.y, pt.x, pt.y) > 1.0e-9F) {
                    cleaned.add(pt);
                }
            }
        }
        if (cleaned.size() >= 2 && distSq(cleaned.get(0).x, cleaned.get(0).y,
                cleaned.get(cleaned.size() - 1).x, cleaned.get(cleaned.size() - 1).y) <= 1.0e-9F) {
            cleaned.remove(cleaned.size() - 1);
        }
        return cleaned;
    }

    private static float polygonArea(List<Pt> poly) {
        double sum = 0.0;
        int n = poly.size();
        for (int i = 0; i < n; i++) {
            Pt a = poly.get(i);
            Pt b = poly.get((i + 1) % n);
            sum += (double) a.x * b.y - (double) b.x * a.y;
        }
        return (float) (Math.abs(sum) * 0.5);
    }

    private static Pt polygonCentroid(List<Pt> poly, float area) {
        double cx = 0.0;
        double cy = 0.0;
        double factor = 0.0;
        int n = poly.size();
        for (int i = 0; i < n; i++) {
            Pt a = poly.get(i);
            Pt b = poly.get((i + 1) % n);
            double cross = (double) a.x * b.y - (double) b.x * a.y;
            cx += (a.x + b.x) * cross;
            cy += (a.y + b.y) * cross;
            factor += cross;
        }
        if (Math.abs(factor) < 1.0e-9) {
            float sx = 0.0F;
            float sy = 0.0F;
            for (Pt pt : poly) {
                sx += pt.x;
                sy += pt.y;
            }
            return new Pt(sx / n, sy / n);
        }
        double inv = 1.0 / (3.0 * factor);
        return new Pt((float) (cx * inv), (float) (cy * inv));
    }

    private static float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x2 - x1, y2 - y1);
    }

    private static float distSq(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        return dx * dx + dy * dy;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float clamp01(float value) {
        return clamp(value, 0.0F, 1.0F);
    }

    private record Pt(float x, float y) {
    }

    @FunctionalInterface
    public interface VertexSink {
        void vertex(float x, float y, float z, float r, float g, float b, float a, float u, float v);
    }

    public static final class Shard {
        public final float[] vx;
        public final float[] vy;
        public final float cx;
        public final float cy;
        public final float area;
        public final float revealTick;
        public final float staticNx;
        public final float staticNy;
        public final float velX;
        public final float velY;
        public final float velZ;
        public final float axisX;
        public final float axisY;
        public final float axisZ;
        public final float angVel;

        private Shard(float[] vx, float[] vy, float cx, float cy, float area, float revealTick,
                      float staticNx, float staticNy, float velX, float velY, float velZ,
                      float axisX, float axisY, float axisZ, float angVel) {
            this.vx = vx;
            this.vy = vy;
            this.cx = cx;
            this.cy = cy;
            this.area = area;
            this.revealTick = revealTick;
            this.staticNx = staticNx;
            this.staticNy = staticNy;
            this.velX = velX;
            this.velY = velY;
            this.velZ = velZ;
            this.axisX = axisX;
            this.axisY = axisY;
            this.axisZ = axisZ;
            this.angVel = angVel;
        }
    }

    private static final class ShardFrame {
        final Shard shard;
        final float[] px;
        final float[] py;
        final float[] pz;
        float worldCx;
        float worldCy;
        float worldCz;
        float nx;
        float ny;
        float alpha;

        ShardFrame(Shard shard) {
            this.shard = shard;
            int n = shard.vx.length;
            this.px = new float[n];
            this.py = new float[n];
            this.pz = new float[n];
        }

        void update(float timeTicks, float shatterSec, float aspect) {
            float restCx = (shard.cx * 2.0F - 1.0F) * aspect;
            float restCy = 1.0F - shard.cy * 2.0F;

            if (shatterSec <= 0.0F) {
                worldCx = restCx;
                worldCy = restCy;
                worldCz = REST_Z;
                nx = shard.staticNx;
                ny = shard.staticNy;
                alpha = clamp01((timeTicks - shard.revealTick) / 3.5F);
                int n = shard.vx.length;
                for (int i = 0; i < n; i++) {
                    px[i] = (shard.vx[i] * 2.0F - 1.0F) * aspect;
                    py[i] = 1.0F - shard.vy[i] * 2.0F;
                    pz[i] = REST_Z;
                }
                return;
            }

            float damp = (float) ((1.0 - Math.exp(-DRAG * shatterSec)) / DRAG);
            worldCx = restCx + shard.velX * damp;
            worldCy = restCy + shard.velY * damp - 0.5F * GRAVITY * shatterSec * shatterSec;
            worldCz = REST_Z + shard.velZ * damp;

            if (worldCz >= NEAR_FADE_END) {
                alpha = 0.0F;
                return;
            }
            float nearFade = worldCz > NEAR_FADE_START
                    ? (NEAR_FADE_END - worldCz) / (NEAR_FADE_END - NEAR_FADE_START)
                    : 1.0F;
            alpha = clamp01(nearFade);

            float theta = shard.angVel * shatterSec;
            float c = (float) Math.cos(theta);
            float s = (float) Math.sin(theta);
            float omc = 1.0F - c;

            float kx = shard.axisX;
            float ky = shard.axisY;
            float kz = shard.axisZ;

            nx = ky * s + kx * kz * omc;
            ny = -kx * s + ky * kz * omc;

            int n = shard.vx.length;
            for (int i = 0; i < n; i++) {
                float lx = (shard.vx[i] * 2.0F - 1.0F) * aspect - restCx;
                float ly = (1.0F - shard.vy[i] * 2.0F) - restCy;
                float kDotL = kx * lx + ky * ly;
                px[i] = worldCx + lx * c + (-kz * ly) * s + kx * kDotL * omc;
                py[i] = worldCy + ly * c + (kz * lx) * s + ky * kDotL * omc;
                pz[i] = worldCz + (kx * ly - ky * lx) * s + kz * kDotL * omc;
            }
        }
    }
}
