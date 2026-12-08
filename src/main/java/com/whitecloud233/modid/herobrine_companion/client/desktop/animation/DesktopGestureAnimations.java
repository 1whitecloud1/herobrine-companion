package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

final class DesktopGestureAnimations {
    private DesktopGestureAnimations() { }

    static void sample(DesktopActionState state, float[] pose) {
        float t = state.seconds();
        pose[DesktopAnimationSampler.LOOK_WEIGHT] = .25F;
        switch (state.action()) {
            case WAVE -> {
                pose[0] = -3;
                pose[2] = -5;
                pose[6] = -12;
                pose[8] = 130;
                pose[12] = -18;
                pose[14] = 25 + 24 * sin(t * 8);
                pose[15] = -8;
            }
            case NOD, KNOCK_REPLY -> {
                pose[0] = state.action() == DesktopAction.KNOCK_REPLY
                        ? 15 * sin(Math.max(0, t - .25F) * 7.5) : 17 * sin(t * 8);
                pose[6] = -5;
                pose[9] = -5;
                pose[12] = pose[15] = -10;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .1F;
            }
            case SHAKE_HEAD -> {
                pose[1] = 25 * sin(t * 7);
                pose[2] = 3 * sin(t * 3.5);
                pose[12] = pose[15] = -12;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = 0;
            }
            case STRETCH -> {
                pose[0] = -12;
                pose[5] = 3 * sin(t * 1.6);
                pose[6] = pose[9] = -15;
                pose[8] = 95;
                pose[11] = -95;
                pose[12] = pose[15] = -100;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .1F;
            }
            case THINK -> {
                pose[0] = 12 + 2 * sin(t * 1.5);
                pose[1] = -10;
                pose[2] = -7;
                pose[6] = -48;
                pose[8] = -24;
                pose[12] = -100;
                pose[13] = 10;
                pose[14] = -25;
                pose[9] = -10;
                pose[11] = 14;
                pose[15] = -65;
                pose[17] = 15;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .15F;
            }
            case LOOK_AROUND -> {
                pose[0] = -5 + 4 * sin(t * 1.7);
                pose[1] = 34 * sin(t * 1.7);
                pose[4] = 8 * sin(t * 1.7);
                pose[8] = 4;
                pose[11] = -4;
                pose[12] = pose[15] = -6;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = 0;
            }
            case CLAP -> {
                float open = (1 + sin(t * 10)) * .5F;
                pose[0] = 4;
                pose[6] = pose[9] = -65;
                pose[8] = -12;
                pose[11] = 12;
                pose[12] = pose[15] = -35;
                pose[14] = -25 - 35 * open;
                pose[17] = 25 + 35 * open;
            }
            case DANCE -> {
                float beat = sin(t * 6);
                pose[2] = -4 * beat;
                pose[4] = 6 * beat;
                pose[5] = 6 * beat;
                pose[6] = -35 + 25 * beat;
                pose[9] = -35 - 25 * beat;
                pose[8] = 30 + 20 * beat;
                pose[11] = -30 + 20 * beat;
                pose[12] = -70 - 20 * beat;
                pose[15] = -70 + 20 * beat;
                pose[18] = 14 * beat;
                pose[21] = -14 * beat;
                pose[24] = 24 * Math.max(0, -beat);
                pose[27] = 24 * Math.max(0, beat);
                pose[DesktopAnimationSampler.OFFSET_X] = .6F * beat;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .2F;
            }
            case LAND -> {
                float crouch = sin(state.progress() * Math.PI);
                pose[0] = -12 * crouch;
                pose[3] = 18 * crouch;
                pose[6] = pose[9] = -28 * crouch;
                pose[8] = 14 * crouch;
                pose[11] = -14 * crouch;
                pose[18] = pose[21] = -28 * crouch;
                pose[24] = pose[27] = 56 * crouch;
                pose[DesktopAnimationSampler.OFFSET_Y] = 1.4F * crouch;
            }
            case HEAD_PAT, PAT_SHY, PAT_GUARDED, CONJURE_CHAIR, RIFT, KNOCK,
                    JOURNAL_WRITE, WORLD_ALERT, POCKET_CUBE, HOLOGRAM_DISMISS -> DesktopInteractionAnimations.sample(state, pose);
            case NONE -> pose[DesktopAnimationSampler.LOOK_WEIGHT] = 1;
        }
    }

    private static float sin(double value) { return (float) Math.sin(value); }
}
