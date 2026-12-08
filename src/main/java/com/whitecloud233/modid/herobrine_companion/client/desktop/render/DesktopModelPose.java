package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;
import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAnimationSampler;
import com.whitecloud233.modid.herobrine_companion.client.model.HeroModel;
import com.whitecloud233.modid.herobrine_companion.client.model.PlayerModelParts;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;

import java.util.stream.Stream;

final class DesktopModelPose {
    final HeroModel model;
    final ModelPart[] parts;
    private final ModelPart[] joints;
    private final DesktopAnimationSampler sampler = new DesktopAnimationSampler();
    private final float[] channels = new float[DesktopAnimationSampler.CHANNELS];

    DesktopModelPose(HeroModel model) {
        this.model = model;
        parts = Stream.of(model.head, model.hat, model.body, model.jacket,
                model.rightArm, model.leftArm, model.rightSleeve, model.leftSleeve,
                model.rightLeg, model.leftLeg, model.rightPants, model.leftPants)
                .flatMap(ModelPart::getAllParts).distinct().toArray(ModelPart[]::new);
        joints = new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm,
                model.rightArmLower, model.leftArmLower, model.rightLeg, model.leftLeg,
                model.rightLegLower, model.leftLegLower};
    }

    void apply(DesktopPose pose) {
        for (ModelPart part : parts) part.resetPose();
        model.attackTime = 0;
        model.riding = model.young = model.crouching = false;
        model.swimAmount = 0;
        model.leftArmPose = model.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        sampler.sample(pose, channels);
        for (int i = 0; i < joints.length; i++) {
            joints[i].xRot = radians(channels[i * 3]);
            joints[i].yRot = radians(channels[i * 3 + 1]);
            joints[i].zRot = radians(channels[i * 3 + 2]);
        }
        model.head.yRot += radians(pose.lookYaw()) * channels[DesktopAnimationSampler.LOOK_WEIGHT];
        model.head.xRot += radians(pose.lookPitch()) * channels[DesktopAnimationSampler.LOOK_WEIGHT];
        followTorso(model.head);
        followTorso(model.rightArm);
        followTorso(model.leftArm);
        for (ModelPart part : new ModelPart[]{model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg}) {
            part.x += channels[DesktopAnimationSampler.OFFSET_X];
            part.y += channels[DesktopAnimationSampler.OFFSET_Y];
            part.z += channels[DesktopAnimationSampler.OFFSET_Z];
        }
        PlayerModelParts.syncOverlays(model);
        model.rightSleeveLower.copyFrom(model.rightArmLower);
        model.leftSleeveLower.copyFrom(model.leftArmLower);
        model.rightPantsLower.copyFrom(model.rightLegLower);
        model.leftPantsLower.copyFrom(model.leftLegLower);
    }

    private void followTorso(ModelPart part) {
        Vector3f position = new Vector3f(part.x, part.y, part.z)
                .rotateX(model.body.xRot).rotateY(model.body.yRot).rotateZ(model.body.zRot);
        part.setPos(position.x, position.y, position.z);
        part.xRot += model.body.xRot;
        part.yRot += model.body.yRot;
        part.zRot += model.body.zRot;
    }

    private static float radians(float degrees) { return (float) Math.toRadians(degrees); }
}
