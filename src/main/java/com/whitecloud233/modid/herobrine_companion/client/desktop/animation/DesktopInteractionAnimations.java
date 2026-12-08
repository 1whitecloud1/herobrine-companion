package com.whitecloud233.modid.herobrine_companion.client.desktop.animation;

final class DesktopInteractionAnimations {
    private DesktopInteractionAnimations() { }

    static void sample(DesktopActionState state, float[] pose) {
        float t = state.seconds();
        pose[DesktopAnimationSampler.LOOK_WEIGHT] = .1F;
        switch (state.action()) {
            case HEAD_PAT -> {
                pose[0] = 13 + 3 * sin(t * 3);
                pose[2] = -8 + 2 * sin(t * 2);
                pose[3] = 4;
                pose[8] = 4;
                pose[11] = -4;
                pose[12] = pose[15] = -10;
            }
            case PAT_SHY -> {
                pose[0] = 10 + 2 * sin(t * 2);
                pose[1] = -16 + 3 * sin(t * 1.7);
                pose[2] = 9;
                pose[6] = -26;
                pose[8] = -15;
                pose[12] = -105;
                pose[14] = -18;
                pose[15] = -8;
            }
            case PAT_GUARDED -> {
                pose[0] = -6;
                pose[1] = 22 + 3 * sin(t * 3);
                pose[2] = -13;
                pose[5] = -5;
                pose[6] = -48;
                pose[8] = 22;
                pose[12] = -38;
                pose[DesktopAnimationSampler.OFFSET_X] = -.6F;
            }
            case CONJURE_CHAIR -> {
                DesktopSeatedAnimation.apply(1, t, false, pose);
                pose[0] = -3 + 2 * sin(t * 1.6);
                pose[1] = 8 * sin(t);
                pose[6] = -24;
                pose[8] = 30;
                pose[12] = -45 + 8 * sin(t * 2);
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .3F;
            }
            case RIFT -> {
                pose[0] = -6;
                pose[1] = -22;
                pose[4] = -9;
                pose[6] = -48;
                pose[8] = 58;
                pose[12] = -25 + 10 * sin(t * 2.8);
                pose[14] = 18;
                pose[9] = -10;
                pose[15] = -20;
            }
            case KNOCK -> {
                float knock = Math.max(0, sin(t * 8));
                pose[0] = -4;
                pose[2] = -4;
                pose[6] = -67 + 7 * knock;
                pose[8] = 12;
                pose[12] = -38 + 24 * knock;
                pose[15] = -7;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = 0;
            }
            case JOURNAL_WRITE -> {
                float writing = (t > .35F && t < 2.85F) ? sin(t * 11) : 0;
                float handoff = Math.max(0, Math.min(1, (t - 2.65F) / .75F));
                pose[0] = 14 - 8 * handoff + 2 * sin(t * 2.2);
                pose[1] = -8 + 20 * handoff;
                pose[3] = 4;
                pose[6] = -46 + 4 * writing - 14 * handoff;
                pose[7] = -14 + 32 * handoff;
                pose[8] = 8 + 14 * handoff;
                pose[9] = -42 + 10 * handoff;
                pose[11] = -14;
                pose[12] = -44 + 7 * writing + 18 * handoff;
                pose[15] = -30 + 10 * handoff;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .15F;
            }
            case WORLD_ALERT -> {
                float pulse = sin(t * 7);
                pose[0] = -4 + 2 * sin(t * 5);
                pose[3] = 8;
                pose[6] = -54 + 5 * pulse;
                pose[8] = 16;
                pose[9] = -30 - 3 * pulse;
                pose[11] = -18;
                pose[12] = -48 + 7 * pulse;
                pose[15] = -24;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = 1F;
            }
            case POCKET_CUBE -> {
                float crush = smooth(t, 2.95F, 3.35F) * (1F - smooth(t, 3.65F, 4.25F));
                float floatPulse = sin(t * 2.1);
                pose[0] = 14 + 5 * crush + 1.5F * floatPulse;
                pose[1] = -15;
                pose[2] = -4;
                pose[4] = -7;
                pose[6] = -45 - 8 * crush + 2F * floatPulse;
                pose[7] = -14 - 8 * crush;
                pose[8] = 10 - 12 * crush;
                pose[9] = 6;
                pose[11] = -5;
                pose[12] = -50 - 26 * crush;
                pose[13] = 12;
                pose[14] = -14 + 10 * crush;
                pose[15] = -15;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .1F;
            }
            case HOLOGRAM_DISMISS -> {
                float sweep = smooth(t, 0.08F, 0.72F);
                pose[0] = 3;
                pose[1] = -12 + 22 * sweep;
                pose[4] = -6 + 10 * sweep;
                pose[6] = -58 + 14 * sweep;
                pose[7] = -36 + 52 * sweep;
                pose[8] = 42 - 36 * sweep;
                pose[9] = -8;
                pose[12] = -26 + 18 * sweep;
                pose[14] = -18 + 26 * sweep;
                pose[15] = -14;
                pose[DesktopAnimationSampler.LOOK_WEIGHT] = .35F;
            }
            default -> { }
        }
    }

    private static float smooth(float t, float a, float b) {
        if (b <= a) return t >= a ? 1F : 0F;
        float x = Math.max(0F, Math.min(1F, (t - a) / (b - a)));
        return x * x * (3F - 2F * x);
    }

    private static float sin(double value) { return (float) Math.sin(value); }
}
