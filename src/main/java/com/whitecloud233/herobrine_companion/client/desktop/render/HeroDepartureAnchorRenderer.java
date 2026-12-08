package com.whitecloud233.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPetController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** Renders a subtle rotating dimensional anchor mark in-world while Herobrine visits the desktop. */
public final class HeroDepartureAnchorRenderer {
    private static final float OUTER_RADIUS = 0.64F;
    private static final float INNER_RADIUS = 0.42F;
    private static final float STROKE = 0.042F;
    private static final ByteBufferBuilder BUFFER = new ByteBufferBuilder(8_192);

    private HeroDepartureAnchorRenderer() { }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        DesktopPetController controller = DesktopPetController.get();
        float weight = controller.departureAnchorWeight();
        if (weight <= 0.005F) return;
        ResourceLocation dim = controller.departureDimension();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || dim == null || !mc.level.dimension().location().equals(dim)) return;
        Vec3 cam = event.getCamera().getPosition();
        double ax = controller.departureX();
        double ay = controller.departureY();
        double az = controller.departureZ();
        if (!Double.isFinite(ax) || !Double.isFinite(ay) || !Double.isFinite(az)) return;
        double dx = ax - cam.x;
        double dy = ay - cam.y + 0.035D;
        double dz = az - cam.z;
        if (dx * dx + dy * dy + dz * dz > 64.0D * 64.0D) return;

        float t = (System.nanoTime() % 600_000_000_000L) / 1_000_000_000.0F;
        float scale = 0.4F + 0.6F * weight;
        Matrix4f pose = event.getPoseStack().last().pose();

        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        BufferBuilder buf = new BufferBuilder(BUFFER, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        try {
            float pulse = 0.72F + 0.28F * (float) Math.sin(t * 2.4F);
            ring(buf, pose, (float) dx, (float) dy, (float) dz, OUTER_RADIUS * scale, STROKE * scale, t * 0.45F,
                    0x4D, 0x8B, 0xFF, Math.round(145 * weight * pulse));
            ring(buf, pose, (float) dx, (float) dy + 0.025F, (float) dz, INNER_RADIUS * scale, STROKE * 0.78F * scale, -t * 0.7F,
                    0x9D, 0x52, 0xFF, Math.round(165 * weight));
            ticks(buf, pose, (float) dx, (float) dy + 0.01F, (float) dz, OUTER_RADIUS * scale, STROKE * 0.65F * scale, t * 0.45F,
                    0xB8, 0xE6, 0xFF, Math.round(150 * weight));
            filament(buf, pose, (float) dx, (float) dy, (float) dz, 1.55F * scale, 0.038F * scale, cam, ax, az,
                    0x7A, 0x62, 0xFF, Math.round(78 * weight * pulse));
            MeshData mesh = buf.build();
            if (mesh != null) {
                BufferUploader.drawWithShader(mesh);
            }
        } finally {
            BUFFER.clear();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
        }
    }

    private static void ring(BufferBuilder buf, Matrix4f pose, float cx, float cy, float cz,
                             float radius, float width, float angle, int r, int g, int b, int a) {
        if (a <= 0) return;
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float half = radius;
        float inner = Math.max(0.02F, radius - width);
        edgeQuad(buf, pose, cx, cy, cz, cos, sin, -half, -half, half, -half, -inner, -inner, inner, -inner, r, g, b, a);
        edgeQuad(buf, pose, cx, cy, cz, cos, sin, half, -half, half, half, inner, -inner, inner, inner, r, g, b, a);
        edgeQuad(buf, pose, cx, cy, cz, cos, sin, half, half, -half, half, inner, inner, -inner, inner, r, g, b, a);
        edgeQuad(buf, pose, cx, cy, cz, cos, sin, -half, half, -half, -half, -inner, inner, -inner, -inner, r, g, b, a);
    }

    private static void ticks(BufferBuilder buf, Matrix4f pose, float cx, float cy, float cz,
                              float radius, float width, float angle, int r, int g, int b, int a) {
        if (a <= 0) return;
        float cos = (float) Math.cos(angle);
        float sin = (float) Math.sin(angle);
        float outer = radius + 0.14F;
        float hw = width * 0.5F;
        edgeQuad(buf, pose, cx, cy, cz, cos, sin, -hw, radius, hw, radius, -hw, outer, hw, outer, r, g, b, a);
        edgeQuad(buf, pose, cx, cy, cz, cos, sin, -hw, -outer, hw, -outer, -hw, -radius, hw, -radius, r, g, b, a);
        edgeQuad(buf, pose, cx, cy, cz, cos, sin, radius, -hw, outer, -hw, radius, hw, outer, hw, r, g, b, a);
        edgeQuad(buf, pose, cx, cy, cz, cos, sin, -outer, -hw, -radius, -hw, -outer, hw, -radius, hw, r, g, b, a);
    }

    private static void filament(BufferBuilder buf, Matrix4f pose, float cx, float cy, float cz,
                                 float height, float halfWidth, Vec3 cam, double ax, double az,
                                 int r, int g, int b, int a) {
        if (a <= 0) return;
        double vx = cam.x - ax;
        double vz = cam.z - az;
        double len = Math.hypot(vx, vz);
        float rx = len > 0.001D ? (float) (-vz / len) * halfWidth : halfWidth;
        float rz = len > 0.001D ? (float) (vx / len) * halfWidth : 0F;
        buf.addVertex(pose, cx - rx, cy, cz - rz).setColor(r, g, b, a);
        buf.addVertex(pose, cx + rx, cy, cz + rz).setColor(r, g, b, a);
        buf.addVertex(pose, cx + rx * 0.15F, cy + height, cz + rz * 0.15F).setColor(r, g, b, 0);
        buf.addVertex(pose, cx - rx * 0.15F, cy + height, cz - rz * 0.15F).setColor(r, g, b, 0);
    }

    private static void edgeQuad(BufferBuilder buf, Matrix4f pose, float cx, float cy, float cz,
                                 float cos, float sin,
                                 float x0, float z0, float x1, float z1,
                                 float x2, float z2, float x3, float z3,
                                 int r, int g, int b, int a) {
        buf.addVertex(pose, cx + x0 * cos - z0 * sin, cy, cz + x0 * sin + z0 * cos).setColor(r, g, b, a);
        buf.addVertex(pose, cx + x1 * cos - z1 * sin, cy, cz + x1 * sin + z1 * cos).setColor(r, g, b, a);
        buf.addVertex(pose, cx + x3 * cos - z3 * sin, cy, cz + x3 * sin + z3 * cos).setColor(r, g, b, a);
        buf.addVertex(pose, cx + x2 * cos - z2 * sin, cy, cz + x2 * sin + z2 * cos).setColor(r, g, b, a);
    }
}
