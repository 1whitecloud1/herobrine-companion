package com.whitecloud233.modid.herobrine_companion.client.desktop;

/** Canvas-space anchors shared by prop painters and hit testing. */
public final class DesktopPropLayout {
    public static final float CUBE_CRUSH = 2.95F, CUBE_BURST = 3.28F;
    private DesktopPropLayout() { }

    public static int side(float facing) { return facing > 15F ? -1 : 1; }
    public static float cubeX(float facing) { return side(facing) > 0 ? .415F : .585F; }
    public static float cubeY(double time) { return .372F + .008F * (float) Math.sin(time * 3.1); }
    public static float hologramX(float facing) { return side(facing) > 0 ? .725F : .275F; }
    public static float hologramY(double time) { return .375F + .008F * (float) Math.sin(time * 2.2); }
    public static float riftX(float facing) { return side(facing) > 0 ? .195F : .805F; }
    public static float stepX(float side) { return .5F + side * .14F; }
    public static float stepWidth(float open) { return .17F * (.35F + .65F * open); }
}
