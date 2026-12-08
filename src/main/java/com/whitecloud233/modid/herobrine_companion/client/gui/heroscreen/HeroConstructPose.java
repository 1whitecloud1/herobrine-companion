package com.whitecloud233.modid.herobrine_companion.client.gui.heroscreen;

import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import net.minecraft.util.Mth;

/**
 * Drives dynamic Neo-Constructivist sculptural poses on the GUI preview HeroEntity.
 * Respects user-saved HeroPoseScreen poses when the real entity is actively posed,
 * while overriding default stiffness with an oblique, anti-gravity Constructivist stance.
 */
public final class HeroConstructPose {

    public record PoseFrame(float tiltZDeg, float yawYDeg, float pitchXDeg, float hoverBob) {
    }

    private HeroConstructPose() {
    }

    public static PoseFrame apply(HeroEntity dummy, float timeSec, float drawerAnim,
                                  float mouseNormX, float mouseNormY,
                                  float tension, boolean realHeroPoseEditing) {
        float breath = (float) Math.sin(timeSec * 1.38f);
        float drift = (float) Math.cos(timeSec * 0.85f);
        float hoverBob = breath * 0.032f + tension * 0.015f;

        if (!realHeroPoseEditing) {
            dummy.isPoseEditing = true;
            float[][] a = dummy.customPoseAngles;

            // [1] Torso: mild oblique arch & counter-twist (kept moderate so ModelPart limb sockets remain flush)
            a[1][0] = Mth.lerp(tension, 0.06f, 0.12f) + breath * 0.018f;
            a[1][1] = Mth.lerp(tension, -0.04f, -0.09f) + drawerAnim * -0.05f;
            a[1][2] = Mth.lerp(tension, 0.04f, 0.07f) + drift * 0.015f;

            // [0] Head: +yRot counter-turns face back LEFT toward camera against the +26 deg body turn so eyes lock onto player
            float headLookX = Mth.lerp(tension, 0.02f, 0.10f) + mouseNormY * 0.18f + breath * 0.015f;
            float headLookY = Mth.lerp(tension, 0.34f, 0.38f) - mouseNormX * 0.26f - drawerAnim * 0.06f;
            a[0][0] = headLookX;
            a[0][1] = headLookY;
            a[0][2] = Mth.lerp(tension, 0.07f, 0.11f) + mouseNormX * 0.05f;

            // [2]/[3] Right Arm (viewer's left): +zRot abducts OUTWARD left & upward along the oblique diagonal
            a[2][0] = Mth.lerp(tension, -0.22f, -0.48f) + breath * 0.03f - mouseNormY * 0.04f;
            a[2][1] = Mth.lerp(tension, 0.16f, 0.28f);
            a[2][2] = Mth.lerp(tension, 1.72f, 2.02f) + breath * 0.03f;

            a[3][0] = Mth.lerp(tension, -0.44f, -0.24f) + drift * 0.035f;
            a[3][1] = 0.0f;
            a[3][2] = Mth.lerp(tension, 0.28f, 0.18f);

            // [4]/[5] Left Arm (viewer's right): -zRot abducts OUTWARD downward-right to complete the diagonal vector
            a[4][0] = Mth.lerp(tension, 0.22f, -0.14f) - breath * 0.03f;
            a[4][1] = Mth.lerp(tension, 0.16f, 0.24f);
            a[4][2] = Mth.lerp(tension, -0.68f, -0.92f) - breath * 0.025f;

            a[5][0] = Mth.lerp(tension, -0.46f, -0.26f) - drift * 0.035f;
            a[5][1] = 0.0f;
            a[5][2] = Mth.lerp(tension, -0.14f, -0.20f);

            // [6]/[7] Right Leg (viewer's left): +zRot opens outward slightly, trailing behind the foreground white beam
            a[6][0] = Mth.lerp(tension, 0.26f, 0.36f) + breath * 0.02f;
            a[6][1] = 0.06f;
            a[6][2] = Mth.lerp(tension, 0.14f, 0.22f);

            a[7][0] = Mth.lerp(tension, 0.18f, 0.28f);
            a[7][1] = 0.0f;
            a[7][2] = 0.0f;

            // [8]/[9] Left Leg (viewer's right): -zRot opens outward slightly, bent knee cresting above foreground beam
            a[8][0] = Mth.lerp(tension, -0.74f, -0.88f) - breath * 0.025f;
            a[8][1] = Mth.lerp(tension, -0.14f, -0.22f);
            a[8][2] = Mth.lerp(tension, -0.16f, -0.22f);

            a[9][0] = Mth.lerp(tension, 1.04f, 1.16f) + breath * 0.025f;
            a[9][1] = 0.0f;
            a[9][2] = 0.0f;
        }

        float tiltZ = Mth.lerp(tension, -6.5f, -9.0f) + drift * 0.8f + mouseNormX * 1.6f;
        float yawY = 26.0f + drawerAnim * 6.0f + mouseNormX * 6.5f + tension * 4.5f;
        float pitchX = Mth.lerp(tension, 4.5f, 7.5f) - mouseNormY * 4.0f;
        return new PoseFrame(tiltZ, yawY, pitchX, hoverBob);
    }
}
