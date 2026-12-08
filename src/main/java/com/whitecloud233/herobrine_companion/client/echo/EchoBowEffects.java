package com.whitecloud233.herobrine_companion.client.echo;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.whitecloud233.herobrine_companion.HerobrineCompanion;
import com.whitecloud233.herobrine_companion.entity.projectile.EchoArrowEntity;
import com.whitecloud233.herobrine_companion.network.echo.EchoBowNetwork;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Continuous flight ribbons and the imported release/impact/landing shader effects. */
public final class EchoBowEffects {
    private record Wave(EchoBowNetwork.Effect data, double start) { }
    private record Segment(Vec3 start, Vec3 end, double time, double span, double path, int generation) { }
    private static final class Flight {
        final UUID id;
        Vec3 previous;
        double time, path;
        Flight(EchoArrowEntity arrow, Vec3 point, double now) { id = arrow.getUUID(); previous = point; time = now; }
    }
    private static final Deque<Wave> WAVES = new ArrayDeque<>();
    private static final Deque<Segment> SEGMENTS = new ArrayDeque<>();
    private static final Map<Integer, Flight> FLIGHTS = new HashMap<>();
    private static ShaderInstance trailShader, waveShader;
    private static ClientLevel level;
    private EchoBowEffects() { }
    public static void clear() { WAVES.clear(); SEGMENTS.clear(); FLIGHTS.clear(); level = null; }
    private static void level() {
        if (level != Minecraft.getInstance().level) { clear(); level = Minecraft.getInstance().level; }
    }
    public static void shaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "echo_bow_trail"),
                DefaultVertexFormat.POSITION_TEX), loaded -> trailShader = loaded);
        event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HerobrineCompanion.MODID, "echo_bow_wave"),
                DefaultVertexFormat.POSITION_TEX), loaded -> waveShader = loaded);
    }
    public static void receive(EchoBowNetwork.Effect packet) {
        level();
        if (level == null || !level.dimension().location().equals(packet.dimension()) || packet.kind() < 0 || packet.kind() > 2
                || packet.generation() < 0 || packet.generation() > 3 || !Float.isFinite(packet.radius()) || packet.radius() <= 0 || packet.radius() > 8) return;
        if (WAVES.size() >= 128) WAVES.removeFirst();
        WAVES.add(new Wave(packet, level.getGameTime()));
    }
    public static void render(RenderLevelStageEvent event) {
        level();
        if (level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = level.getGameTime() + partial;
        for (var entity : level.entitiesForRendering()) if (entity instanceof EchoArrowEntity arrow && !arrow.isRemoved()) {
            Vec3 point = arrow.getPosition(partial);
            Flight flight = FLIGHTS.get(arrow.getId());
            if (flight == null || !flight.id.equals(arrow.getUUID())) { FLIGHTS.put(arrow.getId(), new Flight(arrow, point, now)); continue; }
            double length = flight.previous.distanceTo(point);
            if (length > .015 && now > flight.time) {
                if (length < 12) {
                    SEGMENTS.add(new Segment(flight.previous, point, now, (now - flight.time) / 20, flight.path, arrow.generation()));
                    flight.path += length;
                }
                flight.previous = point; flight.time = now;
            }
        }
        FLIGHTS.entrySet().removeIf(entry -> now - entry.getValue().time > 12 || level.getEntity(entry.getKey()) == null);
        SEGMENTS.removeIf(segment -> now - segment.time > 10);
        WAVES.removeIf(wave -> now - wave.start >= life(wave.data.kind()) * 20);
        while (SEGMENTS.size() > 4096) SEGMENTS.removeFirst();
        if (trailShader == null || waveShader == null || SEGMENTS.isEmpty() && WAVES.isEmpty()) return;
        Vec3 camera = event.getCamera().getPosition();
        Matrix4f matrix = event.getPoseStack().last().pose();
        RenderSystem.enableDepthTest(); RenderSystem.depthMask(true); RenderSystem.disableCull(); RenderSystem.disableBlend();
        try {
            for (Segment segment : SEGMENTS) ribbon(segment, now, camera, matrix);
            for (Wave wave : WAVES) wave(wave, now, camera, matrix);
        } finally { RenderSystem.enableCull(); RenderSystem.enableBlend(); RenderSystem.defaultBlendFunc(); RenderSystem.depthMask(true); }
    }
    private static float life(int kind) { return kind == 0 ? .45f : kind == 1 ? .6f : .95f; }
    private static void uniforms(ShaderInstance shader, float age, float life, int generation, float shape, float path, float span, float extent) {
        RenderSystem.setShader(() -> shader);
        shader.safeGetUniform("EchoParams").set(age, life, (float) generation, 2f);
        shader.safeGetUniform("EchoShape").set(shape, path, span, 2f);
        shader.safeGetUniform("EchoExtent").set(extent);
    }
    private static void ribbon(Segment segment, double now, Vec3 camera, Matrix4f matrix) {
        Vec3 delta = segment.end.subtract(segment.start);
        double length = delta.length();
        if (length < .001) return;
        Vec3 direction = delta.scale(1 / length);
        Vec3 centre = segment.start.lerp(segment.end, .5);
        Vec3 side = direction.cross(camera.subtract(centre)).normalize();
        if (side.lengthSqr() < .001) side = direction.cross(new Vec3(0, 1, 0)).normalize();
        if (side.lengthSqr() < .001) side = new Vec3(1, 0, 0);
        double distance = camera.distanceTo(centre), near = Math.max(0, Math.min(1, (distance - .5) / 2.5));
        double width = .34 * (.15 + .85 * near * near * (3 - 2 * near));
        double overlap = Math.min(.34 * .9, length * .5) / length;
        float s0 = (float) -overlap, s1 = (float) (1 + overlap);
        Vec3 a = segment.start.add(delta.scale(s0)).subtract(camera), b = segment.start.add(delta.scale(s1)).subtract(camera);
        side = side.scale(width);
        uniforms(trailShader, (float) ((now - segment.time) / 20), .5f, segment.generation, (float) length,
                (float) segment.path, (float) segment.span, (float) width);
        quad(matrix, a.subtract(side), a.add(side), b.add(side), b.subtract(side), s0, s1);
    }
    private static void wave(Wave wave, double now, Vec3 camera, Matrix4f matrix) {
        var data = wave.data;
        float age = (float) ((now - wave.start) / 20), t = age / life(data.kind());
        Vec3 centre = data.position();
        if (data.kind() == 0) centre = centre.add(data.direction().normalize().scale(1.3 + 1.6 * t));
        Vec3 normal = data.kind() == 0 ? data.direction().normalize() : camera.subtract(centre).normalize();
        Vec3 right = new Vec3(0, 1, 0).cross(normal).normalize();
        if (right.lengthSqr() < .001) right = new Vec3(1, 0, 0).cross(normal).normalize();
        Vec3 up = normal.cross(right).normalize();
        float extent = data.radius();
        if (data.kind() < 2) {
            double near = Math.max(0, Math.min(1, (camera.distanceTo(centre) - .6) / 2.4));
            extent *= (float) (.35 + .65 * near * near * (3 - 2 * near));
        }
        right = right.scale(extent); up = up.scale(extent); centre = centre.subtract(camera);
        uniforms(waveShader, age, life(data.kind()), data.generation(), data.kind(), 0, 0, extent);
        quad(matrix, centre.subtract(right).subtract(up), centre.subtract(right).add(up), centre.add(right).add(up), centre.add(right).subtract(up), 0, 1);
    }
    private static void quad(Matrix4f matrix, Vec3 a, Vec3 b, Vec3 c, Vec3 d, float u0, float u1) {
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        vertex(buffer, matrix, a, u0, 0); vertex(buffer, matrix, b, u0, 1);
        vertex(buffer, matrix, c, u1, 1); vertex(buffer, matrix, d, u1, 0);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
    private static void vertex(BufferBuilder b, Matrix4f m, Vec3 p, float u, float v) { b.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setUv(u, v); }
}
