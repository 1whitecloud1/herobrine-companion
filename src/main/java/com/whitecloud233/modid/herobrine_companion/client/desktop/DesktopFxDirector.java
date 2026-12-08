package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopAction;

import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.IntSupplier;
import java.util.random.RandomGenerator;

/**
 * Coordinates reactive cross-dimensional desktop visual effects (glitches, eye trails, gaze blink,
 * pale electric arcs, and holographic projections) independently of Win32 and OpenGL.
 */
public final class DesktopFxDirector {
    private static final List<String> BOUNDARY_KEYWORDS = List.of(
            "系统", "世界", "边界", "维度", "次元", "现实", "代码", "故障", "程序", "第四面墙",
            "system", "world", "boundary", "border", "dimension", "reality", "code", "glitch", "fourth wall", "simulation"
    );

    private final RandomGenerator random;
    private final IntSupplier hourSupplier;

    private double clock;
    private int vfxSeed = 1;
    private final DesktopCrackHealing cracks = new DesktopCrackHealing();

    // Glitch state
    private double glitchRemaining;
    private double glitchDuration = 0.24;
    private float glitchPeak;
    private float glitchFlashSign;
    private float scanlineSeed;
    private double nextStillGlitchAt = 16.0;

    // Eye trail & rapid turn tracking
    private double eyeTrailRemaining;
    private float prevLookYaw;
    private float prevFacing;
    private boolean hasPrevAngles;

    // Gaze blink easter egg
    private double gazeBlinkRemaining;
    private double gazeBlinkDuration = 0.42;
    private double nextGazeBlinkAt = 24.0;

    // Electric arcs (repeated pokes, rapid drag whip, PAT_GUARDED)
    private int pokeStreak;
    private double pokeDecayAt;
    private double electricRemaining;
    private float electricLevel;
    private double lastDragX;
    private double lastDragY;
    private boolean wasDragging;
    private float dragSpeedFiltered;

    // Hologram (AI THINK state or external observation)
    private boolean wasThinking;
    private double observationRemaining;
    private float hologramAlpha;
    private boolean hologramDismissActive;
    private float hologramDismiss;
    private boolean pendingDismissGesture;

    public DesktopFxDirector() {
        this(new Random(), () -> LocalTime.now().getHour());
    }

    public DesktopFxDirector(RandomGenerator random, IntSupplier hourSupplier) {
        this.random = random;
        this.hourSupplier = hourSupplier;
    }

    public static boolean isBoundaryTopic(String text) {
        if (text == null || text.isBlank()) return false;
        String lower = text.toLowerCase(Locale.ROOT);
        for (String keyword : BOUNDARY_KEYWORDS) {
            if (lower.contains(keyword)) return true;
        }
        return false;
    }

    public void notifyChatTopic(String message) {
        if (isBoundaryTopic(message)) {
            triggerGlitch(0.24F + random.nextFloat() * 0.10F, 0.85F, true);
        }
    }

    public void notifyCrossingFinished() {
        triggerGlitch(0.25F, 0.78F, true);
        vfxSeed++;
    }

    public void notifyLanded() {
        triggerGlitch(0.18F, 0.52F, false);
    }

    private float blinkPeak;
    private double blinkStarted, blinkDuration;
    private boolean clickedHologram;
    private double riftPulseUntil;

    public void blink(boolean slow) {
        blinkStarted = clock;
        blinkDuration = slow ? .85 : .55;
        blinkPeak = slow ? .92F : .65F;
    }

    public void flinch() { triggerGlitch(.18F, .48F, false); }

    private float eyeDim() {
        if (blinkDuration <= 0) return 0;
        float t = (float) ((clock - blinkStarted) / blinkDuration);
        return blinkPeak * smooth(t, 0, .32F) * (1 - smooth(t, .50F, 1));
    }

    public boolean wipeCracks() { return cracks.wipe(); }

    public void notifyCursorNudge() {
        electricRemaining = Math.max(electricRemaining, .24);
        electricLevel = Math.max(electricLevel, .35F);
    }

    public void notifyPoke() {
        notifyPoke(pokeStreak + 1);
    }

    public void notifyPoke(int count) {
        pokeDecayAt = clock + 3.5;
        pokeStreak = count;
        if (pokeStreak >= 3) {
            electricRemaining = Math.max(electricRemaining, 1.35);
            electricLevel = Math.max(electricLevel, 0.92F);
            triggerGlitch(0.16F, 0.40F, false);
        } else if (pokeStreak == 2) {
            electricRemaining = Math.max(electricRemaining, 0.45);
            electricLevel = Math.max(electricLevel, 0.35F);
        }
    }

    public void riftClosed() {
        triggerGlitch(.20F, .60F, true);
        glitchFlashSign = -1;
        riftPulseUntil = clock + .24;
    }

    public boolean dismissHologram() {
        if (hologramAlpha <= .15F || hologramDismissActive || clickedHologram) return false;
        clickedHologram = hologramDismissActive = true;
        hologramDismiss = .001F;
        observationRemaining = 0;
        pendingDismissGesture = false;
        return true;
    }

    public void notifyExternalObservation() {
        clickedHologram = false;
        observationRemaining = 3.8;
        hologramDismissActive = false;
        hologramDismiss = 0F;
        vfxSeed++;
    }

    public boolean consumeDismissGesture() {
        boolean result = pendingDismissGesture;
        pendingDismissGesture = false;
        return result;
    }

    public DesktopPose apply(double deltaSeconds, DesktopPose pose, double windowX, double windowY,
                             double quietSeconds, boolean thinking, boolean riftTeleporting) {
        double dt = Double.isFinite(deltaSeconds) ? Math.max(0, Math.min(0.1, deltaSeconds)) : 0;
        clock += dt;

        if (clock >= pokeDecayAt) pokeStreak = 0;

        // Track rapid drag whipping speed
        if (pose.dragging()) {
            if (wasDragging && dt > 0.0005) {
                double dist = Math.hypot(windowX - lastDragX, windowY - lastDragY);
                float instantSpeed = (float) (dist / dt);
                dragSpeedFiltered += (instantSpeed - dragSpeedFiltered) * (float) Math.min(1.0, dt * 12.0);
                if (dragSpeedFiltered > 750F) {
                    triggerGlitch(0.20F, 0.65F, dragSpeedFiltered > 1250F);
                    electricRemaining = Math.max(electricRemaining, 0.55);
                    electricLevel = Math.max(electricLevel, Math.min(1F, (dragSpeedFiltered - 650F) / 700F));
                }
            }
            lastDragX = windowX;
            lastDragY = windowY;
            wasDragging = true;
        } else {
            wasDragging = false;
            dragSpeedFiltered = 0F;
        }

        // Rapid turn -> 0.15s luminance eye trail
        if (hasPrevAngles && dt > 0.0005 && pose.crossing() == null) {
            float yawRate = Math.abs(pose.lookYaw() - prevLookYaw) / (float) dt;
            float facingRate = Math.abs(pose.facing() - prevFacing) / (float) dt;
            if (yawRate > 125F || facingRate > 170F) {
                eyeTrailRemaining = Math.max(eyeTrailRemaining, 0.16);
            }
        }
        prevLookYaw = pose.lookYaw();
        prevFacing = pose.facing();
        hasPrevAngles = true;

        // Prolonged stillness glitch
        if (quietSeconds >= 20.0 && clock >= nextStillGlitchAt && !pose.dragging() && pose.crossing() == null) {
            nextStillGlitchAt = clock + 12.0 + random.nextDouble() * 14.0;
            if (random.nextDouble() < 0.72) {
                triggerGlitch(0.16F + random.nextFloat() * 0.12F, 0.42F + random.nextFloat() * 0.25F, random.nextDouble() < 0.3);
            }
        } else if (quietSeconds < 2.0) {
            nextStillGlitchAt = Math.max(nextStillGlitchAt, clock + 14.0);
        }

        // Rare Gaze Blink Easter Egg (late night or prolonged stillness)
        if (gazeBlinkRemaining <= 0 && clock >= nextGazeBlinkAt && !pose.dragging()
                && pose.crossing() == null && !pose.eating() && !riftTeleporting
                && pose.action().action() != DesktopAction.KNOCK
                && pose.action().action() != DesktopAction.POCKET_CUBE) {
            int hour = hourSupplier.getAsInt();
            boolean lateNight = hour >= 23 || hour < 5;
            double chance = lateNight && quietSeconds >= 8.0 ? 0.09
                    : quietSeconds >= 45.0 ? 0.04 : 0.0;
            nextGazeBlinkAt = clock + 8.0 + random.nextDouble() * 10.0;
            if (chance > 0 && random.nextDouble() < chance) {
                gazeBlinkDuration = 0.44;
                gazeBlinkRemaining = gazeBlinkDuration;
                triggerGlitch(0.15F, 0.35F, false);
                vfxSeed++;
            }
        }

        // Advance active timers
        float glitchIntensity = 0F;
        float silhouetteFlash = 0F;
        if (glitchRemaining > 0) {
            glitchRemaining = Math.max(0, glitchRemaining - dt);
            float p = (float) (1.0 - glitchRemaining / Math.max(0.05, glitchDuration));
            float env = (float) Math.sin(Math.min(1F, p) * Math.PI);
            glitchIntensity = glitchPeak * env;
            if ((int) (clock * 34.0) != (int) ((clock - dt) * 34.0)) {
                scanlineSeed = (float) ((clock * 17.37 + vfxSeed * 3.13) % 100.0);
            }
            if (glitchFlashSign != 0F && p > 0.25F && p < 0.58F) {
                silhouetteFlash = glitchFlashSign * 0.78F;
            }
        }

        float eyeTrail = pose.fx().eyeTrail();
        if (eyeTrailRemaining > 0) {
            eyeTrailRemaining = Math.max(0, eyeTrailRemaining - dt);
            eyeTrail = Math.max(eyeTrail, (float) Math.min(1.0, eyeTrailRemaining / 0.16));
        }

        float bodyDissolve = 0F;
        float eyeBoost = 0F;
        if (gazeBlinkRemaining > 0) {
            gazeBlinkRemaining = Math.max(0, gazeBlinkRemaining - dt);
            float p = (float) (1.0 - gazeBlinkRemaining / gazeBlinkDuration);
            float hold = smooth(p, 0.0F, 0.16F) * (1F - smooth(p, 0.80F, 1.0F));
            bodyDissolve = hold * 0.96F;
            eyeBoost = hold * 0.85F;
            eyeTrail = Math.max(eyeTrail, hold * 0.45F);
        }

        if (pose.action().action() == DesktopAction.GAME_WINDOW_PEEK) eyeBoost += .28F * pose.action().weight();

        // Pale electric arcs
        boolean guarded = pose.action().action() == DesktopAction.PAT_GUARDED && pose.action().active();
        boolean alert = pose.action().action() == DesktopAction.WORLD_ALERT && pose.action().active();
        if (guarded) {
            electricLevel = Math.max(electricLevel, 0.85F * pose.action().weight());
            electricRemaining = Math.max(electricRemaining, 0.1);
        } else if (alert) {
            electricLevel = Math.max(electricLevel, 0.35F * pose.action().weight());
            electricRemaining = Math.max(electricRemaining, 0.05);
        }
        float electricOut = 0F;
        if (electricRemaining > 0) {
            electricRemaining = Math.max(0, electricRemaining - dt);
            electricOut = electricLevel * (float) Math.min(1.0, Math.max(0.2, electricRemaining / 0.25));
            if (electricRemaining <= 0 && !guarded) electricLevel = 0F;
        } else {
            electricLevel = Math.max(0F, electricLevel - (float) (dt * 2.5));
            electricOut = electricLevel;
        }

        // Hologram lifecycle
        boolean wasObserving = observationRemaining > 0;
        if (observationRemaining > 0) observationRemaining = Math.max(0, observationRemaining - dt);
        if (clickedHologram && !thinking && !hologramDismissActive) clickedHologram = false;
        boolean wantHologram = !clickedHologram && (thinking || observationRemaining > 0);
        boolean justFinishedWaiting = (wasThinking && !thinking && observationRemaining <= 0)
                || (wasObserving && observationRemaining <= 0 && !thinking);
        wasThinking = thinking;

        if (wantHologram) {
            hologramDismissActive = false;
            hologramDismiss = 0F;
            hologramAlpha = Math.min(1F, hologramAlpha + (float) (dt * 3.8));
        } else if (!clickedHologram && justFinishedWaiting && hologramAlpha > 0.25F) {
            hologramDismissActive = true;
            hologramDismiss = 0F;
            pendingDismissGesture = true;
        } else if (hologramDismissActive) {
            hologramDismiss += (float) (dt / (clickedHologram ? .36 : .55));
            if (hologramDismiss >= 1F) {
                hologramDismiss = 0F;
                hologramDismissActive = false;
                hologramAlpha = 0F;
            }
        } else {
            hologramAlpha = Math.max(0F, hologramAlpha - (float) (dt * 3.0));
        }

        if (pose.dragging() || pose.crossing() != null || riftTeleporting) cracks.clear();
        else cracks.advance(dt, pose.action(), vfxSeed);

        // Fresh action seed bump
        DesktopVisualFx base = pose.fx();
        DesktopVisualFx merged = new DesktopVisualFx(
                Math.max(base.glitchIntensity(), glitchIntensity),
                Math.max(base.scanlineSeed(), scanlineSeed),
                Math.abs(silhouetteFlash) > Math.abs(base.silhouetteFlash()) ? silhouetteFlash : base.silhouetteFlash(),
                base.riftPhase(),
                base.riftClip(),
                base.riftOpen(),
                base.riftSide(),
                base.riftShimmer(),
                eyeTrail,
                Math.max(base.bodyDissolve(), bodyDissolve),
                Math.max(base.eyeBoost(), eyeBoost),
                Math.max(base.electricArc(), electricOut),
                hologramAlpha,
                hologramDismissActive ? hologramDismiss : 0F,
                vfxSeed, cracks.seed(), cracks.life(), Math.max(cracks.pulse(), (float) Math.max(0, (riftPulseUntil - clock) * 3)), Math.max(base.eyeDim(), eyeDim())
        );
        return pose.fx(merged);
    }

    public DesktopPose quiet(DesktopPose pose) {
        clickedHologram = false;
        blinkDuration = riftPulseUntil = 0;
        cracks.clear();
        glitchRemaining = eyeTrailRemaining = gazeBlinkRemaining = electricRemaining = observationRemaining = 0;
        glitchPeak = electricLevel = hologramAlpha = hologramDismiss = dragSpeedFiltered = 0;
        pokeStreak = 0;
        hasPrevAngles = wasDragging = wasThinking = hologramDismissActive = pendingDismissGesture = false;
        nextStillGlitchAt = clock + 14;
        nextGazeBlinkAt = clock + 24;
        return pose.fx(DesktopVisualFx.NONE);
    }

    public void triggerActionSeedBump() {
        vfxSeed++;
    }

    private void triggerGlitch(float durationSeconds, float intensity, boolean allowFlash) {
        this.glitchDuration = Math.max(0.15, Math.min(0.35, durationSeconds));
        this.glitchRemaining = this.glitchDuration;
        this.glitchPeak = Math.max(this.glitchPeak * 0.5F, Math.max(0.25F, Math.min(1F, intensity)));
        this.glitchFlashSign = allowFlash ? (random.nextBoolean() ? 1F : -1F) : 0F;
        this.scanlineSeed = random.nextFloat() * 100F;
    }

    private static float smooth(float t, float a, float b) {
        if (b <= a) return t >= a ? 1F : 0F;
        float x = Math.max(0F, Math.min(1F, (t - a) / (b - a)));
        return x * x * (3F - 2F * x);
    }
}
