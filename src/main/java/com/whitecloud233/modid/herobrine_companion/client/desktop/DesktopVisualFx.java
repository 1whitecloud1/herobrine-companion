package com.whitecloud233.modid.herobrine_companion.client.desktop;

/**
 * Immutable per-frame visual effects state shared between desktop simulation and GPU rendering.
 */
public record DesktopVisualFx(
        float glitchIntensity,
        float scanlineSeed,
        float silhouetteFlash,
        int riftPhase,
        float riftClip,
        float riftOpen,
        float riftSide,
        float riftShimmer,
        float eyeTrail,
        float bodyDissolve,
        float eyeBoost,
        float electricArc,
        float hologramAlpha,
        float hologramDismiss,
        int vfxSeed, int crackSeed, float crackLife, float crackPulse, float eyeDim
) {
    public static final int RIFT_NONE = 0;
    public static final int RIFT_DEPART = 1;
    public static final int RIFT_GAP = 2;
    public static final int RIFT_ARRIVE = 3;

    public static final DesktopVisualFx NONE = new DesktopVisualFx(
            0, 0, 0, RIFT_NONE, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0
    );

    public DesktopVisualFx(float glitchIntensity, float scanlineSeed, float silhouetteFlash, int riftPhase,
                           float riftClip, float riftOpen, float riftSide, float riftShimmer, float eyeTrail,
                           float bodyDissolve, float eyeBoost, float electricArc, float hologramAlpha,
                           float hologramDismiss, int vfxSeed) {
        this(glitchIntensity, scanlineSeed, silhouetteFlash, riftPhase, riftClip, riftOpen, riftSide, riftShimmer,
                eyeTrail, bodyDissolve, eyeBoost, electricArc, hologramAlpha, hologramDismiss, vfxSeed, 0, 0);
    }

    public DesktopVisualFx(float glitchIntensity, float scanlineSeed, float silhouetteFlash, int riftPhase,
                           float riftClip, float riftOpen, float riftSide, float riftShimmer, float eyeTrail,
                           float bodyDissolve, float eyeBoost, float electricArc, float hologramAlpha,
                           float hologramDismiss, int vfxSeed, float crackLife, float crackPulse) {
        this(glitchIntensity, scanlineSeed, silhouetteFlash, riftPhase, riftClip, riftOpen, riftSide, riftShimmer,
                eyeTrail, bodyDissolve, eyeBoost, electricArc, hologramAlpha, hologramDismiss, vfxSeed,
                crackLife > 0 ? vfxSeed : 0, crackLife, crackPulse);
    }

    public DesktopVisualFx(float glitchIntensity, float scanlineSeed, float silhouetteFlash, int riftPhase,
                           float riftClip, float riftOpen, float riftSide, float riftShimmer, float eyeTrail,
                           float bodyDissolve, float eyeBoost, float electricArc, float hologramAlpha,
                           float hologramDismiss, int vfxSeed, int crackSeed, float crackLife, float crackPulse) {
        this(glitchIntensity, scanlineSeed, silhouetteFlash, riftPhase, riftClip, riftOpen, riftSide, riftShimmer,
                eyeTrail, bodyDissolve, eyeBoost, electricArc, hologramAlpha, hologramDismiss, vfxSeed, crackSeed, crackLife, crackPulse, 0F);
    }

    public DesktopVisualFx {
        eyeDim = clamp01(eyeDim);
        crackLife = clamp01(crackLife);
        crackPulse = clamp01(crackPulse);
        glitchIntensity = clamp01(glitchIntensity);
        scanlineSeed = Float.isFinite(scanlineSeed) ? Math.max(0F, scanlineSeed) : 0F;
        silhouetteFlash = clampSigned(silhouetteFlash);
        riftPhase = Math.max(RIFT_NONE, Math.min(RIFT_ARRIVE, riftPhase));
        riftClip = clamp01(riftClip);
        riftOpen = clamp01(riftOpen);
        riftSide = Float.isFinite(riftSide) && riftSide < 0F ? -1F : 1F;
        riftShimmer = clamp01(riftShimmer);
        eyeTrail = clamp01(eyeTrail);
        bodyDissolve = clamp01(bodyDissolve);
        eyeBoost = clamp01(eyeBoost);
        electricArc = clamp01(electricArc);
        hologramAlpha = clamp01(hologramAlpha);
        hologramDismiss = clamp01(hologramDismiss);
    }

    /** Returns true when composite/post shaders have active visual effects. */
    public boolean hasShaderPassFx() {
        return glitchIntensity > 0.005F
                || Math.abs(silhouetteFlash) > 0.01F
                || riftPhase != RIFT_NONE
                || riftClip > 0.005F
                || eyeTrail > 0.005F
                || bodyDissolve > 0.005F
                || eyeBoost > 0.005F || eyeDim > 0.005F;
    }

    /** Returns true when procedural overlay VFX need to draw in addition to pose actions. */
    public boolean hasOverlayVfx() {
        return riftOpen > 0.005F
                || riftShimmer > 0.005F
                || electricArc > 0.005F
                || hologramAlpha > 0.005F
                || hologramDismiss > 0.005F
                || (crackLife > .005F && crackLife < .995F);
    }

    public DesktopVisualFx withRift(int phase, float clip, float open, float side, float shimmer,
                                    float glitch, float eyeTrailBoost, float flash) {
        return new DesktopVisualFx(
                Math.max(glitchIntensity, glitch),
                scanlineSeed,
                Math.abs(flash) > Math.abs(silhouetteFlash) ? flash : silhouetteFlash,
                phase,
                clip,
                open,
                side,
                shimmer,
                Math.max(eyeTrail, eyeTrailBoost),
                bodyDissolve,
                eyeBoost,
                electricArc,
                hologramAlpha,
                hologramDismiss,
                vfxSeed, crackSeed, crackLife, crackPulse, eyeDim
        );
    }

    private static float clamp01(float value) {
        return Float.isFinite(value) ? Math.max(0F, Math.min(1F, value)) : 0F;
    }

    private static float clampSigned(float value) {
        return Float.isFinite(value) ? Math.max(-1F, Math.min(1F, value)) : 0F;
    }
}
