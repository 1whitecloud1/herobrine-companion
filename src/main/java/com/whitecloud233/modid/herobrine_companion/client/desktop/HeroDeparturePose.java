package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.model.HeroModel;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.visual.HeroLocomotion;
import net.minecraft.client.model.geom.ModelPart;

public final class HeroDeparturePose {
    private HeroDeparturePose() { }

    public static boolean apply(HeroModel model, HeroEntity entity, float partial) {
        if (entity.getEntityData().get(HeroEntity.DESKTOP_PHASE) != 1) return false;
        float p = Math.max(0, Math.min(1, (entity.tickCount + partial - entity.getEntityData().get(HeroEntity.DESKTOP_START_TICK)) / 70F));
        float[] angles = new float[32];
        HeroLocomotion.computeWalkPose((p * 2) % 1F, angles);
        new DesktopCrossing(p, false).apply(angles);
        ModelPart[] parts = {model.head, model.body, model.rightArm, model.leftArm, model.rightArmLower,
                model.leftArmLower, model.rightLeg, model.leftLeg, model.rightLegLower, model.leftLegLower};
        for (int i = 0; i < parts.length; i++) {
            parts[i].xRot = (float) Math.toRadians(angles[3 * i]);
            parts[i].yRot = (float) Math.toRadians(angles[3 * i + 1]);
            parts[i].zRot = (float) Math.toRadians(angles[3 * i + 2]);
        }
        model.hat.copyFrom(model.head); model.jacket.copyFrom(model.body);
        model.rightSleeve.copyFrom(model.rightArm); model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg); model.leftPants.copyFrom(model.leftLeg);
        model.rightSleeveLower.copyFrom(model.rightArmLower); model.leftSleeveLower.copyFrom(model.leftArmLower);
        model.rightPantsLower.copyFrom(model.rightLegLower); model.leftPantsLower.copyFrom(model.leftLegLower);
        return true;
    }
}
