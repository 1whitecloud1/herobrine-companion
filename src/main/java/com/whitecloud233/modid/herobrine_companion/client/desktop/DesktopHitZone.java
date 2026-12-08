package com.whitecloud233.modid.herobrine_companion.client.desktop;

public enum DesktopHitZone {
    OUTSIDE, EYES, HEAD, SHOULDER, HAND, FOOT, TORSO;

    public static DesktopHitZone at(float u, float v, DesktopPose pose) {
        float eyeOffset = Math.max(-1, Math.min(1, pose.facing() / 55F)) * .018F;
        if (between(u - eyeOffset, .39F, .61F) && between(v, .18F, .25F)) return EYES;
        if (between(u, .29F, .71F) && between(v, .07F, .36F)) return HEAD;
        if ((between(u, .24F, .38F) || between(u, .62F, .76F)) && between(v, .35F, .45F)) return SHOULDER;
        if ((between(u, .18F, .35F) || between(u, .65F, .82F)) && between(v, .46F, .66F + .025F * pose.sitting())) return HAND;
        if (between(u, .30F, .70F) && between(v, .76F - .09F * pose.sitting(), .96F)) return FOOT;
        if (between(u, .29F, .71F) && between(v, .35F, .80F)) return TORSO;
        return OUTSIDE;
    }

    public static DesktopPointerTarget target(float u, float v, float facing) {
        int screenSide = u < .5F ? -1 : 1;
        return new DesktopPointerTarget(u, v, facing > 15F ? -screenSide : screenSide);
    }

    private static boolean between(float value, float low, float high) { return value >= low && value <= high; }
}
