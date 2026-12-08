package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.model.HeroModel;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

public final class DesktopAvatarRenderContext implements AutoCloseable {
    private static DesktopAvatarRenderContext current;
    private final DesktopAvatarRenderContext previous;
    private final DesktopAvatar avatar;
    private final DesktopPose pose;
    private final DesktopModelPose animation;
    private final boolean splitEyesPass;
    private Matrix4f capturedEyeMatrix;
    private ResourceLocation capturedEyeTexture;
    private final PartState[] parts;
    private final float attackTime;
    private final float swimAmount;
    private final boolean riding;
    private final boolean young;
    private final boolean crouching;
    private final HumanoidModel.ArmPose leftArm;
    private final HumanoidModel.ArmPose rightArm;

    DesktopAvatarRenderContext(DesktopAvatar avatar, DesktopPose pose, DesktopModelPose animation) {
        this(avatar, pose, animation, false);
    }

    DesktopAvatarRenderContext(DesktopAvatar avatar, DesktopPose pose, DesktopModelPose animation, boolean splitEyesPass) {
        RenderSystem.assertOnRenderThread();
        this.avatar = avatar;
        this.pose = pose;
        this.animation = animation;
        this.splitEyesPass = splitEyesPass;
        HeroModel model = animation.model;
        parts = new PartState[animation.parts.length];
        for (int i = 0; i < parts.length; i++) parts[i] = new PartState(animation.parts[i]);
        attackTime = model.attackTime; swimAmount = model.swimAmount;
        riding = model.riding; young = model.young; crouching = model.crouching;
        leftArm = model.leftArmPose; rightArm = model.rightArmPose;
        previous = current;
        current = this;
    }

    public static boolean isRendering(HeroEntity entity) { return current != null && current.avatar.entity() == entity; }
    public static ResourceLocation skin() { return current.avatar.skin(); }
    public static ResourceLocation eyes() { return current.avatar.eyes(); }

    public static boolean captureDesktopEyes(HeroEntity entity, PoseStack poseStack, ResourceLocation eyes) {
        if (!isRendering(entity) || !current.splitEyesPass) return false;
        if (eyes != null) {
            current.capturedEyeMatrix = new Matrix4f(poseStack.last().pose());
            current.capturedEyeTexture = eyes;
        }
        return true;
    }

    Matrix4f capturedEyeMatrix() { return capturedEyeMatrix; }
    ResourceLocation capturedEyeTexture() { return capturedEyeTexture; }

    public static boolean apply(HeroModel model, HeroEntity entity) {
        if (!isRendering(entity) || current.animation.model != model) return false;
        current.animation.apply(current.pose);
        return true;
    }

    @Override public void close() {
        current = previous;
        for (PartState part : parts) part.restore();
        HeroModel model = animation.model;
        model.attackTime = attackTime; model.swimAmount = swimAmount;
        model.riding = riding; model.young = young; model.crouching = crouching;
        model.leftArmPose = leftArm; model.rightArmPose = rightArm;
    }

    private record PartState(ModelPart part, PartPose pose, float scaleX, float scaleY, float scaleZ,
                             boolean visible, boolean skipDraw) {
        private PartState(ModelPart part) {
            this(part, part.storePose(), part.xScale, part.yScale, part.zScale, part.visible, part.skipDraw);
        }
        private void restore() {
            part.loadPose(pose);
            part.xScale = scaleX; part.yScale = scaleY; part.zScale = scaleZ;
            part.visible = visible; part.skipDraw = skipDraw;
        }
    }
}
