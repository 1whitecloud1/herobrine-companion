package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.model.HeroModel;
import com.whitecloud233.modid.herobrine_companion.client.render.HeroRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

final class DesktopHeroRenderer {
    private final ModelPart root = HeroModel.createBodyLayer(false).bakeRoot();
    private final DesktopModelPose fallbackPose = new DesktopModelPose(new HeroModel(root, false));
    private DesktopModelPose avatarPose;
    // BufferBuilder owns native memory but has no close API in 1.20.1; reuse render-thread buffers across reloads.
    private static final BufferBuilder BUFFER = new BufferBuilder(32_768);
    private static final BufferBuilder LAYER_BUFFER = new BufferBuilder(262_144);
    private static final MultiBufferSource.BufferSource LAYERS = MultiBufferSource.immediate(LAYER_BUFFER);
    private static final org.joml.Vector3f KEY_LIGHT = new org.joml.Vector3f(.2F, 1, .7F).normalize();
    private static final org.joml.Vector3f FILL_LIGHT = new org.joml.Vector3f(-.2F, 1, .7F).normalize();

    DesktopHeroRenderer() {
        if (root.hasChild("ear")) root.getChild("ear").visible = false;
        if (root.hasChild("cloak")) root.getChild("cloak").visible = false;
    }

    void draw(DesktopPose pose, DesktopAvatar avatar, Runnable prepareEyesTarget) {
        Minecraft mc = Minecraft.getInstance();
        avatar.prepare(pose);
        if (!(mc.getEntityRenderDispatcher().getRenderer(avatar.entity()) instanceof HeroRenderer renderer)
                || !(renderer.getModel() instanceof HeroModel model))
            throw new IllegalStateException("Desktop appearance requires the registered Hero renderer");
        if (avatarPose == null || avatarPose.model != model) avatarPose = new DesktopModelPose(model);
        PoseStack transform = new PoseStack();
        transform.translate(0, -1.091, 0);
        RenderSystem.setShaderLights(KEY_LIGHT, FILL_LIGHT);
        mc.gameRenderer.lightTexture().turnOnLightLayer();
        boolean split = prepareEyesTarget != null;
        try (DesktopAvatarRenderContext context = new DesktopAvatarRenderContext(avatar, pose, avatarPose, split)) {
            // Use the registered renderer so armor and optional cosmetic layers retain their own integration hooks.
            renderer.render(avatar.entity(), avatar.entity().getYRot(), 0, transform, LAYERS, 0xF000F0);
            LAYERS.endBatch();
            if (split) {
                prepareEyesTarget.run();
                if (context.capturedEyeMatrix() != null && context.capturedEyeTexture() != null
                        && DesktopShaders.avatar() != null) {
                    PoseStack eyeTransform = new PoseStack();
                    eyeTransform.last().pose().set(context.capturedEyeMatrix());
                    eyeTransform.last().normal().set(new Matrix3f(context.capturedEyeMatrix()));
                    drawEyesLayer(model, DesktopShaders.avatar(), eyeTransform, context.capturedEyeTexture());
                }
            }
        }
    }

    void draw(DesktopPose pose, ShaderInstance shader, ResourceLocation skin, ResourceLocation eyes, Runnable prepareEyesTarget) {
        fallbackPose.apply(pose);
        PoseStack transform = new PoseStack();
        transform.translate(0, -0.34, 0);
        transform.mulPose(Axis.YP.rotationDegrees(180.0F + pose.facing()));
        transform.scale(1, -1, 1);
        transform.translate(0, -0.75, 0);
        RenderSystem.setShader(() -> shader);
        shader.safeGetUniform("Emissive").set(0.0F);
        shader.safeGetUniform("GlitchParams").set(0.0F, 0.0F, 0.0F, 0.0F);
        shader.safeGetUniform("RiftParams").set(0.0F, 1.0F, 0.0F, 0.0F);
        drawModel(fallbackPose.model, transform, skin);
        if (prepareEyesTarget != null) {
            prepareEyesTarget.run();
        }
        if (eyes != null) {
            drawEyesLayer(fallbackPose.model, shader, transform, eyes);
        }
    }

    private void drawEyesLayer(HeroModel model, ShaderInstance shader, PoseStack transform, ResourceLocation eyes) {
        RenderSystem.setShader(() -> shader);
        shader.safeGetUniform("Emissive").set(1.0F);
        shader.safeGetUniform("GlitchParams").set(0.0F, 0.0F, 0.0F, 0.0F);
        shader.safeGetUniform("RiftParams").set(0.0F, 1.0F, 0.0F, 0.0F);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(1, 771, 1, 771);
        RenderSystem.depthMask(false);
        RenderSystem.polygonOffset(-1.0F, -2.0F);
        RenderSystem.enablePolygonOffset();
        drawModel(model, transform, eyes);
        RenderSystem.disablePolygonOffset();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }

    private void drawModel(HeroModel model, PoseStack pose, ResourceLocation texture) {
        RenderSystem.setShaderTexture(0, texture);
        BUFFER.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        try {
            model.renderToBuffer(pose, BUFFER, 0xF000F0, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
            BufferUploader.drawWithShader(BUFFER.end());
        } finally {
            if (BUFFER.building()) BUFFER.end().release();
            BUFFER.discard();
        }
    }
}
