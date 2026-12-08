package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopPose;

/** Poses for window traversal and pointer boundaries, independent of movement and rendering APIs. */
final class DesktopSpaceAnimations {
    private DesktopSpaceAnimations() { }

    static boolean sample(DesktopPose source, float[] pose) {
        DesktopActionState state = source.action();
        float t = state.seconds();
        pose[DesktopAnimationSampler.LOOK_WEIGHT] = 1;
        switch (state.action()) {
            case WINDOW_PEEK_LEFT, WINDOW_PEEK_RIGHT -> {
                int side = state.action().peekSide();
                pose[0] = -4 + 2 * sin(t * 2);
                pose[1] = -side * 12;
                pose[5] = side * 11;
                pose[6] = -20;
                pose[9] = -20;
                pose[8] = side < 0 ? -95 : 8;
                pose[11] = side > 0 ? 95 : -8;
                pose[12] = side < 0 ? -75 : -20;
                pose[15] = side > 0 ? -75 : -20;
                pose[18] = -14 + 3 * sin(t * 1.8);
                pose[21] = -25 - 3 * sin(t * 1.8);
                pose[24] = 18;
                pose[27] = 34;
                pose[DesktopAnimationSampler.OFFSET_X] = side * .4F;
            }
            case EYE_FLINCH -> {
                pose[0] = -7;
                pose[1] = source.pointer().handSide() * 20;
                pose[2] = -7;
            }
            case SHOULDER_TURN -> {
                int side = source.pointer().handSide();
                pose[1] = (source.pointer().x() < .5F ? -1 : 1) * 26;
                pose[4] = side * 9;
                pose[5] = side * 4 * sin(t * 6);
                pose[side < 0 ? 8 : 11] = side * 8;
            }
            case HAND_TAP -> {
                int side = source.pointer().handSide();
                int elbow = side < 0 ? 12 : 15;
                pose[elbow] = -28;
                pose[elbow + 2] = side * (10 + 12 * sin(t * 26));
            }
            case FOOT_STEP, FOOT_TUCK -> {
                pose[0] = 16;
                if (state.action() == DesktopAction.FOOT_STEP) {
                    int hip = source.pointer().handSide() < 0 ? 18 : 21;
                    pose[hip] = -24;
                    pose[hip + 6] = 30 + 6 * sin(t * 12);
                }
            }
            case CLOCK_GAZE -> {
                float turn = Math.max(0, Math.min(1, (t - 2.2F) / 1.3F));
                turn *= turn * (3 - 2 * turn);
                pose[0] = 22 - 24 * turn + 1.8F * sin(t * 2.5) * (1 - turn);
                pose[1] = 18 * (1 - turn);
                pose[3] = 8 * (1 - turn);
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .08F + .77F * turn;
            }
            case GAME_WINDOW_PEEK -> {
                pose[0] = 32 + 2 * sin(t * 2);
                pose[1] = 14 * sin(t * 1.1);
                pose[3] = 26;
                pose[6] = pose[9] = -28;
                pose[8] = 10;
                pose[11] = -10;
                pose[12] = pose[15] = -22;
                pose[18] = pose[21] = -10;
                pose[24] = pose[27] = 18;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .12F;
            }
            case LOOK_DOWN -> {
                pose[0] = 26 + 2 * sin(t * 3);
                pose[3] = 12;
                pose[6] = pose[9] = -12;
                pose[12] = pose[15] = -18;
                pose[18] = pose[21] = -10;
                pose[24] = pose[27] = 20;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .08F;
            }
            case WINDOW_CLIMB -> {
                float p = state.progress();
                float pull = Math.min(1, p / .55F);
                float hold = Math.min(1, (1 - p) / .45F);
                pose[6] = pose[9] = (-125 + 95 * pull) * hold;
                pose[12] = pose[15] = -45 * hold;
                pose[18] = pose[21] = -42 * hold;
                pose[24] = pose[27] = 70 * hold;
                pose[3] = 16 * hold;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .15F;
            }
            case WINDOW_JUMP -> {
                float tuck = sin(state.progress() * Math.PI);
                pose[0] = 8 - 12 * tuck;
                pose[3] = 8 * tuck;
                pose[6] = pose[9] = -36 - 22 * tuck;
                pose[8] = 18;
                pose[11] = -18;
                pose[12] = pose[15] = -30;
                pose[18] = pose[21] = -38 * tuck;
                pose[24] = pose[27] = 66 * tuck;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .2F;
            }
            case VOID_CATCH -> {
                pose[0] = -5 + 2 * sin(t * 2.4);
                pose[6] = -24;
                pose[9] = -28;
                pose[8] = 32 + 3 * sin(t * 2);
                pose[11] = -32 - 3 * sin(t * 2);
                pose[12] = -40;
                pose[15] = -36;
                pose[18] = -12;
                pose[21] = -18;
                pose[24] = 18;
                pose[27] = 26;
                pose[DesktopAnimationSampler.OFFSET_Y] = .12F * sin(t * 2.5);
            }
            case DODGE_LEFT, DODGE_RIGHT -> {
                int side = state.action().dodgeSide();
                float slip = (float) Math.exp(-t * 4);
                pose[2] = -side * (6 + 8 * slip);
                pose[4] = -side * 12 * slip;
                pose[5] = -side * 12 * slip;
                pose[6] = -22;
                pose[9] = -30;
                pose[8] = 20;
                pose[11] = -20;
                pose[12] = pose[15] = -24;
                pose[18] = -18;
                pose[21] = -8;
                pose[24] = 24;
                pose[27] = 18;
                pose[DesktopAnimationSampler.OFFSET_X] = -side * .6F * slip;
            }
            case CURSOR_NUDGE, FINGERTIP_MOTE -> {
                boolean left = source.pointer().handSide() < 0;
                int arm = left ? 6 : 9, elbow = left ? 12 : 15;
                pose[0] = 5 + 2 * sin(t * 2.2);
                pose[arm] = -64;
                pose[arm + 1] = (source.pointer().x() - .5F) * 35;
                pose[arm + 2] = left ? -18 : 18;
                pose[elbow] = -35 + 3 * sin(t * 3);
                pose[left ? 15 : 12] = -12;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .8F;
            }
            default -> { return false; }
        }
        return true;
    }

    private static float sin(double value) { return (float) Math.sin(value); }
}
